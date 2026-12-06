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

## Smart Recognition Fixtures And Reports

- Does every `LocalSmartRecognitionFixture` declare the applicable closed-set
  `piiFlags`, even though its values are synthetic only?
- Do fixture text and generated benchmark reports contain neither raw personal
  data nor `REDACTED_*`/other redaction placeholders?
- Does the metadata validator pass for fixture IDs, safe signal keys and the
  prohibited path, URI, email and redacted-value patterns?
- Are category, language, expected outcome and abstention expectations reviewed
  without copying OCR/entity values into test names, failure output or reports?
- Does every declared, checkable `piiFlag` carry a locatable synthetic value, so
  the corpus leakage ratchet stays bound to fixture metadata instead of the
  naming pipeline's own privacy verdict?

## UI / UX

- Is the primary action clear?
- Are destructive actions protected and understandable?
- Does the layout handle long localized labels?
- Are touch targets large enough?
- Is large font behavior reasonable?
- Are loading/empty/error states present where needed?
- Does the change follow `BeamDocs_UI_System.md`?
- Did localization and accessibility get coverage proportional to the risk?

## Change Impact (Process Completeness)

- Does the PR touch a protected area? If its section is the one line
  `None: no protected area touched.`, check that claim against the diff; a
  wrong claim is a finding, a right one skips the rest of this block.
- Does the PR's `## Contract and impact` section name the changed contract,
  its consumers and test doubles? (`codex_check.ps1 -Mode pr` only checks
  that the section exists.)
- Is there an impact note for privacy, security and data safety, or a reason
  why none is expected?
- Was a missing contract written down with purpose, invariants, consumers and
  a test for each invariant, with behavior taken from current code marked as
  observed unless an owner document or Rafael confirms it?
- Does each protected decision still have one implementation site, with no
  copied policy and no bypass of the owner?

## Tests And Verification

- Does the evidence match `docs/codex/ACCEPTANCE_CRITERIA.md` -> Behavioral
  Evidence: for a bug fix a test that fails before the fix, for changed
  semantics a check against the production implementation, lifecycle paths
  for persistence or files, and a forced ordering for a race?
- Is every structural check reported as structural, not as proof of behavior?
- Were targeted tests added or run for changed logic?
- Did compile/build checks run?
- Did lint/static gates run when relevant?
- Was screenshot/device QA run or deferred with a reason?
- Does `git diff --check` pass?

## Final Response

Follow `AGENTS.md` -> Final Response.
