# Code Review Checklist

Use this for self-review and PR review.

## Scope

- Does the diff match the requested task?
- Are unrelated files absent from the diff/staging area?
- Did the change avoid broad refactors and formatting churn?
- Are protected workflows unchanged unless explicitly scoped?

## Architecture

- Are responsibilities in the right layer?
- Did ViewModels avoid platform/storage boundaries?
- Did domain code remain JVM-safe?
- Did feature modules avoid data implementation imports?
- Are new abstractions justified by real duplication, testability or boundary
  clarity?

## Privacy And Data Safety

- Are sensitive values kept out of logs, UI state, nav args, Room, DataStore and
  diagnostics?
- Are raw exceptions mapped to safe error codes/copy?
- Are temporary files scoped and cleaned?
- Are share/export/FileProvider grants minimal?
- Could a failure cause silent data loss or partial commit?

## UI / UX

- Is the primary action clear?
- Are destructive actions protected and understandable?
- Does the layout handle long localized labels?
- Are touch targets large enough?
- Is large font behavior reasonable?
- Are loading/empty/error states present where needed?

## Tests And Verification

- Were targeted tests added or run for changed logic?
- Did compile/build checks run?
- Did lint/static gates run when relevant?
- Was screenshot/device QA run or deferred with a reason?
- Does `git diff --check` pass?

## Final Response

- Context files used.
- Files touched.
- Verification run.
- Skipped checks and reasons.
- Risks/follow-ups.
- Scope cleanliness.
- Privacy/security note when relevant.
