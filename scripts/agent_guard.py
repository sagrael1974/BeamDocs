"""Claude Code PreToolUse guard for two always-on git rules from AGENTS.md.

1. No file edits on `main`: Edit/Write/NotebookEdit on a tracked (not ignored)
   path inside a git checkout whose branch is `main` is refused. The branch is
   read from the edited file's own checkout, so parallel sessions in separate
   worktrees are judged by their own branch, not by the session directory.
2. No `git commit -a` / `--all`: stage explicit paths instead.

The hook reads the tool call as JSON on stdin. Exit code 2 refuses the call and
shows stderr to the agent; exit code 0 lets it through. Anything the guard
cannot judge (no git, path outside a checkout, malformed input) is let through:
the rules in AGENTS.md still apply, the hook only catches the common slip.

Rafael can allow edits on `main` for one session by starting it with
BEAMDOCS_ALLOW_MAIN_EDIT=1 in the environment.
"""
import json
import os
import re
import subprocess
import sys

EDIT_TOOLS = {"Edit", "Write", "NotebookEdit"}
SHELL_TOOLS = {"Bash", "PowerShell"}
PROTECTED_BRANCHES = {"main"}

# `git commit` in command position (start of the command or after `;`, `&`,
# `|`, `(` or a newline), followed within the same segment by `--all` or a short
# flag cluster containing `a` (`-a`, `-am`, `-qa`). `--amend` and
# `--allow-empty` are long options and do not match; `git commit -a` quoted in
# a message or an echo is not in command position.
_COMMIT_ALL = re.compile(
    r"(?:^|[;&|(\n])\s*git(?:\s+-C\s+\S+)?\s+commit\b[^;&|\n]*?\s(?:--all\b|-[A-Za-z]*a[A-Za-z]*\b)"
)


def commits_all(command):
    return bool(_COMMIT_ALL.search(command or ""))


def _git(directory, *args):
    try:
        result = subprocess.run(
            ["git", "-C", directory, *args],
            capture_output=True,
            text=True,
            timeout=10,
        )
    except (OSError, subprocess.SubprocessError):
        return None
    return result


def _existing_dir(path):
    directory = os.path.dirname(os.path.abspath(path))
    while directory and not os.path.isdir(directory):
        parent = os.path.dirname(directory)
        if parent == directory:
            return None
        directory = parent
    return directory or None


def branch_of(path):
    """Branch of the checkout that contains `path`, or None when not judgeable."""
    directory = _existing_dir(path)
    if directory is None:
        return None
    result = _git(directory, "rev-parse", "--abbrev-ref", "HEAD")
    if result is None or result.returncode != 0:
        return None
    return result.stdout.strip() or None


def is_ignored(path):
    directory = _existing_dir(path)
    if directory is None:
        return False
    result = _git(directory, "check-ignore", "-q", os.path.abspath(path))
    return result is not None and result.returncode == 0


def edit_refusal(path):
    if not path or os.environ.get("BEAMDOCS_ALLOW_MAIN_EDIT") == "1":
        return None
    branch = branch_of(path)
    if branch not in PROTECTED_BRANCHES or is_ignored(path):
        return None
    return (
        "Refused by scripts/agent_guard.py: this checkout is on `main`. "
        "Create `codex/<topic>` before the first edit (AGENTS.md -> Git Discipline)."
    )


def shell_refusal(command):
    if commits_all(command):
        return (
            "Refused by scripts/agent_guard.py: `git commit -a`/`--all` stages "
            "everything. Stage explicit paths (AGENTS.md -> Git Discipline)."
        )
    return None


def decide(call):
    tool = call.get("tool_name")
    tool_input = call.get("tool_input") or {}
    if tool in EDIT_TOOLS:
        return edit_refusal(tool_input.get("file_path") or tool_input.get("notebook_path"))
    if tool in SHELL_TOOLS:
        return shell_refusal(tool_input.get("command"))
    return None


def main():
    try:
        call = json.load(sys.stdin)
    except (ValueError, OSError):
        return 0
    refusal = decide(call) if isinstance(call, dict) else None
    if refusal:
        print(refusal, file=sys.stderr)
        return 2
    return 0


if __name__ == "__main__":
    sys.exit(main())
