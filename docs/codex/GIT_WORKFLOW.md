# Git Workflow

Full git discipline for BeamDocs agents. `AGENTS.md` -> Git Discipline keeps
the always-on summary; read this file before committing, opening or merging a
PR, tagging, deleting a branch or working with stacked PRs.

The point of these rules is that any slice can be undone with one command.
Uncommitted work cannot be, and that is the failure this file exists to
prevent.

## Before Starting

- Run `git status --short`. If Rafael has uncommitted changes in a file the
  slice will touch, stop and ask him to commit them first. Work of his and work
  of yours in one file makes `git checkout` unusable for either.
- Implementation work happens on `codex/<topic>`, never directly on `main`. If
  the branch does not exist yet, create it before the first edit.

## While Working

- **On a `codex/*` branch, commit each finished slice without being asked.** A
  slice that verifies is a commit, even if the wider task is unfinished. On
  `main`, commit only when Rafael asks.
- Keep commits small and scoped; stage explicit paths, never `git commit -a`.
- `git commit -- <paths>` commits the working tree at those paths and discards
  what is staged there. Never use it after `git rm --cached` or `git add -p`.
  When the index is the point, commit the index with a plain `git commit`.
- Run `git diff --cached --stat` before committing and check the list matches
  what the message promises.
- Do not stage, clean, format, revert or overwrite unrelated user changes.
- Do not include IDE files, build outputs, QA screenshots, generated archives or
  temporary files. A large binary swept in by a wide `git add` is a defect, not
  noise - see the ignore rules for `/qa*`, `/tmp/` and `/bugreport-*.zip`.

## Finishing A Slice

- Before the final response, check changed files and the scoped diff.
- Offer a PR rather than merging to `main` yourself. The PR diff is where
  Rafael reviews code he did not write, and it is the only review surface left.
- A PR that changes production code (any path under `src/main/`) has a
  `## Contract and impact` section (`ACCEPTANCE_CRITERIA.md` -> Process
  Completeness; one line when it touches no protected area). Run
  `codex_check.ps1 -Mode pr` after `gh pr create`, and with
  `-PrNumber <n>` again before a merge.
- Do not open a PR only to record plan status; it rides in the slice's own PR
  or the next one (`WORKER_BRIEF.md` -> Roles).
- After Rafael confirms a device QA pass, offer to tag the verified commit
  `device-ok/<yyyy-mm-dd>` and push the tag. Defects here surface on hardware,
  so a known-good build must stay findable.
- `scripts/finish_slice.py --pr <n> --head-sha <sha>` merges and cleans up
  (worktree, local and remote branch, then the slice's other agent worktrees
  and old log folders). The coordinator runs it only after Rafael's explicit
  "scal" (`COMMANDS.md` -> Finish Slice).
- A branch that is merged or abandoned gets deleted, locally and on `origin`.
  Keep a superseded line of work as `archive/codex/<original-name>`.

## Stacked PRs

A stacked PR is one whose base is another `codex/*` branch rather than `main`.
It exists so a dependent slice can be reviewed on its own diff while its parent
is still open.

- **Retarget the child to `main` before merging the parent**, as part of
  preparing that merge, not as a step decided afterwards:

  ```
  gh pr edit <child> --base main
  gh pr merge <parent> --merge --delete-branch
  ```

- GitHub does **not** retarget a child when its base branch is deleted - it
  closes the child. A closed PR can be neither reopened nor retargeted once its
  base is gone (`Cannot change the base branch of a closed pull request`), so
  the branch has to be resubmitted under a new number and the old one stays in
  the history as a dead entry. This cost a PR on 2026-09-03 and again on
  2026-09-07; assume nothing else about the behaviour.
- Merging a child that still points at the parent branch merges it **into that
  branch, not into `main`** - quietly, with a green result. Check
  `gh pr view <n> --json baseRefName` before every merge.
- After the parent lands, the child's commit list should shrink to only its own
  commits. If it does not, it was never rebased onto the parent's tip.
