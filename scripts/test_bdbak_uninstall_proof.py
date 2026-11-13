"""Tests for scripts/bdbak_uninstall_proof.sh (BK4): the script fails closed.

Run: python -I scripts/test_bdbak_uninstall_proof.py
No device is needed: ADB points at a fake adb that keeps the installed packages and the
device-side handoff files in a temporary directory, logs every call, and answers the
instrumentation with the outcome a test asks for.

Covered: every adb call is pinned to the serial; an uninstall happens only on the expected
AVD name (not merely on an emulator); a skipped (assumption) or ignored phase, a phase that ran
another or a second test, and an uninstall that left the package behind are all errors; the
work directory must be outside the repository.
"""
import os
import shutil
import subprocess
import tempfile
import textwrap
import unittest
from pathlib import Path

SCRIPT = Path(__file__).resolve().parent / "bdbak_uninstall_proof.sh"
REPO_ROOT = SCRIPT.parent.parent
GIT_BASH = Path(r"C:\Program Files\Git\bin\bash.exe")
BASH = os.environ.get("SNAPSHOT_TEST_BASH") or (str(GIT_BASH) if GIT_BASH.exists() else "bash")
SERIAL = "emulator-5554"
TEST_CLASS = "com.rafaelpaula.beamdocs.backup.BdbakUninstallProofDeviceTest"

FAKE_ADB = r"""#!/usr/bin/env bash
state="$FAKE_STATE"
printf '%s\n' "$*" >>"$state/calls"
[ "$1" = "-s" ] || { echo "unpinned call" >&2; exit 97; }
shift 2
case "$1" in
  get-state) echo device ;;
  emu) printf '%s\r\nOK\r\n' "$FAKE_AVD" ;;
  shell)
    shift
    if [ "$1 $2" = "pm path" ]; then
      [ -e "$state/installed/$3" ] && echo "package:/data/app/$3/base.apk"
      exit 0
    fi
    if [ "$1 $2" = "am instrument" ]; then
      args="$*"
      phase="$(printf '%s' "$args" | sed -n 's/.*-e bk4Phase \([a-z]*\).*/\1/p')"
      test="$(printf '%s' "$args" | sed -n 's/.*#\([A-Za-z]*\) .*/\1/p')"
      if [ "$phase" = export ]; then
        mkdir -p "$state/device"
        printf 'archive bytes' >"$state/device/archive.bdbak"
        printf 'documents.count\t4\n' >"$state/device/expected.fingerprint"
      fi
      outcome="${FAKE_OUTCOME:-ok}"
      [ "$outcome" = "skip-$phase" ] && outcome=skip
      [ "$outcome" = "skip" ] || [ "$outcome" = "ok" ] || [ "$outcome" = "other" ] || [ "$outcome" = "two" ] || outcome=ok
      [ "$outcome" = other ] && test="someOtherTest"
      printf 'INSTRUMENTATION_STATUS: class=%s\r\n' "$FAKE_CLASS"
      printf 'INSTRUMENTATION_STATUS: test=%s\r\nINSTRUMENTATION_STATUS_CODE: 1\r\n' "$test"
      printf 'INSTRUMENTATION_STATUS: test=%s\r\n' "$test"
      if [ "$outcome" = skip ]; then
        printf 'INSTRUMENTATION_STATUS: stack=org.junit.AssumptionViolatedException\r\nINSTRUMENTATION_STATUS_CODE: -4\r\nOK (1 test)\r\n'
      elif [ "$outcome" = two ]; then
        printf 'INSTRUMENTATION_STATUS_CODE: 0\r\nINSTRUMENTATION_STATUS: test=extraPhase\r\nINSTRUMENTATION_STATUS_CODE: 1\r\nINSTRUMENTATION_STATUS: test=extraPhase\r\nINSTRUMENTATION_STATUS_CODE: 0\r\nOK (2 tests)\r\n'
      else
        printf 'INSTRUMENTATION_STATUS_CODE: 0\r\nOK (1 test)\r\n'
      fi
      printf 'INSTRUMENTATION_CODE: -1\r\n'
      exit 0
    fi
    ;;
  uninstall)
    [ -n "$FAKE_NO_UNINSTALL" ] || rm -f "$state/installed/$2"
    echo Success ;;
  install)
    apk="${@: -1}"
    mkdir -p "$state/installed"
    case "$apk" in
      *androidTest*) touch "$state/installed/com.rafaelpaula.beamdocs.test" ;;
      *) touch "$state/installed/com.rafaelpaula.beamdocs" ;;
    esac
    echo Success ;;
  exec-out)
    cmd="$2"
    file="$(printf '%s' "$cmd" | sed -n 's/.*bk4-proof\/\([a-z.]*\).*/\1/p')"
    case "$cmd" in
      *sha256sum*) (cd "$state/device" && sha256sum "$file") ;;
      *) cat "$state/device/$file" ;;
    esac ;;
  exec-in)
    file="$(printf '%s' "$2" | sed -n 's/.*bk4-proof\/\([a-z.]*\).*/\1/p')"
    mkdir -p "$state/device"
    cat >"$state/device/$file" ;;
  *) echo "unexpected adb call: $*" >&2; exit 98 ;;
esac
"""


class UninstallProofScriptTest(unittest.TestCase):
    def setUp(self):
        self.tmp = Path(tempfile.mkdtemp(prefix="bk4-proof-test-"))
        self.addCleanup(shutil.rmtree, self.tmp, ignore_errors=True)
        self.state = self.tmp / "state"
        (self.state / "installed").mkdir(parents=True)
        self.adb = self.tmp / "adb"
        self.adb.write_text(FAKE_ADB, newline="\n")
        self.app_apk = self.tmp / "app-debug.apk"
        self.test_apk = self.tmp / "app-debug-androidTest.apk"
        self.app_apk.write_bytes(b"apk")
        self.test_apk.write_bytes(b"apk")
        self.work = self.tmp / "work"

    def run_script(self, command="export-uninstall-restore", serial=SERIAL, avd="BeamDocs_D0",
                   expected_avd="BeamDocs_D0", work=None, **fake):
        env = dict(
            os.environ,
            ADB=self.adb.as_posix(),
            APP_APK=self.app_apk.as_posix(),
            TEST_APK=self.test_apk.as_posix(),
            FAKE_STATE=self.state.as_posix(),
            FAKE_AVD=avd,
            FAKE_CLASS=TEST_CLASS,
        )
        env.update({key.upper(): value for key, value in fake.items()})
        return subprocess.run(
            [BASH, SCRIPT.as_posix(), command, serial, expected_avd, (work or self.work).as_posix()],
            env=env, capture_output=True, text=True, timeout=120,
        )

    def calls(self):
        path = self.state / "calls"
        return path.read_text().splitlines() if path.exists() else []

    def uninstalls(self):
        return [call for call in self.calls() if " uninstall " in f" {call} "]

    def test_the_full_flow_passes_and_pins_every_call_to_the_serial(self):
        result = self.run_script()

        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn("BK4 proof passed on emulator-5554 (BeamDocs_D0)", result.stdout)
        self.assertTrue(self.calls())
        for call in self.calls():
            self.assertTrue(call.startswith(f"-s {SERIAL} "), call)
        self.assertTrue(self.uninstalls(), "the app must really be uninstalled")
        self.assertTrue((self.work / "archive.bdbak").exists())
        phases = [call for call in self.calls() if "am instrument" in call]
        self.assertEqual(2, len(phases))
        self.assertIn(f"-e bk4Phase export -e class {TEST_CLASS}#exportPhase", phases[0])
        self.assertIn(f"-e bk4Phase restore -e class {TEST_CLASS}#restorePhase", phases[1])

    def test_a_restore_on_a_second_avd_uses_the_same_archive(self):
        self.assertEqual(0, self.run_script().returncode)
        (self.state / "device" / "archive.bdbak").unlink()

        result = self.run_script(command="restore", avd="BeamDocs_D1", expected_avd="BeamDocs_D1")

        self.assertEqual(0, result.returncode, result.stderr)
        self.assertEqual(b"archive bytes", (self.state / "device" / "archive.bdbak").read_bytes())

    def test_another_avd_name_is_refused_before_any_uninstall(self):
        (self.state / "installed" / "com.rafaelpaula.beamdocs").touch()

        result = self.run_script(avd="Pixel_9")

        self.assertNotEqual(0, result.returncode)
        self.assertIn("runs AVD 'Pixel_9', expected 'BeamDocs_D0'", result.stderr)
        self.assertEqual([], self.uninstalls())
        self.assertTrue((self.state / "installed" / "com.rafaelpaula.beamdocs").exists())

    def test_an_expected_name_outside_the_proof_avds_is_refused(self):
        result = self.run_script(avd="Duet_API_26", expected_avd="Duet_API_26")

        self.assertNotEqual(0, result.returncode)
        self.assertIn("is not a BeamDocs proof AVD", result.stderr)
        self.assertEqual([], self.uninstalls())

    def test_a_physical_serial_is_refused_even_with_the_right_name(self):
        result = self.run_script(serial="R5CT1234567")

        self.assertNotEqual(0, result.returncode)
        self.assertIn("is not an emulator", result.stderr)
        self.assertEqual([], self.uninstalls())

    def test_a_skipped_phase_is_an_error(self):
        result = self.run_script(fake_outcome="skip")

        self.assertNotEqual(0, result.returncode)
        self.assertIn("phase exportPhase was skipped", result.stderr)

    def test_a_skipped_restore_phase_is_an_error(self):
        result = self.run_script(fake_outcome="skip-restore")

        self.assertNotEqual(0, result.returncode)
        self.assertIn("phase restorePhase was skipped", result.stderr)

    def test_another_or_a_second_test_is_an_error(self):
        other = self.run_script(fake_outcome="other")
        self.assertNotEqual(0, other.returncode)
        self.assertIn("expected exactly exportPhase", other.stderr)

        shutil.rmtree(self.work)
        two = self.run_script(fake_outcome="two")
        self.assertNotEqual(0, two.returncode)
        self.assertIn("expected exactly exportPhase", two.stderr)

    def test_an_uninstall_that_leaves_the_package_stops_the_proof(self):
        result = self.run_script(fake_no_uninstall="1")

        self.assertNotEqual(0, result.returncode)
        self.assertIn("is still installed: no uninstall, no proof", result.stderr)
        self.assertEqual(1, sum("am instrument" in call for call in self.calls()), "no restore phase may run")

    def test_a_restore_without_an_archive_uninstalls_nothing(self):
        (self.state / "installed" / "com.rafaelpaula.beamdocs").touch()

        result = self.run_script(command="restore", avd="BeamDocs_D1", expected_avd="BeamDocs_D1")

        self.assertNotEqual(0, result.returncode)
        self.assertIn("nothing to restore", result.stderr)
        self.assertEqual([], self.calls())

    def test_a_work_dir_inside_another_git_work_tree_is_refused(self):
        other = self.tmp / "other-repo"
        subprocess.run(["git", "init", "-q", other.as_posix()], check=True)

        result = self.run_script(work=other / "bk4")

        self.assertNotEqual(0, result.returncode)
        self.assertIn("is inside a git work tree", result.stderr)
        self.assertEqual([], self.calls())

    def test_a_work_dir_inside_the_repository_is_refused(self):
        inside = Path(tempfile.mkdtemp(prefix="bk4-inside-", dir=REPO_ROOT / "scripts"))
        self.addCleanup(shutil.rmtree, inside, ignore_errors=True)

        result = self.run_script(work=inside)

        self.assertNotEqual(0, result.returncode)
        self.assertIn("is inside the repository", result.stderr)
        self.assertEqual([], self.calls())


if __name__ == "__main__":
    unittest.main()
