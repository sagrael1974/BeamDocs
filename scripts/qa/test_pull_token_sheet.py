"""Unit tests for scripts/qa/pull_token_sheet.py (fake adb, temporary directories, no device).

Run: python -I scripts/qa/test_pull_token_sheet.py
"""
import hashlib
import json
import os
import shutil
import struct
import sys
import tempfile
import unittest
import zlib

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import device as dv  # noqa: E402
import pull_token_sheet as pts  # noqa: E402

SHA = "a" * 40
OTHER_SHA = "b" * 40


def png(width, height, seed):
    rows = b"".join(b"\x00" + bytes([seed % 256, 7, 9]) * width for _ in range(height))

    def chunk(kind, body):
        return struct.pack(">I", len(body)) + kind + body + struct.pack(">I", zlib.crc32(kind + body))

    ihdr = struct.pack(">IIBBBBB", width, height, 8, 2, 0, 0, 0)
    return dv.PNG_MAGIC + chunk(b"IHDR", ihdr) + chunk(b"IDAT", zlib.compress(rows)) + chunk(b"IEND", b"")


def make_set(directory, sha=SHA, run_id="run-1", seed=0):
    """A complete, consistent run: 12 PNGs and the manifest written last."""
    os.makedirs(directory, exist_ok=True)
    entries = []
    for i, name in enumerate(pts.EXPECTED_NAMES):
        data = png(8, 10 + i, seed + i)
        with open(os.path.join(directory, name), "wb") as fh:
            fh.write(data)
        entries.append({"name": name, "width": 8, "height": 10 + i, "sha256": hashlib.sha256(data).hexdigest()})
    with open(os.path.join(directory, pts.MANIFEST), "w", encoding="utf-8") as fh:
        json.dump({"sha": sha, "runId": run_id, "files": entries}, fh)
    return directory


class FakeAdb:
    """Answers the AVD guard and copies `source` for `pull`; records every call."""

    def __init__(self, source, avd="BeamDocs_D1"):
        self.source, self.avd, self.calls = source, avd, []

    def __call__(self, args, timeout=60):
        self.calls.append(list(args))
        if args[2:5] == ["emu", "avd", "name"]:
            return dv.Result(0, (self.avd + "\r\nOK\r\n").encode())
        if "pull" in args:
            if self.source is None or not os.path.isdir(self.source):
                return dv.Result(1, b"", b"remote object does not exist")
            shutil.copytree(self.source, os.path.join(args[-1], pts.REMOTE_NAME))
            return dv.Result(0, b"12 files pulled")
        raise AssertionError("unexpected adb call %s" % args)


class PullTokenSheetTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, self.tmp, True)
        self.device = os.path.join(self.tmp, "device")
        self.root = os.path.join(self.tmp, "root")
        self.final = os.path.join(self.root, SHA[:8])

    def attempt(self, sha=SHA, serial="emulator-5554", avd="BeamDocs_D1"):
        adb = FakeAdb(self.device, avd)
        return pts.main(["--serial", serial, "--sha", sha, "--dest-root", self.root], run=adb), adb

    def assert_refused(self, rc):
        self.assertEqual(1, rc)
        self.assertFalse(os.path.exists(self.final), "a refused run must not publish")
        leftovers = [n for n in os.listdir(self.root) if n.startswith(".stage")] if os.path.isdir(self.root) else []
        self.assertEqual([], leftovers, "staging directory must be removed")

    def test_a_complete_run_is_published_under_the_short_sha(self):
        make_set(self.device)
        rc, _ = self.attempt()
        self.assertEqual(0, rc)
        self.assertEqual(sorted(pts.EXPECTED_NAMES + [pts.MANIFEST]), sorted(os.listdir(self.final)))

    def test_no_manifest_is_refused(self):
        make_set(self.device)
        os.remove(os.path.join(self.device, pts.MANIFEST))
        rc, _ = self.attempt()
        self.assert_refused(rc)

    def test_a_missing_png_is_refused(self):
        make_set(self.device)
        os.remove(os.path.join(self.device, pts.EXPECTED_NAMES[3]))
        rc, _ = self.attempt()
        self.assert_refused(rc)

    def test_an_extra_file_is_refused(self):
        make_set(self.device)
        with open(os.path.join(self.device, "stray.png"), "wb") as fh:
            fh.write(png(8, 8, 1))
        rc, _ = self.attempt()
        self.assert_refused(rc)

    def test_a_wrong_hash_is_refused(self):
        make_set(self.device)
        path = os.path.join(self.device, pts.EXPECTED_NAMES[0])
        data = bytearray(open(path, "rb").read())
        data[-20] ^= 0xFF  # same size, same header, different bytes
        with open(path, "wb") as fh:
            fh.write(bytes(data))
        rc, _ = self.attempt()
        self.assert_refused(rc)

    def test_a_wrong_size_in_the_manifest_is_refused(self):
        make_set(self.device)
        path = os.path.join(self.device, pts.MANIFEST)
        manifest = json.load(open(path, encoding="utf-8"))
        manifest["files"][0]["height"] += 1
        json.dump(manifest, open(path, "w", encoding="utf-8"))
        rc, _ = self.attempt()
        self.assert_refused(rc)

    def test_a_manifest_for_another_sha_is_refused(self):
        make_set(self.device, sha=OTHER_SHA)
        rc, _ = self.attempt()
        self.assert_refused(rc)

    def test_a_missing_remote_directory_is_refused(self):
        rc, _ = self.attempt()
        self.assert_refused(rc)

    def test_a_retry_replaces_the_set_and_a_failed_attempt_leaves_it_alone(self):
        make_set(self.device, run_id="run-1", seed=0)
        self.assertEqual(0, self.attempt()[0])
        before = {n: open(os.path.join(self.final, n), "rb").read() for n in os.listdir(self.final)}
        shutil.rmtree(self.device)
        make_set(self.device, run_id="run-2", seed=100)
        os.remove(os.path.join(self.device, pts.EXPECTED_NAMES[5]))  # the failed attempt
        rc, _ = self.attempt()
        self.assertEqual(1, rc)
        after = {n: open(os.path.join(self.final, n), "rb").read() for n in os.listdir(self.final)}
        self.assertEqual(before, after, "the published set must survive a failed attempt")
        shutil.rmtree(self.device)
        make_set(self.device, run_id="run-2", seed=100)  # the retry
        self.assertEqual(0, self.attempt()[0])
        self.assertEqual(13, len(os.listdir(self.final)))
        self.assertEqual("run-2", json.load(open(os.path.join(self.final, pts.MANIFEST), encoding="utf-8"))["runId"])
        self.assertEqual([n for n in os.listdir(self.root)], [SHA[:8]], "no staging or aside directory may remain")

    def test_other_devices_are_refused_before_any_pull(self):
        make_set(self.device)
        for serial, avd in (("7280e13d", "BeamDocs_D1"), ("emulator-5554", "BeamDocs_D0"), ("emulator-5554", "Pixel_9")):
            rc, adb = self.attempt(serial=serial, avd=avd)
            self.assert_refused(rc)
            self.assertFalse(any("pull" in call for call in adb.calls), "%s/%s must not be pulled from" % (serial, avd))

    def test_a_short_sha_is_refused(self):
        make_set(self.device)
        rc, adb = self.attempt(sha="abc123")
        self.assert_refused(rc)
        self.assertEqual([], adb.calls)


if __name__ == "__main__":
    unittest.main()
