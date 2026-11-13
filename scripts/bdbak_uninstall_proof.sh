#!/usr/bin/env bash
# BK4 device proof (docs/codex/MAINTAINABILITY_PLAN.md): a .bdbak exported on one
# install restores the same content after a real uninstall and on another AVD.
#
#   bdbak_uninstall_proof.sh export-uninstall-restore <serial> <avd-name> <work-dir>
#   bdbak_uninstall_proof.sh restore <serial> <avd-name> <work-dir>
#
# export-uninstall-restore (D0): fresh install, export phase, pull the archive and
# the expected fingerprint, uninstall, check the package is gone, reinstall, push
# them back, restore phase. restore (D1): fresh install of the same build, push
# the archive and fingerprint from <work-dir>, restore phase.
#
# The phases are BdbakUninstallProofDeviceTest#exportPhase / #restorePhase. The
# restore phase itself asserts that the document key alias is absent before
# anything could create it, that the database and library did not survive, and
# that the restored library equals the fingerprint taken before the export.
#
# Fails closed: every adb call is pinned to <serial>; an uninstall happens only
# on an emulator whose AVD name equals <avd-name> (BeamDocs_D*); a phase passes
# only when exactly its named test ran and passed - a skip is an error.
# <work-dir> must be outside the repository. Synthetic data only. Never point it
# at a physical device: an uninstall destroys the Keystore key.
#
# Run from Git Bash. APKs default to the debug outputs; override with APP_APK
# and TEST_APK. Build them first:
#   gradlew :app:assembleDebug :app:assembleDebugAndroidTest

set -euo pipefail
export MSYS_NO_PATHCONV=1

PKG="com.rafaelpaula.beamdocs"
TEST_PKG="$PKG.test"
RUNNER="$TEST_PKG/androidx.test.runner.AndroidJUnitRunner"
TEST_CLASS="com.rafaelpaula.beamdocs.backup.BdbakUninstallProofDeviceTest"
DEVICE_HANDOFF="files/Documents/bk4-proof"
HANDOFF_FILES="archive.bdbak expected.fingerprint"
REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd -P)"
ADB="${ADB:-$LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe}"
APP_APK="${APP_APK:-$REPO_ROOT/app/build/outputs/apk/debug/app-debug.apk}"
TEST_APK="${TEST_APK:-$REPO_ROOT/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk}"
SERIAL=""
AVD=""
WORK=""

die() {
  echo "ERROR: $*" >&2
  exit 1
}

# The only way this script talks to adb: always pinned to the serial.
adb_s() {
  [ -n "$SERIAL" ] || die "no serial pinned"
  "$ADB" -s "$SERIAL" "$@"
}

# The serial must be an emulator whose AVD name is the expected BeamDocs AVD.
guard_avd() {
  case "$AVD" in
    BeamDocs_D*) ;;
    *) die "AVD '$AVD' is not a BeamDocs proof AVD (BeamDocs_D*)" ;;
  esac
  case "$SERIAL" in
    emulator-[0-9]*) ;;
    *) die "serial '$SERIAL' is not an emulator" ;;
  esac
  [ "$(adb_s get-state 2>/dev/null | tr -d '\r')" = "device" ] || die "$SERIAL is not connected"
  local name
  name="$(adb_s emu avd name 2>/dev/null | tr -d '\r' | head -n 1)"
  [ "$name" = "$AVD" ] || die "$SERIAL runs AVD '$name', expected '$AVD'"
}

# adb.exe is native: with MSYS_NO_PATHCONV a /c/... path reaches it unconverted.
native_path() {
  if command -v cygpath >/dev/null 2>&1; then cygpath -m "$1"; else printf '%s' "$1"; fi
}

package_installed() {
  adb_s shell pm path "$1" 2>/dev/null | tr -d '\r' | grep -q '^package:'
}

uninstall_app() {
  guard_avd
  local pkg
  for pkg in "$TEST_PKG" "$PKG"; do
    if package_installed "$pkg"; then adb_s uninstall "$pkg" >/dev/null || true; fi
  done
}

# Uninstalls, refuses to go on while either package is still there, installs both.
fresh_install() {
  uninstall_app
  package_installed "$PKG" && die "$PKG is still installed after the uninstall"
  package_installed "$TEST_PKG" && die "$TEST_PKG is still installed after the uninstall"
  adb_s install -r "$(native_path "$APP_APK")" >/dev/null || die "installing the app failed"
  adb_s install -r -t "$(native_path "$TEST_APK")" >/dev/null || die "installing the test APK failed"
  package_installed "$PKG" || die "$PKG is not installed"
}

# Passes only when exactly <test> ran and passed: one start, one pass, nothing
# failed, ignored or skipped by an assumption, and the runner reports OK (1 test).
check_phase_output() {
  local test="$1" output="$2" names codes
  names="$(printf '%s\n' "$output" | sed -n 's/^INSTRUMENTATION_STATUS: test=//p' | sort -u)"
  codes="$(printf '%s\n' "$output" | sed -n 's/^INSTRUMENTATION_STATUS_CODE: //p' | tr '\n' ' ')"
  [ "$names" = "$test" ] || die "phase $test: ran tests [$(echo $names)], expected exactly $test"
  case "$codes" in
    "1 0 ") ;;
    *-4*) die "phase $test was skipped (assumption failed): codes [$codes]" ;;
    *-3*) die "phase $test was ignored: codes [$codes]" ;;
    *) die "phase $test failed: codes [$codes]; $(printf '%s\n' "$output" | sed -n 's/^INSTRUMENTATION_STATUS: stack=//p' | head -n 1)" ;;
  esac
  printf '%s\n' "$output" | grep -q '^OK (1 test)$' || die "phase $test: the runner did not report OK (1 test)"
}

run_phase() {
  local phase="$1" test="${1}Phase" output
  output="$(adb_s shell am instrument -w -r -e bk4Phase "$phase" -e class "$TEST_CLASS#$test" "$RUNNER" 2>&1 | tr -d '\r')"
  printf '%s\n' "$output" >"$WORK/$phase-phase.log"
  check_phase_output "$test" "$output"
  echo "phase $phase: $test passed"
}

device_sha256() {
  adb_s exec-out "run-as $PKG sh -c 'sha256sum $DEVICE_HANDOFF/$1'" | tr -d '\r' | cut -d' ' -f1
}

pull_handoff() {
  local file
  for file in $HANDOFF_FILES; do
    adb_s exec-out "run-as $PKG cat $DEVICE_HANDOFF/$file" >"$WORK/$file"
    [ -s "$WORK/$file" ] || die "pulled $file is empty"
    [ "$(sha256sum "$WORK/$file" | cut -d' ' -f1)" = "$(device_sha256 "$file")" ] || die "pulled $file differs from the device copy"
  done
}

push_handoff() {
  local file
  for file in $HANDOFF_FILES; do
    [ -s "$WORK/$file" ] || die "$WORK/$file is missing"
    adb_s exec-in "run-as $PKG sh -c 'mkdir -p $DEVICE_HANDOFF && cat > $DEVICE_HANDOFF/$file'" <"$WORK/$file"
    [ "$(sha256sum "$WORK/$file" | cut -d' ' -f1)" = "$(device_sha256 "$file")" ] || die "pushed $file differs on the device"
  done
}

# The archive and fingerprint stay out of the repository.
prepare_work() {
  local resolved
  mkdir -p "$WORK"
  resolved="$(cd "$WORK" && pwd -P)"
  case "$resolved/" in
    "$REPO_ROOT"/*) die "work dir $WORK is inside the repository" ;;
  esac
  if git -C "$(native_path "$resolved")" rev-parse --is-inside-work-tree >/dev/null 2>&1; then
    die "work dir $WORK is inside a git work tree"
  fi
  WORK="$resolved"
}

export_uninstall_restore() {
  guard_avd
  [ -z "$(ls -A "$WORK")" ] || die "work dir $WORK must start empty"
  fresh_install
  run_phase export
  pull_handoff
  uninstall_app
  package_installed "$PKG" && die "$PKG is still installed: no uninstall, no proof"
  package_installed "$TEST_PKG" && die "$TEST_PKG is still installed"
  echo "uninstalled $PKG on $SERIAL ($AVD)"
  fresh_install
  push_handoff
  run_phase restore
}

restore_only() {
  local file
  for file in $HANDOFF_FILES; do
    [ -s "$WORK/$file" ] || die "$WORK/$file is missing: nothing to restore"
  done
  guard_avd
  fresh_install
  push_handoff
  run_phase restore
}

main() {
  [ "$#" -eq 4 ] || die "usage: $0 export-uninstall-restore|restore <serial> <avd-name> <work-dir>"
  SERIAL="$2"
  AVD="$3"
  WORK="$4"
  [ -f "$APP_APK" ] || die "app APK not found: $APP_APK"
  [ -f "$TEST_APK" ] || die "test APK not found: $TEST_APK"
  prepare_work
  case "$1" in
    export-uninstall-restore) export_uninstall_restore ;;
    restore) restore_only ;;
    *) die "unknown command $1" ;;
  esac
  echo "archive sha256 $(sha256sum "$WORK/archive.bdbak" | cut -d' ' -f1)"
  echo "fingerprint sha256 $(sha256sum "$WORK/expected.fingerprint" | cut -d' ' -f1)"
  echo "BK4 proof passed on $SERIAL ($AVD)"
}

if [ "${BASH_SOURCE[0]}" = "$0" ]; then
  main "$@"
fi
