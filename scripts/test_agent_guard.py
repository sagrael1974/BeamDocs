import os
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import agent_guard


def _git(repo, *args):
    subprocess.run(["git", "-C", repo, *args], check=True, capture_output=True)


class CommitAllTest(unittest.TestCase):
    def test_refuses_all_flags(self):
        for command in [
            "git commit -a -m x",
            "git commit -am x",
            "git commit -qam x",
            "git commit --all -m x",
            "git -C repo commit -a",
            "git status; git commit -a",
        ]:
            self.assertTrue(agent_guard.commits_all(command), command)

    def test_allows_explicit_commits(self):
        for command in [
            "git commit -m x",
            "git commit -q -F msg.txt",
            "git commit --amend --no-edit",
            "git commit --allow-empty -m x",
            "git add -A docs && git commit -m x",
            "git log --all; git commit -m x",
            "printf '%s\\n' 'Probed: git commit -a is refused' > msg.txt",
            "echo \"never run git commit -a\"",
            "",
        ]:
            self.assertFalse(agent_guard.commits_all(command), command)

    def test_shell_tools_are_judged(self):
        for tool in ["Bash", "PowerShell"]:
            call = {"tool_name": tool, "tool_input": {"command": "git commit -am x"}}
            self.assertIsNotNone(agent_guard.decide(call))


class EditOnMainTest(unittest.TestCase):
    def setUp(self):
        self._tmp = tempfile.TemporaryDirectory()
        self.repo = self._tmp.name
        _git(self.repo, "init", "-q", "-b", "main")
        _git(self.repo, "config", "user.email", "guard@example.invalid")
        _git(self.repo, "config", "user.name", "guard")
        Path(self.repo, ".gitignore").write_text("scratch/\n")
        Path(self.repo, "a.md").write_text("a\n")
        _git(self.repo, "add", ".")
        _git(self.repo, "commit", "-q", "-m", "init")
        self._env = os.environ.pop("BEAMDOCS_ALLOW_MAIN_EDIT", None)

    def tearDown(self):
        if self._env is not None:
            os.environ["BEAMDOCS_ALLOW_MAIN_EDIT"] = self._env
        else:
            os.environ.pop("BEAMDOCS_ALLOW_MAIN_EDIT", None)
        self._tmp.cleanup()

    def _edit(self, *parts, tool="Edit"):
        call = {"tool_name": tool, "tool_input": {"file_path": os.path.join(self.repo, *parts)}}
        return agent_guard.decide(call)

    def test_refuses_tracked_and_new_files_on_main(self):
        self.assertIsNotNone(self._edit("a.md"))
        self.assertIsNotNone(self._edit("new", "dir", "b.md", tool="Write"))

    def test_allows_ignored_paths_on_main(self):
        self.assertIsNone(self._edit("scratch", "notes.md", tool="Write"))

    def test_allows_edits_on_a_topic_branch(self):
        _git(self.repo, "switch", "-q", "-c", "codex/topic")
        self.assertIsNone(self._edit("a.md"))

    def test_allows_paths_outside_a_checkout(self):
        with tempfile.TemporaryDirectory() as outside:
            call = {"tool_name": "Write", "tool_input": {"file_path": os.path.join(outside, "x.md")}}
            self.assertIsNone(agent_guard.decide(call))

    def test_override_allows_main(self):
        os.environ["BEAMDOCS_ALLOW_MAIN_EDIT"] = "1"
        self.assertIsNone(self._edit("a.md"))


if __name__ == "__main__":
    unittest.main()
