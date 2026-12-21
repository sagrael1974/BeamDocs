"""Tests for scripts/finish_slice.py with a fake command runner (no gh, no git, no network).

Run: python -I scripts/test_finish_slice.py
"""
import json
import os
import shutil
import stat
import sys
import tempfile
import time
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
        rest = {"locked": None, "prunable": False}
        self.assertEqual(fs.parse_worktrees(text), [{"path": "C:/a", "branch": "main", "head": "1", **rest},
                                                    {"path": "C:/b", "branch": None, "head": "2", **rest}])

    def test_parse_locked_and_prunable(self):
        text = ("worktree C:/a\nHEAD 1\nbranch refs/heads/main\n\n"
                "worktree C:/b\nHEAD 2\nbranch refs/heads/worktree-agent-b\nlocked claude agent b (pid 1)\n\n"
                "worktree C:/c\nHEAD 3\ndetached\nlocked\n\n"
                "worktree C:/d\nHEAD 4\ndetached\nprunable gitdir file points to non-existent location\n")
        got = fs.parse_worktrees(text)
        self.assertEqual([e["locked"] for e in got], [None, "claude agent b (pid 1)", "", None])
        self.assertEqual([e["prunable"] for e in got], [False, False, False, True])


OLD = "c" * 40   # a commit in origin/main that is not one of the merged PR's
PRC = "d" * 40   # the merged PR's head commit
OUT = "e" * 40   # a commit that is not in origin/main
AHEAD = 30 * fs.DAY  # the fake clock runs this far ahead, so whatever a test just created is old


class SweepFake:
    """git and gh as the cleanup pass sees them. Worktree folders are real, in a temp directory."""

    def __init__(self, main_path):
        self.calls = []
        self.main_path = main_path
        self.wts = {}  # path -> head, branch, locked, dirty, remove ("ok", "refuse", "partial"), prunable
        self.in_main = {OLD, PRC}
        self.branches = set()
        self.lists_before_failure = None
        self.fetch_code = 0
        self.state = "MERGED"
        self.lists = 0
        self.after_list = {}  # number of the list call -> what happens right after it

    def __call__(self, argv, cwd=None):
        self.calls.append(list(argv))
        a = argv
        if a[:3] == ["gh", "pr", "view"]:
            return 0, json.dumps({"headRefName": BRANCH, "headRepositoryOwner": {"login": "owner"},
                                  "baseRefName": "main", "headRefOid": PRC, "state": self.state,
                                  "mergeCommit": {"oid": MERGE}, "commits": [{"oid": PRC}]}), ""
        if a[:3] == ["gh", "pr", "list"]:
            return 0, "[]", ""
        if a[:3] == ["git", "worktree", "list"]:
            if self.lists_before_failure is not None:
                if self.lists_before_failure == 0:
                    return 1, "", "boom"
                self.lists_before_failure -= 1
            self.lists += 1
            out = f"worktree {self.main_path}\nHEAD {OLD}\nbranch refs/heads/main\n\n"
            for path, w in self.wts.items():
                out += f"worktree {path}\nHEAD {w['head']}\n"
                out += f"branch refs/heads/{w['branch']}\n" if w["branch"] else "detached\n"
                if w["locked"] is not None:
                    out += ("locked " + w["locked"]).rstrip() + "\n"
                if w["prunable"]:
                    out += "prunable gitdir file points to non-existent location\n"
                out += "\n"
            self.after_list.pop(self.lists, lambda: None)()
            return 0, out, ""
        if a[:2] == ["git", "-C"]:
            return 0, self.wts[a[2]]["dirty"], ""
        if a[:3] == ["git", "merge-base", "--is-ancestor"]:
            return (0 if a[3] in self.in_main else 1), "", ""
        if a[:3] == ["git", "show-ref", "--verify"]:
            return (0 if a[-1][len("refs/heads/"):] in self.branches else 1), "", ""
        if a[:3] == ["git", "worktree", "remove"]:
            path = a[-1]
            w = self.wts[path]
            if w["remove"] == "refuse":
                return 128, "", "fatal: contains modified or untracked files"
            if w["remove"] in ("partial", "partial-listed"):  # git failed halfway and left files behind
                os.remove(os.path.join(path, ".git"))
                if w["remove"] == "partial":
                    del self.wts[path]      # the registration is gone
                else:
                    w["prunable"] = True    # the registration is left, but git cannot find the worktree
                return 255, "", "error: failed to delete: Filename too long"
            del self.wts[path]
            shutil.rmtree(path)
            return 0, "", ""
        if a[:3] == ["git", "branch", "-D"]:
            self.branches.discard(a[3])
            return 0, "", ""
        if a[:3] == ["git", "fetch", "origin"]:
            return self.fetch_code, "", "offline" if self.fetch_code else ""
        return 0, "", ""

    def ran(self, *prefix):
        return [c for c in self.calls if c[:len(prefix)] == list(prefix)]


class SweepCase(unittest.TestCase):
    def setUp(self):
        self._tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self._tmp.cleanup)
        self.base = Path(self._tmp.name)
        self.main = self.base / "main"
        self.root = self.main / ".claude" / "worktrees"
        self.root.mkdir(parents=True)
        self.tmp = self.main / "tmp"
        self.tmp.mkdir()
        self.fake = SweepFake(str(self.main))
        self.lines = []
        self.clock = time.time() + AHEAD

    def ctx(self, **kw):
        kw.setdefault("cwd", str(self.base / "elsewhere"))
        kw.setdefault("repo", str(self.base / "tools"))
        kw.setdefault("disk_free", lambda path: 100 * fs.GIB)
        return fs.Ctx(run=self.fake, out=self.lines.append, now=lambda: self.clock, **kw)

    def finish(self, **kw):
        return fs.finish(self.ctx(**kw), 7, PRC)

    def prune(self, **kw):
        return fs.prune_only(self.ctx(**kw))

    def wt(self, name, head=OLD, branch=None, locked=None, dirty="", remove="ok", registered=True,
           git=True, prunable=False):
        path = self.root / name
        (path / "src").mkdir(parents=True)
        (path / "src" / "a.kt").write_text("x")
        if git:
            (path / ".git").write_text("gitdir: elsewhere")
        if registered:
            self.fake.wts[str(path)] = {"head": head, "branch": branch, "locked": locked, "dirty": dirty,
                                        "remove": remove, "prunable": prunable}
        return path

    def log_dir(self, name, *files):
        path = self.tmp / name
        for rel in files or ("run.log",):
            (path / rel).parent.mkdir(parents=True, exist_ok=True)
            (path / rel).write_text("log")
        return path

    def young(self, path):
        """One file in the folder changed an hour ago on the fake clock."""
        target = next(p for p in sorted(path.rglob("*")) if p.is_file() and p.name != ".git")
        os.utime(target, (self.clock - 3600, self.clock - 3600))

    def said(self, text):
        return any(text in line for line in self.lines)

    def assertKept(self, path, reason):
        self.assertTrue(path.exists(), f"{path.name} was deleted")
        self.assertTrue(any(path.name in line and reason in line and "kept" in line for line in self.lines),
                        f"no 'kept ... {reason}' line for {path.name} in {self.lines}")
        self.assertEqual(self.fake.ran("git", "worktree", "remove"), [])


class SweepWorktreesTest(SweepCase):
    # removed
    def test_worktree_at_a_pr_commit_is_removed_even_when_young(self):
        path = self.wt("agent-a1", head=PRC)
        self.young(path)
        line = self.finish()
        self.assertFalse(path.exists())
        self.assertEqual(self.fake.ran("git", "worktree", "remove"), [["git", "worktree", "remove", str(path)]])
        self.assertTrue(self.said(f"worktree: removed {path} (clean, HEAD is a commit of the merged PR)"))
        self.assertEqual(line, f"merged #7 merge={MERGE[:8]} head={PRC[:8]} cleanup=ok")

    def test_old_detached_worktree_in_main_is_removed(self):
        path = self.wt("agent-a2", head=OLD)
        self.finish()
        self.assertFalse(path.exists())
        self.assertTrue(self.said("older than 24 hours"))

    def test_own_throwaway_branch_goes_with_its_worktree(self):
        path = self.wt("agent-a3", head=PRC, branch="worktree-agent-a3")
        self.fake.branches.add("worktree-agent-a3")
        self.fake.in_main.add("worktree-agent-a3")
        self.finish()
        self.assertFalse(path.exists())
        self.assertIn(["git", "branch", "-D", "worktree-agent-a3"], self.fake.calls)

    def test_status_is_read_without_taking_the_index_lock(self):
        path = self.wt("agent-a4", head=PRC)
        self.finish()
        self.assertEqual(self.fake.ran("git", "-C")[0],
                         ["git", "-C", str(path), "--no-optional-locks", "status", "--porcelain"])

    # kept
    def test_dirty_worktree_stays(self):
        path = self.wt("agent-b1", head=PRC, dirty=" M src/a.kt\n")
        line = self.finish()
        self.assertKept(path, "uncommitted changes")
        self.assertTrue(line.endswith("cleanup=ok"))

    def test_worktree_whose_head_is_not_in_main_stays(self):
        path = self.wt("agent-b2", head=OUT)
        self.finish()
        self.assertKept(path, f"HEAD {OUT[:8]} is not in origin/main")

    def test_pr_commit_that_did_not_reach_main_stays(self):
        self.fake.in_main.discard(PRC)  # the fetch did not bring the merge
        path = self.wt("agent-b2b", head=PRC)
        self.finish()
        self.assertKept(path, f"HEAD {PRC[:8]} is not in origin/main")

    def test_worktree_on_a_named_branch_stays(self):
        for name, branch in (("agent-b3", "probe/s3b2-all"), ("agent-b4", "codex/topic-two")):
            path = self.wt(name, head=PRC, branch=branch)
            self.fake.in_main.add(branch)
            self.finish()
            self.assertKept(path, f"on branch {branch}")

    def test_worktree_on_another_agents_throwaway_branch_stays(self):
        path = self.wt("agent-b5", head=PRC, branch="worktree-agent-zz")
        self.finish()
        self.assertKept(path, "on branch worktree-agent-zz")

    def test_locked_worktree_stays(self):
        path = self.wt("agent-b6", head=PRC, locked="claude agent agent-b6 (pid 17316)")
        bare = self.wt("agent-b7", head=PRC, locked="")
        self.finish()
        self.assertKept(path, "locked: claude agent agent-b6 (pid 17316)")
        self.assertKept(bare, "locked")
        self.assertEqual(self.fake.ran("git", "-C"), [])  # a live worker's worktree is not even read

    def test_young_foreign_worktree_at_main_stays(self):
        path = self.wt("agent-b8", head=OLD)
        self.young(path)
        self.finish()
        self.assertKept(path, "younger than 24 hours and not at a commit of the merged PR")

    def test_worktree_holding_the_current_directory_stays(self):
        path = self.wt("agent-b9", head=PRC)
        self.finish(cwd=str(path / "src"))
        self.assertKept(path, "holds the current directory")
        self.assertFalse(self.said("refused"), "the worktree got as far as the delete guard")

    def test_worktree_holding_the_running_script_is_refused_before_git_removes_it(self):
        path = self.wt("agent-b9b", head=PRC)
        self.finish(repo=str(path))
        self.assertKept(path, "refused: holds the running script")

    def test_worktree_that_changed_while_it_was_judged_stays(self):
        for name, change in (("agent-b9c", {"branch": "codex/live"}), ("agent-b9d", {"head": OUT}),
                             ("agent-b9e", {"locked": "claude agent"})):
            with self.subTest(change=change):
                path = self.wt(name, head=PRC)
                # list 1 is finish(), list 2 the judging pass; the worker moves right after it
                self.fake.lists, self.fake.after_list = 0, {2: lambda: self.fake.wts[str(path)].update(change)}
                self.finish()
                self.assertKept(path, "refused: changed while it was judged")

    def test_registered_worktree_outside_the_root_is_not_judged(self):
        outside = self.base / "BeamDocs-tools"
        outside.mkdir()
        (outside / ".git").write_text("gitdir: elsewhere")
        self.fake.wts[str(outside)] = {"head": PRC, "branch": None, "locked": None, "dirty": "",
                                       "remove": "ok", "prunable": False}
        self.finish()
        self.assertTrue(outside.exists())
        self.assertEqual(self.fake.ran("git", "-C"), [])
        self.assertEqual(self.fake.ran("git", "worktree", "remove"), [])
        self.assertFalse(self.said("BeamDocs-tools"))

    def test_registered_worktree_without_git_entry_stays(self):
        path = self.wt("agent-b10", head=PRC, git=False)
        self.finish()
        self.assertKept(path, "no .git entry")

    def test_pr_worktree_is_left_to_the_existing_cleanup(self):
        path = self.wt("agent-pr", head=PRC, branch=BRANCH)
        self.finish(dry_run=True)
        self.assertTrue(path.exists())
        self.assertFalse(self.said(f"on branch {BRANCH}"))

    # removal problems
    def test_git_refusal_keeps_the_folder_and_reports_partial(self):
        path = self.wt("agent-c1", head=PRC, remove="refuse")
        line = self.finish()
        self.assertTrue((path / "src" / "a.kt").exists())
        self.assertTrue(self.said(f"worktree: leftover {path} (git worktree remove refused"))
        self.assertEqual(line, f"merged #7 merge={MERGE[:8]} head={PRC[:8]} cleanup=partial")

    def test_half_removed_worktree_is_finished(self):
        for name, mode in (("agent-c2", "partial"), ("agent-c2b", "partial-listed")):
            with self.subTest(mode=mode):
                path = self.wt(name, head=PRC, remove=mode)
                line = self.finish()
                self.assertFalse(path.exists())
                self.assertTrue(line.endswith("cleanup=ok"))
        self.assertEqual(self.fake.ran("git", "worktree", "prune"), [])  # it would act on the whole repository

    def test_folder_of_a_prunable_entry_is_judged_as_a_leftover(self):
        path = self.wt("agent-c3", head=PRC, git=False, prunable=True)
        self.finish()
        self.assertFalse(path.exists())
        self.assertTrue(self.said(f"folder: removed {path} ("))
        self.assertEqual(self.fake.ran("git", "worktree", "remove"), [])
        self.assertEqual(self.fake.ran("git", "worktree", "prune"), [])

    def test_unreadable_list_after_a_failed_remove_deletes_nothing(self):
        path = self.wt("agent-c4", head=PRC, remove="refuse")
        self.fake.lists_before_failure = 3  # finish(), the judging pass, the re-read before the remove
        line = self.finish()
        self.assertTrue((path / "src" / "a.kt").exists())
        self.assertTrue(self.said(f"worktree: leftover {path} (git worktree list failed"))
        self.assertTrue(line.endswith("cleanup=partial"))

    def test_left_over_pr_worktree_is_not_swept_as_a_folder(self):
        path = self.wt("agent-pr", head=PRC, branch=BRANCH, remove="partial")
        line = self.finish()  # git fails halfway, the rd fallback (a no-op in the fake) leaves the folder
        self.assertTrue((path / "src" / "a.kt").exists())
        self.assertEqual(line, f"merged #7 merge={MERGE[:8]} head={PRC[:8]} cleanup=leftover:{path}")


class SweepFoldersTest(SweepCase):
    def test_old_unregistered_folder_without_git_entry_is_removed(self):
        path = self.wt("agent-d1", registered=False, git=False)
        line = self.prune()
        self.assertFalse(path.exists())
        self.assertEqual(line, "pruned worktrees=0 folders=1 tmp=0 cleanup=ok")

    def test_young_unregistered_folder_stays(self):
        path = self.wt("agent-d2", registered=False, git=False)
        self.young(path)
        self.prune()
        self.assertKept(path, "not a registered worktree, younger than 24 hours")

    def test_unregistered_folder_with_git_entry_stays(self):
        path = self.wt("agent-d3", registered=False, git=True)
        self.prune()
        self.assertKept(path, "not a registered worktree, but holds a .git entry")

    def test_folder_holding_a_clone_at_any_depth_stays(self):
        path = self.root / "group"
        (path / "deep" / "clone" / ".git").mkdir(parents=True)
        (path / "deep" / "clone" / ".git" / "HEAD").write_text("ref: refs/heads/main")
        self.prune()
        self.assertKept(path, "not a registered worktree, but holds a .git entry")

    def test_folder_holding_a_registered_worktree_stays(self):
        path = self.root / "group"
        nested = path / "agent-n"
        (nested / "src").mkdir(parents=True)
        self.fake.wts[str(nested)] = {"head": OUT, "branch": "codex/live", "locked": "live", "dirty": " M a\n",
                                      "remove": "ok", "prunable": False}
        self.prune()
        self.assertKept(path, "holds a registered worktree")
        self.assertEqual(self.fake.ran("git", "-C"), [])  # only direct children of the root are judged

    def test_file_in_the_worktrees_root_stays(self):
        note = self.root / "agent-d4"
        note.write_text("not a folder")
        self.prune()
        self.assertTrue(note.exists())
        self.assertFalse(self.said("agent-d4"), "a file was judged")


class DeleteGuardTest(SweepCase):
    def refused(self, path, **kw):
        with self.assertRaises(fs.Refused) as cm:
            fs.safe_delete(self.ctx(**kw), str(path), str(self.main))
        self.assertTrue(Path(path).exists(), f"{path} was deleted")
        return str(cm.exception)

    def test_direct_child_of_a_root_is_deleted(self):
        for path in (self.wt("agent-e1", registered=False), self.log_dir("s1-qa")):
            self.assertIsNone(fs.safe_delete(self.ctx(), str(path), str(self.main)))
            self.assertFalse(path.exists())

    def test_path_outside_the_two_roots_is_refused(self):
        outside = self.base / "outside"
        (self.main / "app" / "src").mkdir(parents=True)
        nested = self.log_dir("s1-qa", "inner/run.log") / "inner"
        outside.mkdir()
        for path in (outside, self.main / "app", self.main / ".claude", self.root, self.tmp, nested,
                     self.tmp / ".." / "app"):
            with self.subTest(path=str(path)):
                self.assertIn("not a direct child", self.refused(path))

    def test_main_worktree_and_its_parents_are_refused(self):
        for path in (self.main, self.base):
            with self.subTest(path=str(path)):
                self.assertEqual(self.refused(path), "holds the main worktree")

    def test_folder_holding_the_current_directory_is_refused(self):
        path = self.wt("agent-e2", registered=False)
        self.assertEqual(self.refused(path, cwd=str(path / "src")), "holds the current directory")

    def test_folder_holding_the_running_script_is_refused(self):
        path = self.wt("agent-e3", registered=False)
        self.assertEqual(self.refused(path, repo=str(path)), "holds the running script")

    @unittest.skipUnless(os.name == "nt", "junctions are Windows only")
    def test_junction_is_refused_and_its_target_survives(self):
        import _winapi
        target = self.base / "outside"
        target.mkdir()
        (target / "keep.txt").write_text("x")
        link = self.tmp / "s2-qa"
        _winapi.CreateJunction(str(target), str(link))
        self.addCleanup(os.rmdir, str(link))
        self.assertEqual(self.refused(link), "is a link")
        inside = self.log_dir("material")  # a link to a folder that is itself a direct child of the root
        twin = self.tmp / "s3-qa"
        _winapi.CreateJunction(str(inside), str(twin))
        self.addCleanup(os.rmdir, str(twin))
        self.assertEqual(self.refused(twin), "is a link")
        self.prune()
        self.assertTrue((target / "keep.txt").exists())
        self.assertTrue((inside / "run.log").exists())

    @unittest.skipUnless(os.name == "nt", "junctions are Windows only")
    def test_root_that_is_a_junction_to_elsewhere_is_left_alone(self):
        import _winapi
        target = self.base / "other-drive"
        (target / "s1-qa").mkdir(parents=True)
        (target / "s1-qa" / "run.log").write_text("x")
        self.tmp.rmdir()
        _winapi.CreateJunction(str(target), str(self.tmp))
        self.addCleanup(os.rmdir, str(self.tmp))
        self.prune()
        self.assertTrue((target / "s1-qa" / "run.log").exists())
        self.assertTrue(self.said("refused: not a direct child"))

    @unittest.skipUnless(os.name == "nt", "junctions are Windows only")
    def test_junction_inside_a_folder_is_not_followed(self):
        import _winapi
        target = self.base / "outside"
        target.mkdir()
        (target / "fresh.txt").write_text("x")
        os.utime(target / "fresh.txt", (self.clock - 3600, self.clock - 3600))
        path = self.log_dir("s8-qa")
        _winapi.CreateJunction(str(target), str(path / "link"))
        self.prune()
        self.assertFalse(path.exists())  # the fresh file behind the junction is not this folder's
        self.assertTrue((target / "fresh.txt").exists())

    def test_dry_run_deletes_nothing(self):
        path = self.log_dir("s3-qa")
        self.assertIsNone(fs.safe_delete(self.ctx(dry_run=True), str(path), str(self.main)))
        self.assertTrue(path.exists())

    def test_read_only_file_is_deleted(self):
        path = self.log_dir("s4-qa")
        os.chmod(path / "run.log", stat.S_IREAD)
        self.prune()
        self.assertFalse(path.exists())

    @unittest.skipUnless(os.name == "nt", "the 260 character limit is Windows only")
    def test_delete_uses_the_long_path_prefix(self):
        # test_long_path_is_deleted cannot prove the prefix on a machine with LongPathsEnabled set
        seen = []
        self.addCleanup(setattr, fs.shutil, "rmtree", fs.shutil.rmtree)
        fs.shutil.rmtree = lambda path, **kw: seen.append(path)
        fs.force_rmtree(str(self.tmp / "s5-qa"))
        self.assertEqual(seen, ["\\\\?\\" + os.path.abspath(str(self.tmp / "s5-qa"))])

    @unittest.skipUnless(os.name == "nt", "the 260 character limit is Windows only")
    def test_long_path_is_deleted(self):
        path = self.log_dir("s5-qa")
        deep = "\\\\?\\" + str(path.resolve())
        while len(deep) < 320:
            deep = os.path.join(deep, "d" * 40)
        os.makedirs(deep)
        with open(os.path.join(deep, "deep.log"), "w") as f:
            f.write("x")
        self.prune()
        self.assertFalse(path.exists())

    def test_failed_delete_is_a_leftover_not_a_failure(self):
        path = self.log_dir("s6-qa")
        gone = self.log_dir("s7-qa")

        def rmtree(target):
            if Path(target).name == "s6-qa":
                raise PermissionError("in use")
            fs.force_rmtree(target)
        line = self.finish(rmtree=rmtree)
        self.assertTrue(path.exists())
        self.assertFalse(gone.exists())
        self.assertTrue(self.said(f"tmp: leftover {path} (delete failed"))
        self.assertEqual(line, f"merged #7 merge={MERGE[:8]} head={PRC[:8]} cleanup=partial")


class PruneTmpTest(SweepCase):
    LOG_NAMES = ("codex-topic", "s1-qa", "s1-qa-check", "s1-worker", "s1-worker2", "s1-mutations",
                 "s1-mutations-run2", "s1-red", "s1-green", "s1-trace", "s1-timing", "s1-timing-cold", "S1-QA2-Worker")

    def test_old_log_folders_are_removed(self):
        paths = [self.log_dir(name, "run.log", "deep/er/gradle.log") for name in self.LOG_NAMES]
        line = self.prune()
        for path in paths:
            self.assertFalse(path.exists(), path.name)
        self.assertEqual(line, f"pruned worktrees=0 folders=0 tmp={len(paths)} cleanup=ok")

    def test_folder_whose_name_is_not_a_log_pattern_stays(self):
        names = ("opcje-b", "qa", "codex", "codexlog", "s1-qa-notes", "s1-workers", "s1-worker-notes",
                 "s1-workerx", "red", "s1-greenish", "s1-traces", "boards")
        paths = [self.log_dir(name) for name in names]
        line = self.prune()
        for path in paths:
            self.assertTrue(path.exists(), path.name)
        self.assertTrue(self.said(f"tmp: {len(names)} folder(s) left alone"))
        self.assertTrue(line.endswith("tmp=0 cleanup=ok"))

    def test_folder_with_a_brief_or_scope_file_stays(self):
        for name, rel in (("s1-qa", "worker-brief.md"), ("s2-qa", "deep/er/QA-BRIEF-2.MD"),
                          ("codex-s3", "scope.md"), ("s4-worker", "a/b/c/scope-reply.md")):
            path = self.log_dir(name, "run.log", rel)
            self.prune()
            self.assertKept(path, f"holds {Path(rel).name}")

    def test_folder_with_a_boards_folder_stays(self):
        for name, rel in (("s1-qa", "boards/one.html"), ("s2-worker", "deep/Boards/two.html")):
            path = self.log_dir(name, "run.log", rel)
            self.prune()
            self.assertKept(path, "holds a boards folder")

    def test_folder_with_a_recent_file_stays(self):
        path = self.log_dir("s1-qa", "run.log", "deep/er/new.log")
        recent = self.clock - 13 * fs.DAY
        os.utime(path / "deep" / "er" / "new.log", (recent, recent))
        self.prune()
        self.assertKept(path, "changed too recently")

    def test_fresh_copy_with_old_modification_times_stays(self):
        self.clock = time.time()  # real time: the folder was created just now
        path = self.log_dir("codex-topic", "run.log")
        old = self.clock - 60 * fs.DAY
        for target in (path / "run.log", path):
            os.utime(target, (old, old))  # what shutil.copy2 leaves behind
        self.prune()
        self.assertKept(path, "changed too recently")

    def test_folder_without_files_is_judged_by_its_own_time(self):
        self.clock = time.time()
        path = self.tmp / "s1-qa"
        path.mkdir()
        self.prune()
        self.assertKept(path, "changed too recently")

    def test_top_level_file_stays(self):
        for name in ("codex-topic", "s1-qa", "s1-worker.log"):
            (self.tmp / name).write_text("a file, never a folder to prune")
        self.prune()
        for name in ("codex-topic", "s1-qa", "s1-worker.log"):
            self.assertTrue((self.tmp / name).exists(), name)
            self.assertFalse(self.said(name), f"{name} was judged")


class DiskReportTest(SweepCase):
    def test_sizes_and_free_space_are_printed_without_warning(self):
        (self.tmp / "notes").mkdir()
        (self.tmp / "notes" / "a.txt").write_text("x" * 2048)
        self.prune()
        self.assertIn("disk: .claude/worktrees=0.0 GiB tmp=0.0 GiB free=100.0 GiB", self.lines)
        self.assertFalse(self.said("WARNING"))

    def test_warnings_do_not_change_the_result(self):
        (self.tmp / "notes").mkdir()
        (self.tmp / "notes" / "a.txt").write_text("x" * 2048)
        self.addCleanup(setattr, fs, "SIZE_WARN_BYTES", fs.SIZE_WARN_BYTES)
        fs.SIZE_WARN_BYTES = 2047  # the two folders together hold one byte more
        line = self.finish(disk_free=lambda path: 12 * fs.GIB)
        self.assertTrue(self.said("WARNING: .claude/worktrees and tmp together hold"))
        self.assertTrue(self.said("WARNING: the drive has 12.0 GiB free, under 30.0 GiB"))
        self.assertEqual(line, f"merged #7 merge={MERGE[:8]} head={PRC[:8]} cleanup=ok")

    def test_size_at_the_limit_is_not_a_warning(self):
        (self.tmp / "notes").mkdir()
        (self.tmp / "notes" / "a.txt").write_text("x" * 2048)
        self.addCleanup(setattr, fs, "SIZE_WARN_BYTES", fs.SIZE_WARN_BYTES)
        fs.SIZE_WARN_BYTES = 2048
        self.prune(disk_free=lambda path: 30 * fs.GIB)
        self.assertFalse(self.said("WARNING"))


class SweepModesTest(SweepCase):
    def test_dry_run_prints_every_removal_and_deletes_nothing(self):
        paths = [self.wt("agent-g1", head=PRC), self.wt("agent-g2", registered=False, git=False),
                 self.log_dir("s1-qa")]
        kept = self.wt("agent-g3", head=OUT)
        line = self.finish(dry_run=True)
        for path in paths:
            self.assertTrue(path.exists(), path.name)
            self.assertTrue(self.said(f"dry-run: would remove {path} ("), path.name)
        self.assertTrue(self.said(f"worktree: kept {kept} ("))
        for cmd in (("git", "worktree", "remove"), ("git", "worktree", "prune"), ("git", "branch", "-D"),
                    ("git", "fetch"), ("git", "push")):
            self.assertEqual(self.fake.ran(*cmd), [], cmd)
        self.assertTrue(line.startswith("dry-run: would finish #7 "))

    def test_dry_run_before_the_merge_plans_the_pr_commits(self):
        self.fake.state = "OPEN"
        self.fake.in_main.discard(PRC)
        path = self.wt("agent-g1b", head=PRC)
        self.finish(dry_run=True)
        self.assertTrue(path.exists())
        self.assertTrue(self.said(f"dry-run: would remove {path} (clean, HEAD is a commit of the merged PR)"))

    def test_prune_only_dry_run(self):
        path = self.log_dir("s1-qa")
        line = self.prune(dry_run=True)
        self.assertTrue(path.exists())
        self.assertEqual(self.fake.ran("git", "fetch"), [])
        self.assertEqual(line, "dry-run: would prune worktrees=0 folders=0 tmp=1")

    def test_failing_step_reports_partial_and_the_other_steps_still_run(self):
        self.wt("agent-g4", head=PRC)
        log = self.log_dir("s1-qa")
        self.fake.lists_before_failure = 1  # finish() reads the list once; the cleanup pass fails on it
        line = self.finish()
        self.assertTrue(self.said("cleanup: step 'worktrees' failed: git worktree list failed"))
        self.assertFalse(log.exists())
        self.assertTrue(self.said("disk: "))
        self.assertEqual(line, f"merged #7 merge={MERGE[:8]} head={PRC[:8]} cleanup=partial")

    def test_unexpected_error_in_a_step_is_partial_not_a_crash(self):
        def broken(path):
            raise ValueError("no such drive")
        line = self.finish(disk_free=broken)
        self.assertTrue(self.said("cleanup: step 'disk report' failed: ValueError"))
        self.assertEqual(line, f"merged #7 merge={MERGE[:8]} head={PRC[:8]} cleanup=partial")

    def test_merge_commit_is_not_one_of_the_prs_commits(self):
        view = {"headRefOid": PRC, "commits": [{"oid": OLD}, {"oid": PRC}], "mergeCommit": {"oid": MERGE}}
        self.assertEqual(fs.pr_commits(view), {OLD, PRC})
        view["mergeCommit"] = {"oid": PRC}  # merged by fast-forward: the head is the tip of main
        self.assertEqual(fs.pr_commits(view), {OLD})

    def test_name_outside_the_console_code_page_does_not_fail_the_run(self):
        import contextlib
        import io
        path = self.log_dir("s1\u2192-qa")
        self.young(path)
        fake, orig = self.fake, fs.Ctx

        class C(orig):
            def __init__(self, **kw):
                super().__init__(run=fake, **kw)
        fs.Ctx = C
        self.addCleanup(setattr, fs, "Ctx", orig)
        raw = io.BytesIO()
        out = io.TextIOWrapper(raw, encoding="cp1250")
        with contextlib.redirect_stdout(out), contextlib.redirect_stderr(io.StringIO()):
            code = fs.main(["--prune-only"])
        out.flush()
        self.assertEqual(code, 0)
        self.assertIn(b"tmp: kept s1\\u2192-qa (changed too recently)", raw.getvalue())
        self.assertIn(b"pruned worktrees=0 folders=0 tmp=0 cleanup=ok", raw.getvalue())

    def test_prune_only_has_no_pr_commit_exception(self):
        young = self.wt("agent-g5", head=PRC)
        self.young(young)
        old = self.wt("agent-g6", head=PRC)
        line = self.prune()
        self.assertTrue(young.exists())
        self.assertFalse(old.exists())
        self.assertTrue(self.said("older than 24 hours"))
        self.assertEqual(self.fake.ran("gh"), [])
        self.assertEqual(line, "pruned worktrees=1 folders=0 tmp=0 cleanup=ok")

    def test_prune_only_fetches_before_it_judges(self):
        self.wt("agent-g7", head=OLD)
        self.prune()
        names = [tuple(c[:2]) for c in self.fake.calls]
        self.assertLess(names.index(("git", "fetch")), names.index(("git", "merge-base")))

    def test_prune_only_fails_closed_when_the_fetch_fails(self):
        path = self.wt("agent-g8", head=OLD)
        self.fake.fetch_code = 1
        with self.assertRaises(fs.Fail):
            self.prune()
        self.assertTrue(path.exists())

    def run_main(self, argv):
        import contextlib
        import io
        fake, orig = self.fake, fs.Ctx

        class C(orig):
            def __init__(self, **kw):
                super().__init__(run=fake, **kw)
        fs.Ctx = C
        self.addCleanup(setattr, fs, "Ctx", orig)
        out, err = io.StringIO(), io.StringIO()
        with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
            code = fs.main(argv)
        return code, out.getvalue(), err.getvalue()

    def test_main_prune_only_needs_no_pr(self):
        code, out, _ = self.run_main(["--prune-only", "--dry-run"])
        self.assertEqual(code, 0)
        self.assertEqual(out.splitlines()[-1], "dry-run: would prune worktrees=0 folders=0 tmp=0")
        self.assertEqual(self.fake.ran("gh"), [])

    def test_main_rejects_prune_only_with_merge_arguments_and_no_arguments(self):
        for argv in (["--prune-only", "--pr", "7"], ["--prune-only", "--keep-remote"], [], ["--pr", "7"]):
            with self.subTest(argv=argv):
                with self.assertRaises(SystemExit) as cm:
                    self.run_main(argv)
                self.assertEqual(cm.exception.code, 2)
                self.assertEqual(self.fake.calls, [])


if __name__ == "__main__":
    unittest.main()
