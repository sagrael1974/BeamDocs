"""Finish a slice: merge an approved PR and clean up its worktree and branches.

The coordinator runs this only after Rafael's explicit "scal" for the PR.

    python -I scripts/finish_slice.py --pr <n> --head-sha <sha> [--skip-ci] [--keep-remote] [--dry-run]

Fails closed (exit 1, no merge, no cleanup) when the PR is closed, based on
something other than main, has an open stacked child, has a different head
SHA, fails `codex_check.ps1 -Mode pr`, or its worktree has uncommitted
changes. Idempotent: an already merged PR goes straight to cleanup, and
anything already gone is reported as absent.

The main checkout's HEAD and branch are never touched. Last stdout line:
`merged #<n> merge=<sha8> head=<sha8> cleanup=ok|leftover:<path>`.
"""
import argparse
import hashlib
import json
import os
import re
import shutil
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MAIN = "main"


class Fail(Exception):
    """A fail-closed stop: message goes to stderr, exit code 1."""


def real_run(argv, cwd=None):
    p = subprocess.run(argv, cwd=cwd, capture_output=True, text=True, encoding="utf-8", errors="replace")
    return p.returncode, p.stdout, p.stderr


class Ctx:
    """All side effects. `read` runs read-only commands, `mutate` everything else."""

    def __init__(self, run=real_run, dry_run=False, out=None, exists=os.path.exists, cwd=None, repo=None):
        self.run = run
        self.dry_run = dry_run
        self.out = out if out is not None else print
        self.exists = exists
        self.cwd = cwd or os.getcwd()
        self.repo = repo or str(ROOT)  # commands run here, whatever directory the script started in
        self.merged = False

    def read(self, argv, cwd=None):
        return self.run(argv, cwd or self.repo)

    def mutate(self, argv, cwd=None):
        if self.dry_run:
            self.out("dry-run: would run: " + " ".join(argv))
            return 0, "", ""
        return self.run(argv, cwd or self.repo)


def parse_worktrees(porcelain):
    """Entries of `git worktree list --porcelain` as dicts with path and branch (or None)."""
    entries, cur = [], None
    for line in porcelain.splitlines():
        if line.startswith("worktree "):
            cur = {"path": line[len("worktree "):].strip(), "branch": None}
            entries.append(cur)
        elif line.startswith("branch ") and cur is not None:
            ref = line[len("branch "):].strip()
            cur["branch"] = ref[len("refs/heads/"):] if ref.startswith("refs/heads/") else ref
    return entries


def norm(path):
    return os.path.normcase(os.path.abspath(path))


def contains(parent, child):
    p, c = norm(parent), norm(child)
    return c == p or c.startswith(p.rstrip("\\/") + os.sep)


def head_matches(actual, given):
    given = given.strip().lower()
    return len(given) >= 7 and actual.lower().startswith(given)


def view_pr(ctx, n):
    fields = "headRefName,headRepositoryOwner,baseRefName,headRefOid,state,mergeCommit"
    code, out, err = ctx.read(["gh", "pr", "view", str(n), "--json", fields])
    if code != 0:
        raise Fail(f"gh pr view {n} failed: {err.strip()}")
    try:
        return json.loads(out)
    except ValueError:
        raise Fail("gh pr view returned unreadable JSON")


def merge_oid(view):
    mc = view.get("mergeCommit") or {}
    return mc.get("oid") or ""


def preflight_open(ctx, n, view, worktree):
    """Checks for a PR that is still OPEN. Raises Fail on the first problem."""
    branch = view["headRefName"]
    if view["baseRefName"] != MAIN:
        raise Fail(f"PR #{n} base is {view['baseRefName']}, not {MAIN}")
    code, out, err = ctx.read(["gh", "pr", "list", "--state", "open", "--base", branch,
                               "--json", "number", "--limit", "100"])
    if code != 0:
        raise Fail(f"gh pr list failed: {err.strip()}")
    try:
        children = [str(p["number"]) for p in json.loads(out or "[]")]
    except (ValueError, KeyError, TypeError):
        raise Fail("gh pr list returned unreadable JSON")
    if children:
        raise Fail(f"open PR(s) stacked on {branch}: #" + ", #".join(children))
    check_clean(ctx, worktree)
    argv = ["powershell", "-ExecutionPolicy", "Bypass", "-File", str(ROOT / "scripts" / "codex_check.ps1"),
            "-Mode", "pr", "-PrNumber", str(n)]
    if ctx.dry_run:
        ctx.out("dry-run: would run: " + " ".join(argv))
        return
    code, out, err = ctx.read(argv)
    if code != 0:
        text = (out + err).strip()
        hint = ""
        if "PrNumber" in text and re.search(r"(?i)cannot be found|not found|unknown|positional", text):
            hint = ("\nhint: run finish_slice.py from a checkout at current origin/main "
                    "(COMMANDS.md -> Finish Slice)")
        raise Fail(f"codex_check -Mode pr failed (exit {code}):\n{text[-1500:]}{hint}")


def check_clean(ctx, worktree):
    if worktree is None or not ctx.exists(worktree["path"]):
        return
    code, out, err = ctx.read(["git", "-C", worktree["path"], "status", "--porcelain"])
    if code != 0:
        raise Fail(f"git status failed in the worktree: {err.strip()}")
    if out.strip():
        raise Fail("the PR branch's worktree has uncommitted changes; commit or discard them first")


def do_merge(ctx, n, view, skip_ci):
    branch = view["headRefName"]
    owner = (view.get("headRepositoryOwner") or {}).get("login", "")
    argv = ["gh", "pr", "merge", str(n), "--merge", "--match-head-commit", view["headRefOid"]]
    if skip_ci:
        argv += ["--subject", f"Merge pull request #{n} from {owner}/{branch} [skip ci]"]
    code, out, err = ctx.mutate(argv)
    if ctx.dry_run:
        return view
    # The exit code is not trusted: a Codex worktree holding main fails the call after the merge.
    after = view_pr(ctx, n)
    ctx.merged = after["state"] == "MERGED"
    if after["state"] != "MERGED" or not merge_oid(after):
        raise Fail(f"PR #{n} is not merged (state {after['state']}, gh exit {code}): {err.strip()}")
    return after


def sha256(path):
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def preserve_tmp(ctx, worktree, branch, main_path):
    """Copy the worktree's tmp/ files to <main>/tmp/<branch-with-dashes>/ and verify every hash."""
    src_root = Path(worktree["path"]) / "tmp"
    if not src_root.is_dir():
        return
    files = [p for p in src_root.rglob("*") if p.is_file()]
    if not files:
        return
    dest_root = Path(main_path) / "tmp" / branch.replace("/", "-")
    for f in files:
        dest = dest_root / f.relative_to(src_root)
        if ctx.dry_run:
            ctx.out(f"dry-run: would copy {f.relative_to(src_root)} to {dest_root}")
            continue
        try:
            dest.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(f, dest)
            same = sha256(f) == sha256(dest)
        except OSError as e:
            raise Fail(f"could not copy tmp file {f.relative_to(src_root)}: {e}; worktree kept")
        if not same:
            raise Fail(f"copy verification failed for tmp file {f.relative_to(src_root)}; worktree kept")
    if not ctx.dry_run:
        ctx.out(f"preserved {len(files)} tmp file(s) in {dest_root}")


def remove_worktree(ctx, path):
    """Returns None when removed, else the leftover path."""
    code, _, _ = ctx.mutate(["git", "worktree", "remove", "--force", "--force", path])
    if ctx.dry_run:
        return None
    if code == 0 and not ctx.exists(path):
        return None
    if os.name == "nt":
        ctx.mutate(["cmd", "/c", "rd", "/s", "/q", "\\\\?\\" + os.path.abspath(path)])
    ctx.mutate(["git", "worktree", "prune"])
    return path if ctx.exists(path) else None


def guard_worktree(ctx, worktree, main_path):
    """Refusals that must hold before anything is merged."""
    if worktree is None:
        return
    if norm(worktree["path"]) == norm(main_path):
        raise Fail("the branch is checked out in the main worktree; refusing to remove it")
    if contains(worktree["path"], ctx.cwd):
        raise Fail("the current directory is inside the worktree; run from elsewhere")


def drop_agent_branch(ctx, worktree_path):
    """Delete the throwaway worktree-agent-<id> branch of an isolated agent worktree, if safe."""
    m = re.fullmatch(r"agent-(\w+)", Path(worktree_path).name)
    if not m:
        return
    name = f"worktree-agent-{m.group(1)}"
    code, _, _ = ctx.read(["git", "show-ref", "--verify", "--quiet", f"refs/heads/{name}"])
    if code != 0:
        ctx.out("agent branch: already absent")
        return
    code, _, _ = ctx.read(["git", "merge-base", "--is-ancestor", name, "origin/main"])
    if code != 0:
        ctx.out(f"agent branch: kept {name} (not in origin/main)")
        return
    code, _, err = ctx.mutate(["git", "branch", "-D", name])
    ctx.out("agent branch: deleted" if code == 0 else f"agent branch: kept {name} ({err.strip()})")


def cleanup(ctx, branch, worktree, main_path, keep_remote):
    """Returns the leftover path or None. Raises Fail on a refusal or a failed command."""
    leftover = None
    if worktree is None:
        ctx.out("worktree: already absent")
    else:
        path = worktree["path"]
        preserve_tmp(ctx, worktree, branch, main_path)
        leftover = remove_worktree(ctx, path)
        ctx.out("worktree: removed" if leftover is None else f"worktree: leftover {leftover}")
    code, _, _ = ctx.read(["git", "show-ref", "--verify", "--quiet", f"refs/heads/{branch}"])
    if code != 0:
        ctx.out("local branch: already absent")
    else:
        code, out, err = ctx.mutate(["git", "branch", "-D", branch])
        if code != 0:
            raise Fail(f"git branch -D {branch} failed: {err.strip()}")
        ctx.out("local branch: deleted")
    if worktree is not None:
        drop_agent_branch(ctx, worktree["path"])
    if keep_remote:
        ctx.out("remote branch: kept (--keep-remote)")
    else:
        code, out, err = ctx.read(["git", "ls-remote", "--heads", "origin", branch])
        if code != 0:
            raise Fail(f"git ls-remote failed: {err.strip()}")
        if not out.strip():
            ctx.out("remote branch: already absent")
        else:
            code, out, err = ctx.mutate(["git", "push", "origin", "--delete", branch])
            if code != 0:
                raise Fail(f"git push origin --delete {branch} failed: {err.strip()}")
            ctx.out("remote branch: deleted")
    code, _, err = ctx.mutate(["git", "fetch", "origin", "--prune"])
    if code != 0:
        raise Fail(f"git fetch origin --prune failed: {err.strip()}")
    return leftover


def finish(ctx, n, head_sha, skip_ci=False, keep_remote=False):
    """Runs the whole slice finish. Returns the final report line; raises Fail."""
    view = view_pr(ctx, n)
    if not head_matches(view["headRefOid"], head_sha):
        raise Fail(f"PR #{n} head is {view['headRefOid'][:8]}, expected {head_sha[:8]}")
    state = view["state"]
    if state not in ("OPEN", "MERGED"):
        raise Fail(f"PR #{n} is {state}, not merged; nothing to finish")
    branch = view["headRefName"]
    code, out, err = ctx.read(["git", "worktree", "list", "--porcelain"])
    if code != 0:
        raise Fail(f"git worktree list failed: {err.strip()}")
    entries = parse_worktrees(out)
    if not entries:
        raise Fail("git worktree list returned no worktrees")
    main_path = entries[0]["path"]
    worktree = next((e for e in entries if e["branch"] == branch), None)
    guard_worktree(ctx, worktree, main_path)
    if state == "OPEN":
        preflight_open(ctx, n, view, worktree)
        view = do_merge(ctx, n, view, skip_ci)
    else:
        ctx.out(f"PR #{n} is already merged; cleanup only")
        check_clean(ctx, worktree)
    leftover = cleanup(ctx, branch, worktree, main_path, keep_remote)
    merge = merge_oid(view)[:8] or "unknown"
    if ctx.dry_run:
        return f"dry-run: would finish #{n} merge={merge} head={view['headRefOid'][:8]}"
    status = "ok" if leftover is None else f"leftover:{leftover}"
    return f"merged #{n} merge={merge} head={view['headRefOid'][:8]} cleanup={status}"


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--pr", type=int, required=True)
    ap.add_argument("--head-sha", required=True)
    ap.add_argument("--skip-ci", action="store_true")
    ap.add_argument("--keep-remote", action="store_true")
    ap.add_argument("--dry-run", action="store_true")
    args = ap.parse_args(argv)
    ctx = Ctx(dry_run=args.dry_run)
    try:
        line = finish(ctx, args.pr, args.head_sha, args.skip_ci, args.keep_remote)
    except Exception as e:  # fail closed with a message, never a bare traceback
        print(f"finish_slice: FAILED: {e if isinstance(e, Fail) else repr(e)}", file=sys.stderr)
        if ctx.merged:
            print(f"finish_slice: note: PR #{args.pr} is already merged; fix the cause and re-run for cleanup",
                  file=sys.stderr)
        return 1
    print(line)
    return 0


if __name__ == "__main__":
    sys.exit(main())
