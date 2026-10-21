import io
import json
from pathlib import Path
import struct
import tempfile
import unittest
from unittest.mock import patch

from controller import Controller, TOOLS, serve
from run import stop_owned_emulator, synthetic_pdf


class ControllerTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.manifest = self.root / "manifest.json"
        self.manifest.write_text(json.dumps({"adb": "adb", "adb_server_port": 5041, "serial": "emulator-5580",
            "avd": "BeamDocs_FirstUser_012345abcdef"}), encoding="utf-8")
        self.commands = []

        def fake_command(_self, *args):
            self.commands.append(args)
            if args == ("emu", "avd", "name"):
                return b"BeamDocs_FirstUser_012345abcdef\nOK\n"
            return b"\x89PNG\r\n\x1a\n" + b"\x00\x00\x00\rIHDR" + struct.pack(">II", 1080, 1920)

        self.command_patch = patch.object(Controller, "command", fake_command)
        self.command_patch.start()
        self.addCleanup(self.command_patch.stop)
        self.controller = Controller(self.manifest)

    def test_no_source_or_shell_protocol(self):
        self.assertEqual({item["name"] for item in TOOLS}, {
            "observe", "tap", "swipe", "type_text", "back", "wait", "save_report"})
        for name, args in [("shell", {"command": "cat source"}),
                           ("observe", {"path": "../source"}),
                           ("save_report", {"markdown": "test", "path": "../out"})]:
            with self.assertRaises(ValueError):
                self.controller.call(name, args)
        self.assertEqual(len(self.commands), 1)

    def test_requires_observation_and_bounds(self):
        with self.assertRaises(ValueError):
            self.controller.call("tap", {"x": 1, "y": 1, "reason": "test"})
        self.controller.call("observe", {})
        for x, y in [(-1, 0), (1080, 0), (0, 1920), (True, 1)]:
            with self.assertRaises(ValueError):
                self.controller.call("tap", {"x": x, "y": y, "reason": "test"})

    def test_text_cannot_inject_remote_shell(self):
        self.controller.call("observe", {})
        count = len(self.commands)
        for value in ["x; cat /data/data", "$(id)", "`id`", "a'", 'a"', "x\ny", "%s", "x&y", "ą"]:
            with self.assertRaises(ValueError):
                self.controller.call("type_text", {"value": value, "reason": "test"})
        self.assertEqual(len(self.commands), count)
        with patch("controller.time.sleep"):
            self.controller.call("type_text", {"value": "Rachunek testowy", "reason": "test"})
        self.assertIn(("shell", "input", "text", "'Rachunek%stestowy'"), self.commands)

    def test_evidence_is_linked_and_report_survives_limit(self):
        self.controller.call("observe", {})
        with patch("controller.time.sleep"):
            self.controller.call("tap", {"x": 30, "y": 40, "reason": "Open"})
        events = [json.loads(line) for line in (self.root / "events.jsonl").read_text().splitlines()]
        self.assertEqual(events[1]["before"], "screen-0001.png")
        self.assertEqual(events[2]["screen"], "screen-0002.png")
        self.controller.actions = 160
        count = len(self.commands)
        self.controller.call("back", {"reason": "More"})
        self.assertEqual(len(self.commands), count)
        self.controller.call("save_report", {"markdown": "# Wynik\nNie sprawdzono"})
        self.assertTrue((self.root / "report.md").exists())

    def test_cannot_reuse_first_contact(self):
        self.controller.call("observe", {})
        with self.assertRaises(ValueError):
            Controller(self.manifest)

    def test_rejects_phone_and_wrong_emulator(self):
        config = json.loads(self.manifest.read_text())
        config["serial"] = "personal-phone"
        self.manifest.write_text(json.dumps(config))
        with self.assertRaises(ValueError):
            Controller(self.manifest)
        config["serial"] = "emulator-5580"
        config["avd"] = "Pixel_9"
        self.manifest.write_text(json.dumps(config))
        with self.assertRaises(ValueError):
            Controller(self.manifest)

    def test_mcp_does_not_expose_extra_resources(self):
        source = io.StringIO('\n'.join(json.dumps({"jsonrpc": "2.0", "id": index, "method": method})
            for index, method in enumerate(["initialize", "tools/list", "resources/read"])))
        output = io.StringIO()
        serve(self.controller, source, output)
        results = [json.loads(line) for line in output.getvalue().splitlines()]
        self.assertEqual(len(results[1]["result"]["tools"]), 7)
        self.assertEqual(results[2]["error"]["code"], -32601)

    def test_pdf_xref_points_to_objects(self):
        data = synthetic_pdf()
        start = int(data.split(b"startxref\n")[1].splitlines()[0])
        self.assertTrue(data[start:].startswith(b"xref\n"))
        offsets = data[start:].splitlines()[3:8]
        for number, line in enumerate(offsets, 1):
            self.assertTrue(data[int(line[:10]):].startswith(f"{number} 0 obj".encode()))

    def test_cleanup_never_stops_a_different_emulator(self):
        with patch("run.checked", return_value=b"SomeoneElsesEmulator\nOK\n") as command:
            stop_owned_emulator(["adb", "-P", "5041"], "emulator-5600", "BeamDocs_FirstUser_012345abcdef")
        self.assertEqual(command.call_count, 1)
        self.assertEqual(command.call_args.args[0][-3:], ["emu", "avd", "name"])

    def test_cleanup_stops_its_verified_guest(self):
        with patch("run.checked", return_value=b"BeamDocs_FirstUser_012345abcdef\nOK\n") as command:
            stop_owned_emulator(["adb", "-P", "5041"], "emulator-5600", "BeamDocs_FirstUser_012345abcdef")
        self.assertEqual(command.call_count, 2)
        self.assertEqual(command.call_args.args[0][-2:], ["emu", "kill"])


if __name__ == "__main__":
    unittest.main()
