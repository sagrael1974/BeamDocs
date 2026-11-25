"""Tests for scripts/finish_slice.py with a fake command runner (no gh, no git, no network).

Run: python -I scripts/test_finish_slice.py
"""
import json
import os
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import finish_slice as fs  # noqa: E402

SHA = "a" * 40
MERGE = "b" * 40
BRANCH = "codex/topic"
READ_ONLY = {("gh", "pr", "view"), ("gh", "pr", "list"), ("git", "worktree", "list"),
             ("git", "ls-remote", "--heads"), ("git", "show-ref", "--verify"), ("git", "-C", None)}


def pr_json(state="OPEN", base="main", sha=SHA, merge=None):
    return json.dumps({"headRefName": BRANCH, "headRepositoryOwner": {"login": "owner"},
                       "baseRefName": base, "headRefOid": sha, "state": state,
                       "mergeCommit": {"oid": merge} if merge else None})


class Fake:
    """Records every call; `rules` maps an argv prefix to (code, out, err) or a callable."""

    def __init__(self, main_path, wt_path=None, **kw):
        self.calls = []
        self.main_path = main_path
        self.wt_path = wt_path
        self.states = kw.get("states", [pr_json()])  # successive `gh pr view` answers
        self.children = kw.get("children", [])
        self.dirty = kw.get("dirty", "")
        self.check_code = kw.get("check_code", 0)
        self.merge_code = kw.get("merge_code", 0)
        self.local_branch = kw.get("local_branch", True)
        self.remote_branch = kw.get("remote_branch", True)
        self.remove_code = kw.get("remove_code", 0)
        self.removed = False
        self.agent_branch = kw.get("agent_branch", True)
        self.agent_ancestor = kw.get("agent_ancestor", True)

    def __call__(self, argv, cwd=None):
        self.calls.append(list(argv))
        a = argv
        if a[:3] == ["gh", "pr", "view"]:
            s = self.states[0] if len(self.states) == 1 else self.states.pop(0)
            return 0, s, ""
        if a[:3] == ["gh", "pr", "list"]:
            return 0, json.dumps([{"number": c} for c in self.children]), ""
        if a[:3] == ["git", "worktree", "list"]:
            out = f"worktree {self.main_path}\nHEAD x\nbranch refs/heads/other\n\n"
            if self.wt_path and not self.removed:
                out += f"worktree {self.wt_path}\nHEAD y\nbranch refs/heads/{BRANCH}\n\n"
            return 0, out, ""
        if a[:2] == ["git", "-C"]:
            return 0, self.dirty, ""
        if a[0] == "powershell":
            return self.check_code, "check output", ""
        if a[:3] == ["gh", "pr", "merge"]:
            return self.merge_code, "", "main is checked out elsewhere" if self.merge_code else ""
        if a[:3] == ["git", "worktree", "remove"]:
            if self.remove_code == 0:
                self.removed = True
                if self.wt_path:
                    import shutil
                    shutil.rmtree(self.wt_path, ignore_errors=True)
            return self.remove_code, "", "Filename too long" if self.remove_code else ""
        if a[0] == "cmd":
            import shutil
            shutil.rmtree(self.wt_path, ignore_errors=True)
            return 0, "", ""
        if a[:3] == ["git", "show-ref", "--verify"]:
            if "worktree-agent-" in a[-1]:
                return (0 if self.agent_branch else 1), "", ""
            return (0 if self.local_branch else 1), "", ""
        if a[:3] == ["git", "merge-base", "--is-ancestor"]:
            return (0 if self.agent_ancestor else 1), "", ""
        if a[:3] == ["git", "ls-remote", "--heads"]:
            return 0, (f"{SHA}\trefs/heads/{BRANCH}\n" if self.remote_branch else ""), ""
        return 0, "", ""

    def ran(self, *prefix):
        return [c for c in self.calls if c[:len(prefix)] == list(prefix)]

    def mutating(self):
        names = {("gh", "pr", "merge"), ("git", "worktree", "remove"), ("git", "worktree", "prune"),
                 ("git", "branch", "-D"), ("git", "push", "origin"), ("git", "fetch", "origin"),
                 ("cmd", "/c", "rd"), ("powershell", "-ExecutionPolicy", "Bypass")}
        return [c for c in self.calls if tuple(c[:3]) in names]


class FinishSliceTest(unittest.TestCase):
    def setUp(self):
        self._tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self._tmp.cleanup)
        self.base = Path(self._tmp.name)
        self.main = self.base / "main"
        self.main.mkdir()
        self.wt = self.base / "wt"
        (self.wt / "tmp").mkdir(parents=True)
        self.lines = []
        self.cwd = str(self.base / "elsewhere")

    def go(self, fake, dry=False, **kw):
        ctx = fs.Ctx(run=fake, dry_run=dry, out=self.lines.append, cwd=self.cwd)
        return fs.finish(ctx, 7, kw.pop("head", SHA), **kw)

    def fake(self, **kw):
        return Fake(str(self.main), str(self.wt), **kw)

    def assertFailsClosed(self, fake, **kw):
        with self.assertRaises(fs.Fail):
            self.go(fake, **kw)
        self.assertEqual(fake.ran("gh", "pr", "merge"), [])
        self.assertEqual(fake.ran("git", "worktree", "remove"), [])
        self.assertEqual(fake.ran("git", "branch", "-D"), [])
        self.assertTrue(self.wt.exists())

    # AC1
    def test_base_not_main(self):
        self.assertFailsClosed(self.fake(states=[pr_json(base="codex/x")]))

    def test_stacked_child(self):
        self.assertFailsClosed(self.fake(children=[9]))

    def test_head_sha_mismatch(self):
        self.assertFailsClosed(self.fake(), head="c" * 40)

    def test_short_head_sha_is_not_enough(self):
        self.assertFailsClosed(self.fake(), head="aaa")

    def test_codex_check_fails(self):
        f = self.fake(check_code=1)
        self.assertFailsClosed(f)
        cmd = f.ran("powershell")[0]
        self.assertEqual(cmd[-4:], ["-Mode", "pr", "-PrNumber", "7"])

    def test_dirty_worktree(self):
        self.assertFailsClosed(self.fake(dirty=" M file.kt\n"))

    def test_closed_pr(self):
        self.assertFailsClosed(self.fake(states=[pr_json(state="CLOSED")]))

    # AC2
    def test_merge_command_and_success(self):
        f = self.fake(states=[pr_json(), pr_json(state="MERGED", merge=MERGE)])
        line = self.go(f)
        merge = f.ran("gh", "pr", "merge")[0]
        self.assertEqual(merge, ["gh", "pr", "merge", "7", "--merge", "--match-head-commit", SHA])
        for bad in ("--delete-branch", "--auto", "--admin"):
            self.assertNotIn(bad, merge)
        self.assertEqual(line, f"merged #7 merge={MERGE[:8]} head={SHA[:8]} cleanup=ok")

    def test_skip_ci_subject(self):
        f = self.fake(states=[pr_json(), pr_json(state="MERGED", merge=MERGE)])
        self.go(f, skip_ci=True)
        merge = f.ran("gh", "pr", "merge")[0]
        i = merge.index("--subject")
        self.assertEqual(merge[i + 1], "Merge pull request #7 from owner/codex/topic [skip ci]")

    def test_nonzero_merge_exit_but_merged_is_success(self):
        f = self.fake(merge_code=1, states=[pr_json(), pr_json(state="MERGED", merge=MERGE)])
        line = self.go(f)
        self.assertTrue(line.endswith("cleanup=ok"))
        self.assertTrue(f.ran("git", "branch", "-D"))

    def test_zero_merge_exit_but_not_merged_fails(self):
        f = self.fake(states=[pr_json(), pr_json()])
        with self.assertRaises(fs.Fail):
            self.go(f)
        self.assertEqual(f.ran("git", "worktree", "remove"), [])
        self.assertEqual(f.ran("git", "branch", "-D"), [])
        self.assertTrue(self.wt.exists())

    # AC3
    def test_already_merged_skips_preflight_but_checks_head(self):
        f = self.fake(states=[pr_json(state="MERGED", base="other", merge=MERGE)], children=[9],
                      check_code=1)
        line = self.go(f)
        self.assertEqual(f.ran("gh", "pr", "merge"), [])
        self.assertEqual(f.ran("powershell"), [])
        self.assertTrue(line.endswith("cleanup=ok"))

    def test_already_merged_head_mismatch(self):
        self.assertFailsClosed(self.fake(states=[pr_json(state="MERGED", merge=MERGE)]), head="d" * 40)

    def test_everything_absent_is_not_an_error(self):
        f = Fake(str(self.main), None, states=[pr_json(state="MERGED", merge=MERGE)],
                 local_branch=False, remote_branch=False)
        line = self.go(f)
        self.assertTrue(line.endswith("cleanup=ok"))
        self.assertIn("worktree: already absent", self.lines)
        self.assertIn("local branch: already absent", self.lines)
        self.assertIn("remote branch: already absent", self.lines)
        self.assertEqual(f.ran("git", "branch", "-D"), [])
        self.assertEqual(f.ran("git", "push"), [])

    # AC4
    def merged(self, **kw):
        return self.fake(states=[pr_json(state="MERGED", merge=MERGE)], **kw)

    def test_cleanup_order(self):
        f = self.merged()
        self.go(f)
        order = [tuple(c[:3]) for c in f.mutating()]
        self.assertEqual(order, [("git", "worktree", "remove"), ("git", "branch", "-D"),
                                 ("git", "push", "origin"), ("git", "fetch", "origin")])
        self.assertEqual(f.ran("git", "push")[0], ["git", "push", "origin", "--delete", BRANCH])
        self.assertEqual(f.ran("git", "fetch")[0], ["git", "fetch", "origin", "--prune"])
        self.assertEqual(f.ran("git", "worktree", "remove")[0][:3], ["git", "worktree", "remove"])
        self.assertIn("--force", f.ran("git", "worktree", "remove")[0])

    def test_never_switches_main_checkout(self):
        f = self.merged()
        self.go(f)
        for c in f.calls:
            self.assertNotIn(c[:2], (["git", "checkout"], ["git", "switch"]))

    def test_keep_remote(self):
        f = self.merged()
        self.go(f, keep_remote=True)
        self.assertEqual(f.ran("git", "push"), [])

    def test_refuses_main_worktree(self):
        f = Fake(str(self.main), str(self.main), states=[pr_json(state="MERGED", merge=MERGE)])
        f.wt_path = str(self.main)
        # the branch is checked out in the first (main) worktree entry
        orig = f.__call__

        def run(argv, cwd=None):
            if argv[:3] == ["git", "worktree", "list"]:
                f.calls.append(list(argv))
                return 0, f"worktree {self.main}\nHEAD x\nbranch refs/heads/{BRANCH}\n\n", ""
            return orig(argv, cwd)
        ctx = fs.Ctx(run=run, out=self.lines.append, cwd=self.cwd)
        with self.assertRaises(fs.Fail):
            fs.finish(ctx, 7, SHA)
        self.assertEqual(f.ran("git", "worktree", "remove"), [])
        self.assertEqual(f.ran("git", "branch", "-D"), [])

    def test_refuses_when_cwd_inside_worktree_before_merge(self):
        self.cwd = str(self.wt / "sub")
        f = self.fake()
        self.assertFailsClosed(f)

    def test_commands_run_in_repo_dir_and_force_twice(self):
        cwds = []
        f = self.merged()
        ctx = fs.Ctx(run=lambda a, c=None: (cwds.append(c), f(a, c))[1], out=self.lines.append,
                     cwd=self.cwd)
        fs.finish(ctx, 7, SHA)
        self.assertTrue(all(c == str(fs.ROOT) for c in cwds))
        self.assertEqual(f.ran("git", "worktree", "remove")[0].count("--force"), 2)

    def test_registered_but_missing_worktree_dir_is_cleaned(self):
        import shutil
        shutil.rmtree(self.wt)
        line = self.go(self.merged())
        self.assertTrue(line.endswith("cleanup=ok"))

    def test_refuses_when_cwd_inside_worktree(self):
        self.cwd = str(self.wt / "sub")
        self.assertFailsClosed(self.merged())

    def test_tmp_files_copied_and_verified(self):
        (self.wt / "tmp" / "nested").mkdir()
        (self.wt / "tmp" / "report.txt").write_text("hello")
        (self.wt / "tmp" / "nested" / "log.txt").write_text("world")
        self.go(self.merged())
        dest = self.main / "tmp" / "codex-topic"
        self.assertEqual((dest / "report.txt").read_text(), "hello")
        self.assertEqual((dest / "nested" / "log.txt").read_text(), "world")
        self.assertFalse(self.wt.exists())

    def test_empty_tmp_creates_no_copy(self):
        self.go(self.merged())
        self.assertFalse((self.main / "tmp").exists())

    def test_copy_mismatch_keeps_worktree(self):
        (self.wt / "tmp" / "a.txt").write_text("x")
        orig = fs.sha256
        calls = []

        def bad(path):
            calls.append(path)
            return str(len(calls))
        fs.sha256 = bad
        self.addCleanup(setattr, fs, "sha256", orig)
        self.assertFailsClosed(self.merged())

    @unittest.skipUnless(os.name == "nt", "rd fallback is Windows only")
    def test_remove_failure_falls_back_to_rd(self):
        f = self.merged(remove_code=1)
        line = self.go(f)
        rd = f.ran("cmd", "/c", "rd")
        self.assertEqual(len(rd), 1)
        self.assertEqual(rd[0][-1], "\\\\?\\" + os.path.abspath(str(self.wt)))
        self.assertTrue(f.ran("git", "worktree", "prune"))
        self.assertTrue(line.endswith("cleanup=ok"))

    def test_leftover_reported_not_failed(self):
        f = self.merged(remove_code=1)
        ctx = fs.Ctx(run=f, out=self.lines.append, cwd=self.cwd, exists=lambda p: True)
        line = fs.finish(ctx, 7, SHA)
        self.assertEqual(line, f"merged #7 merge={MERGE[:8]} head={SHA[:8]} cleanup=leftover:{self.wt}")

    # agent worktree branch
    def agent_fake(self, **kw):
        self.wt = self.base / "agent-abc123"
        (self.wt / "tmp").mkdir(parents=True)
        return Fake(str(self.main), str(self.wt), states=[pr_json(state="MERGED", merge=MERGE)], **kw)

    def test_agent_branch_deleted(self):
        f = self.agent_fake()
        self.go(f)
        self.assertIn(["git", "branch", "-D", "worktree-agent-abc123"], f.calls)
        self.assertIn("agent branch: deleted", self.lines)
        self.assertEqual(f.ran("git", "merge-base")[0][-2:], ["worktree-agent-abc123", "origin/main"])

    def test_agent_branch_not_ancestor_kept(self):
        f = self.agent_fake(agent_ancestor=False)
        self.go(f)
        self.assertNotIn(["git", "branch", "-D", "worktree-agent-abc123"], f.calls)
        self.assertIn("agent branch: kept worktree-agent-abc123 (not in origin/main)", self.lines)

    def test_agent_branch_absent(self):
        f = self.agent_fake(agent_branch=False)
        self.go(f)
        self.assertIn("agent branch: already absent", self.lines)
        self.assertNotIn(["git", "branch", "-D", "worktree-agent-abc123"], f.calls)

    def test_non_agent_worktree_has_no_agent_step(self):
        f = self.merged()
        self.go(f)
        self.assertEqual(f.ran("git", "merge-base"), [])

    def test_agent_branch_dry_run_would_run(self):
        f = self.agent_fake()
        self.go(f, dry=True)
        self.assertTrue(any("branch -D worktree-agent-abc123" in l for l in self.lines))
        self.assertEqual(f.mutating(), [])

    def test_codex_check_prnumber_hint(self):
        f = self.fake()
        orig = f.__call__

        def run(argv, cwd=None):
            if argv[0] == "powershell":
                f.calls.append(list(argv))
                return 1, "A parameter cannot be found that matches parameter name 'PrNumber'.", ""
            return orig(argv, cwd)
        ctx = fs.Ctx(run=run, out=self.lines.append, cwd=self.cwd)
        with self.assertRaises(fs.Fail) as cm:
            fs.finish(ctx, 7, SHA)
        self.assertIn("current origin/main", str(cm.exception))

    # AC5
    def test_dry_run_issues_no_mutating_command(self):
        (self.wt / "tmp" / "a.txt").write_text("x")
        f = self.fake()
        line = self.go(f, dry=True)
        self.assertEqual(f.mutating(), [])
        self.assertEqual(f.ran("git", "-C")[0][-2:], ["status", "--porcelain"])
        self.assertTrue(self.wt.exists())
        self.assertFalse((self.main / "tmp").exists())
        printed = "\n".join(self.lines)
        for word in ("gh pr merge", "git worktree remove", "git branch -D", "git push origin --delete",
                     "git fetch origin --prune", "codex_check"):
            self.assertIn(word, printed)
        self.assertTrue(line.startswith("dry-run: would finish #7 "))

    def test_dry_run_merged_pr(self):
        f = self.merged()
        self.go(f, dry=True)
        self.assertEqual(f.mutating(), [])
        self.assertTrue(self.wt.exists())

    # AC6
    def test_final_line_format(self):
        line = self.go(self.merged())
        self.assertRegex(line, r"^merged #7 merge=[0-9a-f]{8} head=[0-9a-f]{8} cleanup=ok$")


class MainTest(unittest.TestCase):
    def test_exit_code_one_on_failure(self):
        orig = fs.real_run
        fs.real_run = None
        try:
            import io
            import contextlib
            err = io.StringIO()
            fake = Fake("/m", None, states=[pr_json(state="CLOSED")])
            orig_ctx = fs.Ctx

            class C(orig_ctx):
                def __init__(self, **kw):
                    super().__init__(run=fake, **kw)
            fs.Ctx = C
            try:
                with contextlib.redirect_stderr(err):
                    code = fs.main(["--pr", "7", "--head-sha", SHA])
            finally:
                fs.Ctx = orig_ctx
            self.assertEqual(code, 1)
            self.assertIn("FAILED", err.getvalue())
        finally:
            fs.real_run = orig


class ParseTest(unittest.TestCase):
    def test_parse_worktrees(self):
        text = "worktree C:/a\nHEAD 1\nbranch refs/heads/main\n\nworktree C:/b\nHEAD 2\ndetached\n"
        self.assertEqual(fs.parse_worktrees(text), [{"path": "C:/a", "branch": "main"},
                                                    {"path": "C:/b", "branch": None}])


if __name__ == "__main__":
    unittest.main()
