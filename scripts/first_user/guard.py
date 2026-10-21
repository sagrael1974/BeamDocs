"""Deny every model tool except the seven screen-controller MCP operations."""

import json
from pathlib import Path
import sys

SCREEN_TOOLS = frozenset("mcp__screen__" + name for name in (
    "observe", "tap", "swipe", "type_text", "back", "wait", "save_report"))


def permitted(call):
    return (isinstance(call, dict) and call.get("hook_event_name") == "PreToolUse"
            and call.get("tool_name") in SCREEN_TOOLS
            and isinstance(call.get("tool_input"), dict))


def main():
    try:
        call = json.load(sys.stdin)
    except (ValueError, OSError):
        call = None
    allow = permitted(call)
    # Record names and decisions, never commands, document text or tool output.
    if len(sys.argv) == 3 and sys.argv[1] == "--audit":
        try:
            with Path(sys.argv[2]).open("a", encoding="utf-8") as stream:
                stream.write(json.dumps({"tool": call.get("tool_name") if isinstance(call, dict) else None,
                                         "allow": allow}) + "\n")
        except OSError:
            allow = False
    if not allow:
        print(json.dumps({"hookSpecificOutput": {"hookEventName": "PreToolUse",
            "permissionDecision": "deny", "permissionDecisionReason":
            "First-user guard: only the dedicated screen controller is permitted."}}))
    return 0


if __name__ == "__main__":
    sys.exit(main())
