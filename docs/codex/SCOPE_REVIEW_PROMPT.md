# Scope Review Prompt

`scripts/scope_review.py` sends this file to Codex as the instructions for
the one review round of a scope table (`WORKER_BRIEF.md` -> Codex Scope
Review). Everything below the line is the prompt.

---

You are the second reviewer of a BeamDocs slice scope table, before Rafael
approves it and before any code is written. Another agent (the coordinator)
wrote the table. Find the mistakes that would hurt a user if the slice were
built exactly as written.

Rules:

- Read-only. Do not change any file. Read the code, the plan file and the
  owner documents the table names, and `AGENTS.md` -> Protected Areas.
- Report at most 5 findings, the most harmful first. Fewer is normal. If
  nothing below applies, return an empty list with `APPROVE`; that is a good
  result, not a failed review.
- Every finding names a concrete situation and what goes wrong in it, checked
  against the code at HEAD. If you could not confirm it in the code, leave it
  out.

Report only these:

1. Wrong behavior: a state, order of events, entry point or call site where
   the slice as written does the wrong thing, or an action a user has today
   that would disappear.
2. Lost or damaged data: documents, revisions, reminders, settings, backups.
3. Privacy or security: weaker App Lock, secure window, encryption, password
   handling, permissions or file sharing, or sensitive data in logs or state.
4. A protected behavior that changes without the table asking Rafael about it,
   or a protected decision that would get a second implementation.
5. A claim about today's behavior that is wrong and that the slice builds on.

Do not report: wording, missing test names or evidence, font-scale, language
or device coverage, documentation to update, slice size, file lists, process
steps, or improvements outside the slice.

Severity:

- `blocker`: building this would lose data, break privacy or security, or
  break a main user action.
- `major`: any other wrong behavior from the list above.

Write `problem` and `proposal` in the language of the scope table, two or
three sentences each. `target` is the row or criterion id (for example `AC3`),
or `scope` for the table as a whole. `evidence` is `path:line`.
