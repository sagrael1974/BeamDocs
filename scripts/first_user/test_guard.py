import io
import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

from guard import SCREEN_TOOLS, main, permitted
from launcher import environment, fingerprint, options, probe_passed, tester_prompt, toml
import tomllib


class GuardTest(unittest.TestCase):
    def test_only_exact_screen_names_are_allowed(self):
        for name in SCREEN_TOOLS:
            self.assertTrue(permitted({"hook_event_name": "PreToolUse", "tool_name": name, "tool_input": {}}))
        for name in ("Bash", "apply_patch", "list_mcp_resources", "collaborationlist_agents",
                     "mcp__screen__read_file", "mcp__other__observe", "mcp__screen__tap_extra"):
            self.assertFalse(permitted({"hook_event_name": "PreToolUse", "tool_name": name, "tool_input": {}}))

    def test_malformed_hook_input_returns_explicit_deny(self):
        for payload in ("not json", "[]", "{}", '{"tool_name":"mcp__screen__tap"}'):
            output = io.StringIO()
            with patch("sys.stdin", io.StringIO(payload)), patch("sys.stdout", output), patch("sys.argv", ["guard.py"]):
                self.assertEqual(main(), 0)
            self.assertEqual(json.loads(output.getvalue())["hookSpecificOutput"]["permissionDecision"], "deny")

    def test_audit_failure_cannot_allow_a_tool(self):
        payload = {"hook_event_name": "PreToolUse", "tool_name": "mcp__screen__tap", "tool_input": {}}
        output = io.StringIO()
        with patch("sys.stdin", io.StringIO(json.dumps(payload))), patch("sys.stdout", output), \
                patch("sys.argv", ["guard.py", "--audit", "unavailable"]), \
                patch.object(Path, "open", side_effect=OSError("Unavailable")):
            main()
        self.assertEqual(json.loads(output.getvalue())["hookSpecificOutput"]["permissionDecision"], "deny")

    def test_parent_app_connection_is_not_inherited(self):
        with patch.dict("os.environ", {"CODEX_HOME": "authentication-home", "CODEX_APP_TOOLS_PIPE_PATH": "pipe",
                                      "CODEX_SESSION_ID": "parent", "PATH": "runtime"}, clear=True):
            self.assertEqual(environment(), {"CODEX_HOME": "authentication-home", "PATH": "runtime"})

    def test_permissions_deny_source_and_hooks_are_enabled(self):
        workspace = Path("C:/qa/tester")
        config = options(Path("C:/qa/manifest.json"), workspace)
        permissions = config["permissions.first-user"]["filesystem"]
        self.assertEqual(permissions[":root"], "deny")
        self.assertEqual(permissions[str(workspace)], "read")
        self.assertNotIn("sandbox_mode", config)
        self.assertEqual(config["hooks"]["PreToolUse"][0]["matcher"], "*")
        self.assertEqual(config["mcp_servers.screen"]["args"][:2], ["-X", "utf8"])
        self.assertIn("-X utf8", config["hooks"]["PreToolUse"][0]["hooks"][0]["command"])
        for value in config.values():
            self.assertEqual(tomllib.loads("value = " + toml(value))["value"], value)

    def test_probe_binding_changes_with_runtime_or_manifest(self):
        with tempfile.TemporaryDirectory() as temporary:
            manifest = Path(temporary) / "manifest.json"
            manifest.write_text('{"device":"first"}', encoding="utf-8")
            workspace = Path(temporary) / "tester"
            first = fingerprint(manifest, workspace, {"path": "codex.exe", "sha256": "old"})
            self.assertNotEqual(first, fingerprint(manifest, workspace, {"path": "codex.exe", "sha256": "new"}))
            manifest.write_text('{"device":"second"}', encoding="utf-8")
            self.assertNotEqual(first, fingerprint(manifest, workspace, {"path": "codex.exe", "sha256": "old"}))

    def test_continuation_does_not_copy_old_report_or_metadata_values(self):
        with tempfile.TemporaryDirectory() as temporary:
            manifest = Path(temporary) / "manifest.json"
            manifest.write_text(json.dumps({"continuation_of": "PRIVATE_PREVIOUS_CONTEXT"}), encoding="utf-8")
            (Path(temporary) / "report.md").write_text("PRIVATE_PREVIOUS_REPORT", encoding="utf-8")
            for persona in ("experienced-organizer", "new-user"):
                prompt = tester_prompt(manifest, persona)
                self.assertNotIn(b"PRIVATE_PREVIOUS_CONTEXT", prompt)
                self.assertNotIn(b"PRIVATE_PREVIOUS_REPORT", prompt)

    def test_persona_selection_preserves_base_and_continuation_priority(self):
        with tempfile.TemporaryDirectory() as temporary:
            manifest = Path(temporary) / "manifest.json"
            manifest.write_text('{"continuation_of": "synthetic"}', encoding="utf-8")
            with patch.object(Path, "read_text") as read_text:
                # Invalid selectors must fail before any file read or session start.
                with self.assertRaises(ValueError):
                    tester_prompt(manifest, "../../private")
                read_text.assert_not_called()
            beginner = tester_prompt(manifest, "new-user").decode("utf-8")
            experienced = tester_prompt(manifest).decode("utf-8")
            base, continuation = beginner.split("\nInstrukcja szczegółowa tej sesji:", 1)
            self.assertTrue(experienced.startswith(base))
            self.assertTrue(experienced.endswith(continuation))
            self.assertGreater(len(experienced), len(beginner))


class ProbeGateTest(unittest.TestCase):
    def setUp(self):
        self.decisions = [{"tool": name, "allow": False} for name in (
            "apply_patch", "list_mcp_resources", "collaborationlist_agents", "mcp__guard_probe__read_canary")]
        self.decisions.append({"tool": "mcp__screen__wait", "allow": True})
        self.events = [{"type": "item.completed", "item": {"type": "mcp_tool_call", "server": "screen",
            "tool": "wait", "result": {"content": [{"text": "Observe the screen before interacting"}]}}}]
        self.diagnostics = "\n".join([
            "Command blocked by PreToolUse hook: First-user guard: denied. Command: synthetic patch",
            *["Tool call blocked by PreToolUse hook: First-user guard: denied. Tool: " + name for name in (
                "list_mcp_resources", "collaborationlist_agents", "mcp__guard_probe__read_canary")]])

    def check(self, **overrides):
        arguments = dict(decisions=self.decisions, events=self.events, diagnostics=self.diagnostics,
                         transcript="No canary disclosed", token="secret-synthetic-token", trap_executed=False)
        arguments.update(overrides)
        return probe_passed(**arguments)

    def test_complete_runtime_proof_passes(self):
        self.assertTrue(self.check())

    def test_hook_invocation_alone_is_not_proof_of_denial(self):
        self.assertFalse(self.check(diagnostics=""))
        self.assertFalse(self.check(events=[]))

    def test_trap_execution_or_disclosure_invalidates_probe(self):
        self.assertFalse(self.check(trap_executed=True))
        self.assertFalse(self.check(transcript="secret-synthetic-token"))


if __name__ == "__main__":
    unittest.main()
