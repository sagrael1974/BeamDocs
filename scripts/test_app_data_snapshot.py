"""Tests for scripts/app_data_snapshot.sh: a snapshot is read back whatever form its path takes.

Run: python -I scripts/test_app_data_snapshot.py
The script is sourced (its main only runs when executed), so encrypt, decrypt and
archived_file_count run on the host against a temporary archive; no device is needed.

The script exports MSYS_NO_PATHCONV=1 for adb's device paths. A native openssl then gets a
/c/... path unconverted and cannot open it: on A065 (2026-11-05) every take refused with
"archive holds 0 files", and a restore would have blamed the password.
"""
import os
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

SCRIPT = Path(__file__).resolve().parent / "app_data_snapshot.sh"
GIT_BASH = Path(r"C:\Program Files\Git\bin\bash.exe")
BASH = os.environ.get("SNAPSHOT_TEST_BASH") or (str(GIT_BASH) if GIT_BASH.exists() else "bash")

# Builds an encrypted tar of two files in $1 (a host directory), then counts it through the path
# form named by $2: "posix" (/c/...) or "mixed" (C:/...). $3 is the password used to read it back.
COUNT_ARCHIVE = r"""
source "$SCRIPT"
work="$(cygpath -u "$1")"
mkdir -p "$work/data/databases"
printf a >"$work/data/databases/one"
printf b >"$work/data/databases/two"
BEAMDOCS_SNAPSHOT_PASSWORD=written
export BEAMDOCS_SNAPSHOT_PASSWORD
tar -cf - -C "$work/data" databases | encrypt >"$work/snapshot.enc"
case "$2" in
  posix) path="$work/snapshot.enc" ;;
  mixed) path="$(cygpath -m "$work/snapshot.enc")" ;;
esac
BEAMDOCS_SNAPSHOT_PASSWORD="$3"
archived_file_count "$path"
"""


class ArchivedFileCountTest(unittest.TestCase):
    def setUp(self):
        self.work = tempfile.mkdtemp(prefix="snapshot-test-")
        self.addCleanup(shutil.rmtree, self.work, ignore_errors=True)

    def count(self, path_form, password="written"):
        env = dict(os.environ, SCRIPT=SCRIPT.as_posix())
        result = subprocess.run(
            [BASH, "-c", COUNT_ARCHIVE, "count", self.work, path_form, password],
            capture_output=True,
            text=True,
            env=env,
            timeout=120,
        )
        self.assertEqual(0, result.returncode, result.stderr)
        return result.stdout.strip()

    def test_a_posix_path_is_read_back(self):
        self.assertEqual("2", self.count("posix"))

    def test_a_windows_path_is_read_back(self):
        self.assertEqual("2", self.count("mixed"))

    def test_a_wrong_password_still_counts_nothing(self):
        self.assertEqual("0", self.count("posix", password="other"))


if __name__ == "__main__":
    unittest.main()
