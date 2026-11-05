"""Tests for scripts/drain_report.sh: a counter that cannot be read never reads as zero.

Run: python -I scripts/test_drain_report.py
The device-side file script runs locally under sh against a temporary app directory; `find` and
`cat` failures are forced with stubs earlier on PATH.
"""
import os
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

SCRIPT = Path(__file__).resolve().parent / "drain_report.sh"
GIT_BASH = Path(r"C:\Program Files\Git\bin\bash.exe")
BASH = os.environ.get("DRAIN_TEST_BASH") or (str(GIT_BASH) if GIT_BASH.exists() else "bash")

V34_DB_KEYS = [
    "migration_pending.document_pdf",
    "migration_pending.document_thumbnail",
    "migration_pending.pending_scan_pdf",
    "migration_pending.pending_scan_thumbnail",
    "migration_pending.document_ocr_layout",
    "migration_pending.document_ocr_text_snapshot",
    "migration_pending.document_ocr_quality_summary",
    "migration_pending.unknown",
    "paths.documents.fileUri.minted",
    "paths.documents.fileUri.unminted",
    "paths.documents.thumbnailUri",
    "paths.documents.currentPdfRef",
    "paths.documents.editingPayloadRef",
    "paths.documents.signatureSnapshotRef",
    "paths.documents.sourceThumbnailRef",
    "paths.pending_scan_sessions.stagedPdfRef",
    "paths.pending_scan_sessions.thumbnailRef",
    "commit_journal.overdue",
]
V33_DB_KEYS = V34_DB_KEYS[:-1] + [
    "rows.document_ocr_derived_caches",
    "rows.pending_artifact_locators",
    "rows.pending_smart_summary_cleanup",
    "rows.legacy_artifact_delete_intents",
    "commit_journal.overdue",
]


def census(schema, keys, verdict="drained"):
    """A census answer as the receiver sends it: schema, counters in order, verdict."""
    return " ".join([f"schema={schema}"] + [f"{key}=0" for key in keys] + [f"verdict={verdict}"])


CENSUS_ZERO = census(33, V33_DB_KEYS)
CENSUS_V34_ZERO = census(34, V34_DB_KEYS)
FILES_ZERO = (
    "files.derived_ocr_cache=0\n"
    "files.legacy_deletion_payloads=0\n"
    "files.storage_migration_journal_lines=0\n"
)


def bash(command, *args, env=None):
    # Multi-line values travel through the environment: Windows argv drops everything after a newline.
    return subprocess.run(
        [BASH, "-c", command, "drain-test", *args],
        env={**os.environ, **(env or {})}, capture_output=True, text=True, timeout=60,
    )


def posix(path):
    return Path(path).as_posix()


class DeviceFileCountTest(unittest.TestCase):
    def setUp(self):
        self.root = Path(tempfile.mkdtemp())
        self.files = self.root / "files"
        self.files.mkdir()

    def tearDown(self):
        shutil.rmtree(self.root, ignore_errors=True)

    def counts(self, failing=()):
        stub = self.root / "stub"
        stub.mkdir(exist_ok=True)
        for name in failing:
            # A real failure names the path on stderr; the device must keep it to itself.
            (stub / name).write_text(
                "#!/bin/sh\necho \"$0: files/document_42_secret: Permission denied\" >&2\nexit 1\n",
                newline="\n",
            )
            (stub / name).chmod(0o755)
        done = bash(
            # $PWD, not "$2": a drive letter's colon would split PATH.
            'source "$1"; cd "$2"; PATH="$PWD/stub:$PATH" sh -c "$FILES_SCRIPT"',
            posix(SCRIPT), posix(self.root),
        )
        self.assertEqual("", done.stderr.strip())
        return dict(line.split("=", 1) for line in done.stdout.split())

    def test_missing_directories_and_journal_are_real_zeros(self):
        self.assertEqual(
            {"files.derived_ocr_cache": "0", "files.legacy_deletion_payloads": "0",
             "files.storage_migration_journal_lines": "0"},
            self.counts(),
        )

    def test_counts_only_derived_cache_files_payloads_and_journal_lines(self):
        text = self.files / "SecureTextArtifacts"
        text.mkdir()
        (text / "document_7_ocr_derived_entities.bdtxt").write_text("x")
        (text / "document_8_ocr_derived_segments_2.bdtxt").write_text("x")
        (text / "document_7_ocr_layout.bdtxt").write_text("x")
        payloads = self.files / "LegacyDeletionIntents"
        payloads.mkdir()
        (payloads / "a.payload").write_text("x")
        journal = self.files / "StorageMigrationJournal"
        journal.mkdir()
        (journal / "prepared.tsv").write_text("1\ta\n2\tb\n")

        self.assertEqual(
            {"files.derived_ocr_cache": "2", "files.legacy_deletion_payloads": "1",
             "files.storage_migration_journal_lines": "2"},
            self.counts(),
        )

    def test_a_failed_listing_is_an_error_not_zero(self):
        (self.files / "SecureTextArtifacts").mkdir()
        (self.files / "LegacyDeletionIntents").mkdir()

        counts = self.counts(failing=("find",))

        self.assertEqual("error", counts["files.derived_ocr_cache"])
        self.assertEqual("error", counts["files.legacy_deletion_payloads"])

    def test_a_failed_journal_read_is_an_error_not_zero(self):
        journal = self.files / "StorageMigrationJournal"
        journal.mkdir()
        (journal / "prepared.tsv").write_text("")

        self.assertEqual("error", self.counts(failing=("cat",))["files.storage_migration_journal_lines"])

    def test_a_path_of_the_wrong_type_is_an_error(self):
        (self.files / "LegacyDeletionIntents").write_text("not a directory")
        (self.files / "StorageMigrationJournal").mkdir()
        (self.files / "StorageMigrationJournal" / "prepared.tsv").mkdir()

        counts = self.counts()

        self.assertEqual("error", counts["files.legacy_deletion_payloads"])
        self.assertEqual("error", counts["files.storage_migration_journal_lines"])


class EvaluateTest(unittest.TestCase):
    def evaluate(self, census, files):
        return bash(
            'source "$1"; evaluate "$DRAIN_CENSUS" "$DRAIN_FILES"', posix(SCRIPT),
            env={"DRAIN_CENSUS": census, "DRAIN_FILES": files},
        )

    def assertIncomplete(self, done, reason):
        self.assertEqual(2, done.returncode, done.stdout + done.stderr)
        self.assertNotIn("verdict=drained", done.stdout)
        self.assertIn("verdict=incomplete", done.stdout)
        self.assertIn(reason, done.stdout)

    def test_all_zero_and_complete_is_drained(self):
        done = self.evaluate(CENSUS_ZERO, FILES_ZERO)

        self.assertEqual(0, done.returncode, done.stdout + done.stderr)
        self.assertEqual("verdict=drained", done.stdout.strip().splitlines()[-1])
        self.assertIn("schema=33", done.stdout)

    def test_a_counter_above_zero_is_not_drained(self):
        done = self.evaluate(CENSUS_ZERO, FILES_ZERO.replace("payloads=0", "payloads=3"))

        self.assertEqual(1, done.returncode)
        self.assertIn("verdict=not_drained (1 counters above zero)", done.stdout)

    def test_an_unreadable_file_counter_is_incomplete(self):
        done = self.evaluate(CENSUS_ZERO, FILES_ZERO.replace("cache=0", "cache=error"))

        self.assertIncomplete(done, "files.derived_ocr_cache_unreadable")

    def test_an_empty_file_answer_is_incomplete(self):
        done = self.evaluate(CENSUS_ZERO, "")

        self.assertIncomplete(done, "files.storage_migration_journal_lines_missing")

    def test_a_partial_file_answer_is_incomplete(self):
        done = self.evaluate(CENSUS_ZERO, "files.derived_ocr_cache=0\n")

        self.assertIncomplete(done, "files.legacy_deletion_payloads_missing")

    def test_a_key_differing_only_where_the_dot_is_does_not_count(self):
        done = self.evaluate(CENSUS_ZERO, FILES_ZERO.replace("files.derived_ocr_cache=0", "filesXderived_ocr_cache=0"))

        self.assertIncomplete(done, "files.derived_ocr_cache_missing")

    def test_a_duplicated_or_garbled_file_counter_is_incomplete(self):
        self.assertIncomplete(
            self.evaluate(CENSUS_ZERO, FILES_ZERO + "files.derived_ocr_cache=0\n"),
            "files.derived_ocr_cache_malformed",
        )
        self.assertIncomplete(
            self.evaluate(CENSUS_ZERO, FILES_ZERO.replace("lines=0", "lines=0x")),
            "files.storage_migration_journal_lines_malformed",
        )

    def test_a_census_cut_off_before_its_verdict_is_incomplete(self):
        done = self.evaluate(CENSUS_ZERO.replace(" verdict=drained", ""), FILES_ZERO)

        self.assertIncomplete(done, "census_incomplete")

    def test_a_census_without_schema_or_with_a_garbled_counter_is_incomplete(self):
        self.assertIncomplete(
            self.evaluate(CENSUS_ZERO.replace("schema=33 ", ""), FILES_ZERO), "census_schema_missing"
        )
        self.assertIncomplete(
            self.evaluate(CENSUS_ZERO.replace("unminted=0", "unminted="), FILES_ZERO), "census_malformed"
        )

    def test_the_full_v33_answer_is_drained(self):
        self.assertEqual(22, len(V33_DB_KEYS))
        done = self.evaluate(CENSUS_ZERO, FILES_ZERO)

        self.assertEqual(0, done.returncode, done.stdout + done.stderr)
        self.assertEqual("verdict=drained", done.stdout.strip().splitlines()[-1])
        for key in V33_DB_KEYS:
            self.assertIn(f"{key}=0", done.stdout)

    def test_the_full_v34_answer_is_drained(self):
        self.assertEqual(18, len(V34_DB_KEYS))
        done = self.evaluate(CENSUS_V34_ZERO, FILES_ZERO)

        self.assertEqual(0, done.returncode, done.stdout + done.stderr)
        self.assertIn("schema=34", done.stdout)
        self.assertEqual("verdict=drained", done.stdout.strip().splitlines()[-1])

    def test_a_required_key_removed_is_incomplete_although_the_census_says_drained(self):
        for schema, keys in ((33, V33_DB_KEYS), (34, V34_DB_KEYS)):
            for missing in keys:
                with self.subTest(schema=schema, missing=missing):
                    answer = census(schema, [key for key in keys if key != missing])
                    self.assertIn("verdict=drained", answer)
                    self.assertIncomplete(self.evaluate(answer, FILES_ZERO), "census_key_missing")

    def test_a_v34_answer_still_reporting_a_dropped_table_is_incomplete(self):
        self.assertIncomplete(
            self.evaluate(census(34, V33_DB_KEYS), FILES_ZERO), "census_key_unknown"
        )

    def test_a_v33_answer_without_the_dropped_tables_is_incomplete(self):
        self.assertIncomplete(
            self.evaluate(census(33, V34_DB_KEYS), FILES_ZERO), "census_key_missing"
        )

    def test_an_unknown_key_is_incomplete(self):
        answer = census(33, V33_DB_KEYS + ["paths.documents.newColumn"])

        self.assertIncomplete(self.evaluate(answer, FILES_ZERO), "census_key_unknown")

    def test_a_duplicated_key_is_incomplete(self):
        answer = census(34, V34_DB_KEYS + ["migration_pending.unknown"])

        self.assertIncomplete(self.evaluate(answer, FILES_ZERO), "census_key_duplicated")

    def test_a_schema_without_a_key_set_is_incomplete(self):
        self.assertIncomplete(
            self.evaluate(census(35, V34_DB_KEYS), FILES_ZERO), "census_schema_unsupported"
        )

    def test_an_overdue_journal_row_on_v34_is_still_not_drained(self):
        answer = CENSUS_V34_ZERO.replace("commit_journal.overdue=0", "commit_journal.overdue=1")
        done = self.evaluate(answer.replace("verdict=drained", "verdict=not_drained"), FILES_ZERO)

        self.assertEqual(1, done.returncode, done.stdout + done.stderr)
        self.assertIn("verdict=not_drained (1 counters above zero)", done.stdout)


if __name__ == "__main__":
    unittest.main()
