"""Unit tests for scripts/qa (fake adb runner, no device needed).

Run: python -I scripts/qa/test_device.py
"""
import io
import json
import os
import struct
import sys
import tempfile
import unittest
import zlib

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import device as dv  # noqa: E402
import run_scenario as rs  # noqa: E402

XML = (
    '<?xml version="1.0"?><hierarchy>'
    '<node package="com.rafaelpaula.beamdocs" text="" resource-id="" content-desc="" bounds="[0,0][1080,2400]">'
    '<node package="com.rafaelpaula.beamdocs" text="Alpha label" resource-id="app:id/alpha" content-desc="" bounds="[100,200][300,400]"/>'
    '<node package="com.rafaelpaula.beamdocs" text="" resource-id="app:id/beta" content-desc="Beta desc" bounds="[0,1000][200,1100]"/>'
    '</node></hierarchy>'
)


def png(width, height, pixel, ctype=2, filter_type=0):
    ch = {2: 3, 6: 4}[ctype]
    rows = b"".join(bytes([filter_type]) + bytes(pixel) * width for _ in range(height))
    assert len(pixel) == ch

    def chunk(kind, body):
        return struct.pack(">I", len(body)) + kind + body + struct.pack(">I", zlib.crc32(kind + body))

    ihdr = struct.pack(">IIBBBBB", width, height, 8, ctype, 0, 0, 0)
    return dv.PNG_MAGIC + chunk(b"IHDR", ihdr) + chunk(b"IDAT", zlib.compress(rows)) + chunk(b"IEND", b"")


class FakeAdb:
    """Records calls; answers by simple rules. `xml` is what the dump returns."""

    def __init__(self, avd="BeamDocs_D0", xml=XML, shot=None, xml_seq=None):
        self.calls, self.avd, self.xml, self.shot, self.xml_seq = [], avd, xml, shot, xml_seq

    def __call__(self, args, timeout=60):
        self.calls.append(list(args))
        rest = args[2:] if args[:1] == ["-s"] else args
        if rest[:3] == ["emu", "avd", "name"]:
            return dv.Result(0, (self.avd + "\r\nOK\r\n").encode())
        if rest[:2] == ["shell", "uiautomator"]:
            return dv.Result(0, b"UI hierchary dumped to: /sdcard/bd_qa_dump.xml")
        if rest[:1] == ["pull"]:
            data = self.xml if rest[1].endswith(".xml") else self.shot
            if self.xml_seq and rest[1].endswith(".xml"):
                data = self.xml_seq.pop(0) if len(self.xml_seq) > 1 else self.xml_seq[0]
            mode = "w" if isinstance(data, str) else "wb"
            with open(rest[2], mode, **({"encoding": "utf-8"} if mode == "w" else {})) as fh:
                fh.write(data)
            return dv.Result(0, b"1 file pulled")
        if rest[:1] == ["install"]:
            return dv.Result(0, b"Success")
        return dv.Result(0, b"")


def make_device(**kw):
    fake = FakeAdb(**kw)
    return dv.Device("emulator-5554", fake), fake


def run(steps, fake_kw=None, sleep=lambda s: None):
    dev, fake = make_device(**(fake_kw or {}))
    out = tempfile.mkdtemp()
    lines = []
    ok = rs.run_scenario({"name": "t", "steps": steps}, dev, out, echo=lines.append, sleep=sleep)
    return ok, lines, fake, out


class GuardTests(unittest.TestCase):
    def test_refuses_physical_serial_without_any_adb_call(self):
        fake = FakeAdb()
        with self.assertRaises(dv.QaError):
            dv.Device("YH5XJZ6PCY6LZTSW", fake)
        self.assertEqual(fake.calls, [])

    def test_refuses_other_avd(self):
        with self.assertRaises(dv.QaError):
            dv.Device("emulator-5554", FakeAdb(avd="Pixel_9"))

    def test_accepts_d0_and_d1(self):
        for name in dv.ALLOWED_AVDS:
            self.assertEqual(dv.Device("emulator-5556", FakeAdb(avd=name)).avd, name)

    def test_accepts_d2_explicitly(self):
        self.assertIn("BeamDocs_D2", dv.ALLOWED_AVDS)
        self.assertEqual(dv.Device("emulator-5554", FakeAdb(avd="BeamDocs_D2")).avd, "BeamDocs_D2")

    def test_still_refuses_phone_and_foreign_avd_with_d2_allowed(self):
        with self.assertRaises(dv.QaError):
            dv.Device("yh5xjz6pcy6lztsw", FakeAdb(avd="BeamDocs_D2"))
        with self.assertRaises(dv.QaError):
            dv.Device("emulator-5554", FakeAdb(avd="Pixel_9"))

    def test_avd_check_is_first_call(self):
        _, fake = make_device()
        self.assertEqual(fake.calls[0], ["-s", "emulator-5554", "emu", "avd", "name"])

    def test_cli_refuses_with_nonzero_exit(self):
        fake = FakeAdb(avd="Pixel_9")
        path = os.path.join(tempfile.mkdtemp(), "s.json")
        with open(path, "w") as fh:
            json.dump({"name": "x", "steps": [{"kind": "launch"}]}, fh)
        buf, old = io.StringIO(), sys.stdout
        sys.stdout = buf
        try:
            code = rs.main([path, "--serial", "emulator-5554", "--out", tempfile.mkdtemp()], run=fake)
        finally:
            sys.stdout = old
        self.assertNotEqual(code, 0)
        self.assertEqual(len(fake.calls), 1)


class ParsingTests(unittest.TestCase):
    def test_bounds_and_selectors(self):
        nodes = dv.parse_nodes(XML)
        sel = dv.selector_of({"text": "Alpha label"})
        self.assertEqual(dv.center(dv.find_nodes(nodes, sel)[0]["bounds"]), (200, 300))
        self.assertEqual(len(dv.find_nodes(nodes, dv.selector_of({"text": "Alpha", "match": "contains"}))), 1)
        self.assertEqual(dv.find_nodes(nodes, dv.selector_of({"text": "Alpha"})), [])
        self.assertEqual(len(dv.find_nodes(nodes, dv.selector_of({"resource_id": "app:id/beta"}))), 1)
        self.assertEqual(len(dv.find_nodes(nodes, dv.selector_of({"content_desc": "Beta desc"}))), 1)

    def test_selector_needs_exactly_one_key(self):
        with self.assertRaises(dv.QaError):
            dv.selector_of({"text": "a", "resource_id": "b"})
        with self.assertRaises(dv.QaError):
            dv.selector_of({})

    def test_msys_flag_only_for_sdcard(self):
        self.assertTrue(dv.needs_msys_fix(["shell", "screencap", "-p", "/sdcard/x.png"]))
        self.assertFalse(dv.needs_msys_fix(["shell", "input", "tap", "1", "2"]))

    def test_find_adb_prefers_sdk_env_then_path(self):
        found = dv.find_adb({"ANDROID_HOME": "/sdk"}, which=lambda n: "/path/adb",
                            exists=lambda p: p.replace("\\", "/") == "/sdk/platform-tools/adb.exe")
        self.assertTrue(found.replace("\\", "/").endswith("platform-tools/adb.exe"))
        self.assertEqual(dv.find_adb({}, which=lambda n: "/path/adb", exists=lambda p: False), "/path/adb")


class PngTests(unittest.TestCase):
    def test_black_rgb_and_rgba(self):
        self.assertTrue(dv.png_is_black(png(4, 3, (0, 0, 0))))
        self.assertTrue(dv.png_is_black(png(4, 3, (0, 0, 0, 255), ctype=6)))

    def test_non_black(self):
        self.assertFalse(dv.png_is_black(png(4, 3, (0, 0, 1))))
        self.assertFalse(dv.png_is_black(png(4, 3, (9, 0, 0, 255), ctype=6)))

    def test_sub_filter_black_rgba(self):
        # Sub filter: first pixel raw (0,0,0,255), the rest raw zero -> all black.
        row = bytes([1, 0, 0, 0, 255]) + bytes(4 * 3)
        data = struct.pack(">IIBBBBB", 4, 1, 8, 6, 0, 0, 0)

        def chunk(kind, body):
            return struct.pack(">I", len(body)) + kind + body + struct.pack(">I", zlib.crc32(kind + body))

        blob = dv.PNG_MAGIC + chunk(b"IHDR", data) + chunk(b"IDAT", zlib.compress(row)) + chunk(b"IEND", b"")
        self.assertTrue(dv.png_is_black(blob))

    def test_screenshot_black_is_recorded_not_failed(self):
        ok, lines, fake, out = run([{"kind": "screenshot"}], {"shot": png(4, 3, (0, 0, 0))})
        self.assertTrue(ok)
        self.assertIn("black (FLAG_SECURE)", lines[0])

    def test_screenshot_uses_screencap_and_pull(self):
        ok, lines, fake, out = run([{"kind": "screenshot"}], {"shot": png(4, 3, (5, 5, 5))})
        flat = [" ".join(c) for c in fake.calls]
        self.assertTrue(any("screencap -p /sdcard/" in c for c in flat))
        self.assertFalse(any("exec-out" in c for c in flat))
        self.assertTrue(lines[0].startswith("PASS 1 screenshot"))


class ScenarioTests(unittest.TestCase):
    def test_tap_hits_center_and_writes_evidence(self):
        ok, lines, fake, out = run([{"kind": "tap", "text": "Alpha label"}])
        self.assertTrue(ok)
        self.assertIn(["-s", "emulator-5554", "shell", "input", "tap", "200", "300"], fake.calls)
        for name in ("result.json", "log.txt", "01_tap.xml"):
            self.assertTrue(os.path.exists(os.path.join(out, name)), name)
        self.assertEqual(lines[-1], "SCENARIO PASS t")

    def test_stop_on_first_failure(self):
        ok, lines, fake, out = run([{"kind": "assert_present", "text": "Nope"}, {"kind": "back"}])
        self.assertFalse(ok)
        self.assertEqual(len(lines), 2)
        self.assertTrue(lines[0].startswith("FAIL 1 assert_present"))
        self.assertEqual(lines[1], "SCENARIO FAIL t")
        self.assertNotIn(["-s", "emulator-5554", "shell", "input", "keyevent", "KEYCODE_BACK"], fake.calls)

    def test_continue_on_fail_keeps_going_but_scenario_fails(self):
        ok, lines, fake, out = run([
            {"kind": "assert_present", "text": "Nope", "continue_on_fail": True},
            {"kind": "back"},
        ])
        self.assertFalse(ok)
        self.assertEqual([l.split()[0] for l in lines[:2]], ["FAIL", "PASS"])
        self.assertIn(["-s", "emulator-5554", "shell", "input", "keyevent", "KEYCODE_BACK"], fake.calls)
        with open(os.path.join(out, "result.json")) as fh:
            self.assertFalse(json.load(fh)["pass"])

    def test_assert_absent(self):
        ok, _, _, _ = run([{"kind": "assert_absent", "text": "Nope"}])
        self.assertTrue(ok)
        ok, _, _, _ = run([{"kind": "assert_absent", "text": "Alpha label"}])
        self.assertFalse(ok)

    def test_wait_for_polls_until_found_and_times_out(self):
        empty = '<hierarchy><node package="com.rafaelpaula.beamdocs" text="" resource-id="" content-desc="" bounds="[0,0][1,1]"/></hierarchy>'
        ok, lines, fake, _ = run([{"kind": "wait_for", "text": "Alpha label", "timeout_ms": 5000}],
                                 {"xml_seq": [empty, empty, XML]})
        self.assertTrue(ok)
        ticks = iter(range(0, 100))
        dev, _ = make_device(xml=empty)
        r = rs.Runner(dev, tempfile.mkdtemp(), sleep=lambda s: None, clock=lambda: next(ticks))
        with self.assertRaises(dv.QaError):
            r.run_step(1, {"kind": "wait_for", "text": "Alpha label", "timeout_ms": 3000})

    def test_install_is_always_replace_never_uninstall(self):
        apk = os.path.join(tempfile.mkdtemp(), "a.apk")
        open(apk, "wb").close()
        ok, lines, fake, _ = run([{"kind": "install", "apk": apk}])
        self.assertTrue(ok)
        flat = [" ".join(c) for c in fake.calls]
        self.assertTrue(any(" install -r " in c for c in flat))
        self.assertFalse(any("uninstall" in c or "pm clear" in c for c in flat))

    def test_font_scale_wm_size_and_validation(self):
        ok, lines, fake, _ = run([{"kind": "font_scale", "value": 2.0},
                                  {"kind": "wm_size", "size": "720x1280"},
                                  {"kind": "wm_size", "size": "reset"}])
        self.assertTrue(ok)
        self.assertIn(["-s", "emulator-5554", "shell", "settings", "put", "system", "font_scale", "2.0"], fake.calls)
        ok, lines, _, _ = run([{"kind": "wm_size", "size": "1;rm -rf"}])
        self.assertFalse(ok)

    def test_stdout_never_contains_dump_text(self):
        secret = XML.replace("Alpha label", "SECRET-TITLE-123")
        ok, lines, fake, out = run([{"kind": "dump"}, {"kind": "tap", "text": "SECRET-TITLE-123"},
                                    {"kind": "assert_present", "text": "SECRET-TITLE-123"},
                                    {"kind": "assert_present", "text": "Missing"}], {"xml": secret})
        joined = "\n".join(lines)
        self.assertIn("saved 01_dump.xml (3 nodes)", joined)
        # Only the selector strings the scenario itself names may appear.
        self.assertNotIn("app:id/alpha", joined)
        self.assertNotIn("Beta desc", joined)

    def test_assert_absent_fails_when_app_not_on_screen(self):
        other = XML.replace("com.rafaelpaula.beamdocs", "com.android.launcher")
        ok, lines, _, _ = run([{"kind": "assert_absent", "text": "Nope"}], {"xml": other})
        self.assertFalse(ok)
        self.assertIn("not in the foreground", lines[0])

    def test_negative_tap_index_fails(self):
        ok, _, fake, _ = run([{"kind": "tap", "text": "Alpha label", "index": -1}])
        self.assertFalse(ok)
        self.assertFalse(any("tap" in c for c in fake.calls))

    def test_wait_for_survives_a_failed_dump(self):
        class Flaky(FakeAdb):
            n = 0

            def __call__(self, args, timeout=60):
                if "uiautomator" in args:
                    Flaky.n += 1
                    if Flaky.n <= 3:
                        return dv.Result(0, b"ERROR: could not get idle state")
                return FakeAdb.__call__(self, args, timeout)

        dev = dv.Device("emulator-5554", Flaky())
        r = rs.Runner(dev, tempfile.mkdtemp(), sleep=lambda s: None)
        self.assertIn("found", r.run_step(1, {"kind": "wait_for", "text": "Alpha label"}))

    def test_unknown_kind_rejected_at_load(self):
        path = os.path.join(tempfile.mkdtemp(), "s.json")
        with open(path, "w") as fh:
            json.dump({"name": "x", "steps": [{"kind": "uninstall"}]}, fh)
        with self.assertRaises(dv.QaError):
            rs.load_scenario(path)


if __name__ == "__main__":
    unittest.main()
