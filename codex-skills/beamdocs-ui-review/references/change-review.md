# Change Review Scope

Resolve the requested diff before evaluating it. Include deleted lines: removing a guard, label, semantics modifier, state branch, or token can be the defect.

Trace direct consumers of changed code. Expand one additional hop only when the changed surface is a shared token, reusable component, app shell, or navigation contract. Classify findings precisely:

- `introduced`: the changed code causes the issue.
- `regression`: behavior that previously worked no longer works because of the change.
- `pre-existing`: visible in scope but demonstrably outside the requested change.

Pre-existing observations do not block an otherwise safe change unless the requested change materially worsens them. Keep them separate and limited to three.
