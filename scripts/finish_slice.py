"""Finish a slice: merge an approved PR and clean up what the slice left on disk.

The coordinator runs this only after Rafael's explicit "scal" for the PR.

    python -I scripts/finish_slice.py --pr <n> --head-sha <sha> [--skip-ci] [--keep-remote] [--dry-run]
    python -I scripts/finish_slice.py --prune-only [--dry-run]

Fails closed (exit 1, no merge, no cleanup) when the PR is closed, based on
something other than main, has an open stacked child, has a different head
SHA, fails `codex_check.ps1 -Mode pr`, or its worktree has uncommitted
changes. Idempotent: an already merged PR goes straight to cleanup, and
anything already gone is reported as absent.

After the merge it also removes the slice's other agent worktrees under
`<main>/.claude/worktrees`, leftover folders there and old log folders in
`<main>/tmp` (rules: `docs/codex/COMMANDS.md` -> Finish Slice), then reports
disk use. A problem in that pass never fails a merge. `--prune-only` runs the
pass without a merge.

The main checkout's HEAD and branch are never touched. Last stdout line:
`merged #<n> merge=<sha8> head=<sha8> cleanup=ok|partial|leftover:<path>`, or
`pruned worktrees=<n> folders=<n> tmp=<n> cleanup=ok|partial`.
"""
import argparse
import fnmatch
import hashlib
import json
import os
import re
import shutil
import stat
import subprocess
import sys
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MAIN = "main"
DAY = 24 * 3600
GIB = 1 << 30
WORKTREE_MIN_AGE = DAY        # a foreign worktree or leftover folder must be quiet this long
TMP_MIN_AGE = 14 * DAY        # a log folder must be quiet this long
SIZE_WARN_BYTES = 5 * GIB     # .claude/worktrees plus tmp
FREE_WARN_BYTES = 30 * GIB    # free space of the main checkout's drive
LOG_DIR_PATTERNS = ("codex-*", "*-qa", "*-qa-check", "*-worker", "*-mutations*", "*-red", "*-green",
                    "*-trace", "*-timing*")
LOG_DIR_NUMBERED = re.compile(r".*-worker\d+")
PROTECTED_FILE_PATTERNS = ("*scope*.md", "*brief*.md")
HOLDS_GIT = "holds a .git entry"


class Fail(Exception):
    """A fail-closed stop: message goes to stderr, exit code 1."""


class Refused(Exception):
    """The delete guard said no; the folder stays and the reason is printed."""


def real_run(argv, cwd=None):
    p = subprocess.run(argv, cwd=cwd, capture_output=True, text=True, encoding="utf-8", errors="replace")
    return p.returncode, p.stdout, p.stderr


class Ctx:
    """All side effects. `read` runs read-only commands, `mutate` everything else."""

    def __init__(self, run=real_run, dry_run=False, out=None, exists=os.path.exists, cwd=None, repo=None,
                 now=time.time, rmtree=None, disk_free=None):
        self.run = run
        self.dry_run = dry_run
        self.out = out if out is not None else (lambda line: print(line, flush=True))
        self.exists = exists
        self.cwd = cwd or os.getcwd()
        self.repo = repo or str(ROOT)  # commands run here, whatever directory the script started in
        self.now = now
        self.rmtree = rmtree or force_rmtree
        self.disk_free = disk_free or (lambda path: shutil.disk_usage(path).free)
        self.merged = False

    def read(self, argv, cwd=None):
        return self.run(argv, cwd or self.repo)

    def mutate(self, argv, cwd=None):
        if self.dry_run:
            self.out("dry-run: would run: " + " ".join(argv))
            return 0, "", ""
        return self.run(argv, cwd or self.repo)


def parse_worktrees(porcelain):
    """Entries of `git worktree list --porcelain` as dicts: path, branch (None when detached),
    head, locked (None, or the lock reason, which may be empty) and prunable."""
    entries, cur = [], None
    for line in porcelain.splitlines():
        if line.startswith("worktree "):
            cur = {"path": line[len("worktree "):].strip(), "branch": None, "head": "", "locked": None,
                   "prunable": False}
            entries.append(cur)
        elif cur is None:
            continue
        elif line.startswith("branch "):
            ref = line[len("branch "):].strip()
            cur["branch"] = ref[len("refs/heads/"):] if ref.startswith("refs/heads/") else ref
        elif line.startswith("HEAD "):
            cur["head"] = line[len("HEAD "):].strip()
        elif line == "locked" or line.startswith("locked "):
            cur["locked"] = line[len("locked"):].strip()
        elif line == "prunable" or line.startswith("prunable "):
            cur["prunable"] = True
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
    fields = "headRefName,headRepositoryOwner,baseRefName,headRefOid,state,mergeCommit,commits"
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


def agent_branch_name(worktree_path):
    """The throwaway branch that belongs to an `agent-<id>` worktree folder, or None."""
    m = re.fullmatch(r"agent-(\w+)", Path(worktree_path).name)
    return f"worktree-agent-{m.group(1)}" if m else None


def drop_agent_branch(ctx, worktree_path, quiet=False):
    """Delete the throwaway worktree-agent-<id> branch of an isolated agent worktree, if safe."""
    name = agent_branch_name(worktree_path)
    if not name:
        return
    code, _, _ = ctx.read(["git", "show-ref", "--verify", "--quiet", f"refs/heads/{name}"])
    if code != 0:
        if not quiet:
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


class Sweep:
    """What one cleanup pass removed (or, in a dry run, would remove) and what it could not."""

    def __init__(self):
        self.worktrees = 0
        self.folders = 0
        self.tmp = 0
        self.leftovers = []


def worktrees_root(main_path):
    return os.path.normpath(os.path.join(main_path, ".claude", "worktrees"))


def tmp_root(main_path):
    return os.path.normpath(os.path.join(main_path, "tmp"))


def is_child(root, path):
    return norm(os.path.dirname(os.path.abspath(path))) == norm(root)


def extended(path):
    """Absolute path with the Windows long-path prefix, so paths over 260 characters work."""
    p = os.path.abspath(path)
    return "\\\\?\\" + p if os.name == "nt" and not p.startswith("\\\\") else p


def is_link(path):
    return os.path.islink(path) or getattr(os.path, "isjunction", lambda p: False)(path)


def _clear_read_only(func, path, _exc):
    os.chmod(path, stat.S_IWRITE)
    func(path)


def force_rmtree(path):
    """Delete a folder tree, long paths and read-only files included. Raises OSError."""
    handler = "onexc" if sys.version_info >= (3, 12) else "onerror"
    shutil.rmtree(extended(path), **{handler: _clear_read_only})


def delete_refusal(ctx, path, main_path):
    """Why `path` must not be deleted, or None. Only a real folder that is a direct child of
    `<main>/.claude/worktrees` or `<main>/tmp` passes; everything is compared after resolving links."""
    try:
        real = os.path.realpath(path)
        main_real = os.path.realpath(main_path)
        roots = [os.path.realpath(worktrees_root(main_path)), os.path.realpath(tmp_root(main_path))]
        keep = [("the main worktree", main_real), ("the current directory", os.path.realpath(ctx.cwd)),
                ("the running script", os.path.realpath(ctx.repo))]
    except OSError as e:
        return f"path cannot be resolved: {e}"
    for label, kept in keep:
        if contains(real, kept):
            return f"holds {label}"
    if is_link(path):
        return "is a link"
    if not any(contains(main_real, r) and norm(os.path.dirname(real)) == norm(r) for r in roots):
        return "not a direct child of <main>/.claude/worktrees or <main>/tmp"
    return None


def safe_delete(ctx, path, main_path):
    """Delete one folder under a cleanup root. Raises Refused when the guard says no; returns
    None when the folder is gone (or the run is dry), else what went wrong."""
    reason = delete_refusal(ctx, path, main_path)
    if reason:
        raise Refused(reason)
    if ctx.dry_run:
        return None
    try:
        ctx.rmtree(path)
    except OSError as e:
        return f"delete failed: {e}"
    return "still there after the delete" if ctx.exists(path) else None


def walk(path, strict=True):
    """Every os.DirEntry below `path`, links and junctions not followed. Raises OSError when strict."""
    stack = [extended(path)]
    while stack:
        try:
            with os.scandir(stack.pop()) as it:
                found = list(it)
        except OSError:
            if strict:
                raise
            continue
        for entry in found:
            yield entry
            if entry.is_dir(follow_symlinks=False) and not getattr(entry, "is_junction", lambda: False)():
                stack.append(entry.path)


def stamp(st):
    """The later of a file's modification and creation time (a fresh copy keeps its old mtime)."""
    birth = getattr(st, "st_birthtime", None)
    return max(st.st_mtime, st.st_ctime if birth is None else birth)


def stay_reason(path, cutoff, protect=False, repo=False):
    """Why a folder stays: it or something in it was created or changed after `cutoff`; with
    `protect`, it holds working material (a `boards` folder, a scope or brief file); with `repo`,
    it holds a `.git` entry at any depth. None when nothing speaks for keeping it. Raises OSError
    when the folder cannot be read."""
    if stamp(os.stat(extended(path))) > cutoff:
        return "changed too recently"
    for entry in walk(path):
        name = entry.name.lower()
        if repo and name == ".git":
            return HOLDS_GIT
        if protect and entry.is_dir(follow_symlinks=False) and name == "boards":
            return "holds a boards folder"
        if protect and any(fnmatch.fnmatchcase(name, p) for p in PROTECTED_FILE_PATTERNS):
            return f"holds {entry.name}"
        if stamp(entry.stat(follow_symlinks=False)) > cutoff:
            return "changed too recently"
    return None


def is_log_dir_name(name):
    n = name.lower()
    return any(fnmatch.fnmatchcase(n, p) for p in LOG_DIR_PATTERNS) or bool(LOG_DIR_NUMBERED.fullmatch(n))


def pr_commits(view):
    """The merged PR's own commits. The merge commit is left out: it is the tip of main, where a
    worker of another slice sits before its first commit."""
    oids = {c.get("oid") for c in view.get("commits") or [] if isinstance(c, dict)}
    oids.add(view.get("headRefOid"))
    oids.discard(None)
    oids.discard(merge_oid(view))
    return oids


def judge_worktree(ctx, entry, commits):
    """(True, why) when a registered worktree may be removed, else (False, why it stays)."""
    path = entry["path"]
    if contains(path, ctx.cwd):
        return False, "holds the current directory"
    if entry["locked"] is not None:
        return False, "locked" + (": " + entry["locked"] if entry["locked"] else "")
    if entry["branch"] is not None and entry["branch"] != agent_branch_name(path):
        return False, f"on branch {entry['branch']}"
    if not os.path.lexists(os.path.join(path, ".git")):
        return False, "no .git entry"
    code, out, _ = ctx.read(["git", "-C", path, "--no-optional-locks", "status", "--porcelain"])
    if code != 0:
        return False, "git status failed"
    if out.strip():
        return False, "uncommitted changes"
    head = entry["head"]
    if not head:
        return False, "no HEAD"
    code, _, _ = ctx.read(["git", "merge-base", "--is-ancestor", head, "origin/main"])
    planned = ctx.dry_run and head in commits  # a dry run before the merge: its commits reach main with it
    if code != 0 and not planned:
        return False, f"HEAD {head[:8]} is not in origin/main"
    if head in commits:
        return True, "clean, HEAD is a commit of the merged PR"
    try:
        recent = stay_reason(path, ctx.now() - WORKTREE_MIN_AGE)
    except OSError as e:
        return False, f"cannot be read: {e}"
    if recent:
        return False, "younger than 24 hours and not at a commit of the merged PR"
    return True, "clean, HEAD in origin/main, older than 24 hours"


def current_entry(ctx, path):
    """The usable worktree git lists at `path` right now, or None. Raises Fail on an unreadable list."""
    code, out, err = ctx.read(["git", "worktree", "list", "--porcelain"])
    if code != 0:
        raise Fail(f"git worktree list failed: {err.strip()}")
    return next((e for e in parse_worktrees(out) if norm(e["path"]) == norm(path) and not e["prunable"]), None)


def remove_swept_worktree(ctx, entry, main_path):
    """Remove one judged worktree. Raises Refused or Fail; returns None when gone, else what went wrong.

    The list is read again first: judging the worktrees before this one took time, and a worker may
    have committed, switched branch or been locked since. `git worktree remove` runs without --force,
    so git checks once more that the worktree is clean and unlocked. When it refuses, the worktree is
    still registered and nothing is deleted here. When it fails halfway (long paths), git has dropped
    the registration and the rest is deleted. `git worktree prune` is never run: it acts on the whole
    repository, worktrees outside the cleanup roots included."""
    path = entry["path"]
    reason = delete_refusal(ctx, path, main_path)
    if reason:
        raise Refused(reason)
    now = current_entry(ctx, path)
    if now is None or any(now[key] != entry[key] for key in ("head", "branch", "locked")):
        raise Refused("changed while it was judged")
    code, _, err = ctx.mutate(["git", "worktree", "remove", path])
    if ctx.dry_run or (code == 0 and not ctx.exists(path)):
        return None
    if current_entry(ctx, path) is not None:
        return f"git worktree remove refused: {err.strip()}"
    return safe_delete(ctx, path, main_path)


def sweep_one(ctx, sweep, label, path, why, remove):
    """Run one removal and print its outcome. Returns True when the folder is gone or planned."""
    try:
        problem = remove()
    except Refused as r:
        ctx.out(f"{label}: kept {path} (refused: {r})")
        return False
    except Fail as f:
        problem = str(f)
    if problem:
        sweep.leftovers.append(path)
        ctx.out(f"{label}: leftover {path} ({problem})")
        return False
    ctx.out(f"dry-run: would remove {path} ({why})" if ctx.dry_run else f"{label}: removed {path} ({why})")
    return True


def sweep_worktrees(ctx, sweep, main_path, commits, skip_path):
    """Remove the agent worktrees a finished slice left under <main>/.claude/worktrees, then the
    unregistered leftover folders there. Whatever fails a test stays and is printed with the reason."""
    root = worktrees_root(main_path)
    if not os.path.isdir(root):
        return
    code, out, err = ctx.read(["git", "worktree", "list", "--porcelain"])
    if code != 0:
        raise Fail(f"git worktree list failed: {err.strip()}")
    listed = [e for e in parse_worktrees(out) if not e["prunable"]]  # a prunable entry is one git cannot
    registered = set()                                                # find: its folder is a leftover
    for entry in listed:
        path = entry["path"] = os.path.normpath(entry["path"])
        if not is_child(root, path):
            continue
        registered.add(norm(path))
        if skip_path and norm(path) == norm(skip_path):
            continue
        remove, why = judge_worktree(ctx, entry, commits)
        if not remove:
            ctx.out(f"worktree: kept {path} ({why})")
        elif sweep_one(ctx, sweep, "worktree", path, why, lambda: remove_swept_worktree(ctx, entry, main_path)):
            sweep.worktrees += 1
            drop_agent_branch(ctx, path, quiet=True)
    for item in sorted(os.scandir(root), key=lambda d: d.name):
        path = item.path
        if not item.is_dir(follow_symlinks=False) or norm(path) in registered:
            continue
        if skip_path and norm(path) == norm(skip_path):
            continue
        if any(contains(path, e["path"]) for e in listed):
            ctx.out(f"folder: kept {path} (holds a registered worktree)")
            continue
        try:
            reason = stay_reason(path, ctx.now() - WORKTREE_MIN_AGE, repo=True)
        except OSError as e:
            ctx.out(f"folder: kept {path} (cannot be read: {e})")
            continue
        if reason:
            detail = "but holds a .git entry" if reason == HOLDS_GIT else "younger than 24 hours"
            ctx.out(f"folder: kept {path} (not a registered worktree, {detail})")
            continue
        why = "not a registered worktree, no .git entry, older than 24 hours"
        if sweep_one(ctx, sweep, "folder", path, why, lambda: safe_delete(ctx, path, main_path)):
            sweep.folders += 1


def prune_tmp(ctx, sweep, main_path):
    """Remove old log folders from <main>/tmp: top-level directories only, named like a log folder,
    quiet for 14 days, holding no boards folder and no scope or brief file."""
    root = tmp_root(main_path)
    if not os.path.isdir(root):
        return
    other = 0
    for item in sorted(os.scandir(root), key=lambda d: d.name):
        if not item.is_dir(follow_symlinks=False):
            continue
        if not is_log_dir_name(item.name):
            other += 1
            continue
        try:
            reason = stay_reason(item.path, ctx.now() - TMP_MIN_AGE, protect=True)
        except OSError as e:
            reason = f"cannot be read: {e}"
        if reason:
            ctx.out(f"tmp: kept {item.name} ({reason})")
            continue
        why = "log folder, nothing newer than 14 days"
        if sweep_one(ctx, sweep, "tmp", item.path, why, lambda: safe_delete(ctx, item.path, main_path)):
            sweep.tmp += 1
    if other:
        ctx.out(f"tmp: {other} folder(s) left alone (name is not a log folder pattern)")


def tree_size(path):
    """Bytes of all files below `path`; unreadable parts count as zero."""
    total = 0
    if os.path.isdir(path):
        for entry in walk(path, strict=False):
            try:
                if not entry.is_dir(follow_symlinks=False):
                    total += entry.stat(follow_symlinks=False).st_size
            except OSError:
                pass
    return total


def report_disk(ctx, main_path):
    """Print the size of the two cleanup roots and the drive's free space. Warnings are only text."""
    def gib(n):
        return f"{n / GIB:.1f} GiB"
    used = tree_size(worktrees_root(main_path)), tree_size(tmp_root(main_path))
    try:
        free = ctx.disk_free(main_path)
    except OSError:
        free = None
    ctx.out(f"disk: .claude/worktrees={gib(used[0])} tmp={gib(used[1])} "
            f"free={'unknown' if free is None else gib(free)}")
    if sum(used) > SIZE_WARN_BYTES:
        ctx.out(f"WARNING: .claude/worktrees and tmp together hold {gib(sum(used))}, "
                f"over {gib(SIZE_WARN_BYTES)}")
    if free is not None and free < FREE_WARN_BYTES:
        ctx.out(f"WARNING: the drive has {gib(free)} free, under {gib(FREE_WARN_BYTES)}")


def sweep_disk(ctx, main_path, commits=frozenset(), skip_path=None):
    """The pass after a merge (or alone, with --prune-only). A failing step is recorded as a
    leftover and never raises: a cleanup problem must not turn a finished merge into a failure."""
    sweep = Sweep()
    steps = (("worktrees", lambda: sweep_worktrees(ctx, sweep, main_path, commits, skip_path)),
             ("tmp", lambda: prune_tmp(ctx, sweep, main_path)),
             ("disk report", lambda: report_disk(ctx, main_path)))
    for name, step in steps:
        try:
            step()
        except Exception as e:  # reported below, by design
            sweep.leftovers.append(name)
            ctx.out(f"cleanup: step '{name}' failed: {e if isinstance(e, Fail) else repr(e)}")
    return sweep


def prune_only(ctx):
    """The cleanup pass without a merge. Returns the final report line; raises Fail."""
    code, out, err = ctx.read(["git", "worktree", "list", "--porcelain"])
    if code != 0:
        raise Fail(f"git worktree list failed: {err.strip()}")
    entries = parse_worktrees(out)
    if not entries:
        raise Fail("git worktree list returned no worktrees")
    code, _, err = ctx.mutate(["git", "fetch", "origin", "--prune"])
    if code != 0:
        raise Fail(f"git fetch origin --prune failed: {err.strip()}")
    sweep = sweep_disk(ctx, entries[0]["path"])
    counts = f"worktrees={sweep.worktrees} folders={sweep.folders} tmp={sweep.tmp}"
    if ctx.dry_run:
        return f"dry-run: would prune {counts}"
    return f"pruned {counts} cleanup={'partial' if sweep.leftovers else 'ok'}"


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
    sweep = sweep_disk(ctx, main_path, pr_commits(view), worktree["path"] if worktree else None)
    merge = merge_oid(view)[:8] or "unknown"
    if ctx.dry_run:
        return f"dry-run: would finish #{n} merge={merge} head={view['headRefOid'][:8]}"
    status = f"leftover:{leftover}" if leftover is not None else "partial" if sweep.leftovers else "ok"
    return f"merged #{n} merge={merge} head={view['headRefOid'][:8]} cleanup={status}"


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--pr", type=int)
    ap.add_argument("--head-sha")
    ap.add_argument("--skip-ci", action="store_true")
    ap.add_argument("--keep-remote", action="store_true")
    ap.add_argument("--dry-run", action="store_true")
    ap.add_argument("--prune-only", action="store_true",
                    help="no merge: only remove stale agent worktrees and old log folders")
    args = ap.parse_args(argv)
    merge_args = args.pr is not None or args.head_sha or args.skip_ci or args.keep_remote
    if args.prune_only and merge_args:
        ap.error("--prune-only takes no --pr, --head-sha, --skip-ci or --keep-remote")
    if not args.prune_only and (args.pr is None or not args.head_sha):
        ap.error("--pr and --head-sha are required (or use --prune-only)")
    for stream in (sys.stdout, sys.stderr):  # a folder name outside the console code page must not
        if hasattr(stream, "reconfigure"):   # raise in the middle of the cleanup
            stream.reconfigure(errors="backslashreplace")
    ctx = Ctx(dry_run=args.dry_run)
    try:
        if args.prune_only:
            line = prune_only(ctx)
        else:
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
