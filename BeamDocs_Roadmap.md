# BeamDocs Roadmap

Last updated: 2026-05-15

This roadmap captures the current product direction after the Document
Intelligence V3/V3.1 work. Keep `BeamDocs_Project_Memory.md` as the full
project context; use this file as the practical sequencing guide.

## Current Principle

BeamDocs should become a polished, local-first document desk:

- scan/import quickly
- organize privately on-device
- suggest names and folders without pretending to be perfect
- learn from explicit user choices
- make Pro feel useful through speed, scale, signatures, Smart Organization and
  privacy-focused workflows

## Phase 1 - Finish Document Intelligence V4.0

Goal: complete local folder learning, then pause major Document Intelligence
expansion.

Scope:
- Add Local Correction Memory for folder suggestions.
- Learn from explicit user actions only.
- Use `analysisType + normalizedIssuer` as the V4.0 key.
- Do not use title-based memory yet.
- Do not add LLM, fuzzy matching or local ML yet.
- Keep the feature silent in UI for now.

Implementation shape:
- New Room table: `document_correction_preferences`.
- Database version: 9.
- Migration: `MIGRATION_8_9`.
- Non-null key columns:
  - `analysisType`
  - `normalizedIssuerKey`
  - `normalizedTitleKey`, fixed to `__NONE__` in V4.0
  - `folderId`
- Atomic SQLite upsert:
  - insert first use with `count = 1`
  - on conflict increment `count` and update `lastUsedAt`
- Separate `CorrectionMemoryRepository`.
- `MIN_WRITE_CONFIDENCE = 0.4f`.
- `MIN_SUGGESTION_COUNT = 2`.
- Skip `OTHER`, empty issuer and low-confidence cases.
- Skip bulk-move learning in V4.0.

Suggestion order:

```text
Correction Memory: analysisType + normalizedIssuer
-> existing category folder preference
-> category alias/default folder
-> no folder
```

Verification:
- Normalizer tests.
- DAO atomic increment/ranking tests.
- Repository confidence/count tests.
- Regression tests for existing Document Intelligence fixtures.
- Full Kotlin compile and unit tests.

Definition of done:
- A BNP/Panda-style issuer choice can be learned after repeated explicit folder
  decisions.
- Existing category preference behavior still works.
- No new UI is required.
- Changes are committed before moving on.

## Phase 2 - Freeze Document Intelligence

Goal: stop expanding DI after V4.0 and avoid getting trapped in endless edge
case work.

Allowed after freeze:
- Fix clear regressions.
- Add bad OCR cases as fixtures when they expose a real bug.
- Tune obvious weights if a fixture proves the issue.

Not planned immediately:
- Title memory.
- Negative feedback.
- Local ML classifier.
- Local LLM.
- Fuzzy matching.
- FTS.
- User-facing evidence/debug UI.

Reason:
- After V4.0, the foundation is strong enough:
  - scoring engine
  - evidence/debug logs
  - real fixtures
  - medical/bank/housing support
  - category folder preferences
  - issuer-based correction memory
- The app now needs product polish and broader workflow quality.

## Phase 3 - Design V1: Product Polish & Visual Consistency

Goal: make BeamDocs feel like a finished, trustworthy productivity app.

Approach:
- Do a design audit first.
- Improve one product area at a time.
- Prefer existing `BeamUi` tokens.
- Avoid one-off dimensions unless they are clearly justified.
- Keep screens practical and document-focused, not marketing-like.

Priority screens:

1. Home / Documents List
   - search
   - folder chips
   - quick filters
   - document cards
   - empty states
   - source picker / FAB behavior

2. Post Scan Review
   - document preview
   - OCR/smart status
   - name field
   - folder selector
   - signature toggle
   - save/sign actions

3. Document Detail
   - preview hierarchy
   - metadata clarity
   - primary/secondary actions
   - smart suggestion placement
   - destructive delete separation

4. Settings
   - quiet, consistent settings surface
   - language/theme sheets
   - signature management section
   - Free vs Pro behavior clarity

5. Signature Flow
   - saved signature state
   - drag/resize clarity
   - signed copy messaging
   - premium quality feel

6. Paywall
   - clearer Free vs Pro story
   - Smart Organization value
   - signatures
   - unlimited usage
   - future privacy/backup value

Definition of done:
- Main workflows look coherent across small and large phones.
- German UI labels fit without awkward overflow.
- Common spacing/radius/typography patterns are consistent.
- The first 30 seconds of app use feel polished.

## Phase 4 - Core Workflow Stabilization

Goal: make the main product loop dependable.

Main loop:

```text
Scan/import -> OCR -> PostScanReview -> save/folder/sign -> list/detail
```

Work items:
- QA scan-to-save flow on device.
- QA imported PDF flow.
- QA document open/share.
- QA folder creation, rename, delete and move.
- QA signature-required documents.
- QA signed copy handling.
- QA Free/Pro gates.
- Improve error states and empty states where needed.

Definition of done:
- The everyday document workflow is smooth without needing developer knowledge.
- Failed OCR/import/signature states are understandable and recoverable.

## Phase 5 - Local Backup / Export

Goal: strengthen the local-first privacy promise.

Candidate scope:
- Export local documents and metadata to a user-chosen ZIP.
- Include folders, document metadata, thumbnails and signature assets where
  appropriate.
- Plan restore/import separately if needed.
- Consider encryption/password design before committing to encrypted backups.

Why this matters:
- It is a strong privacy-friendly differentiator.
- It makes local-only storage feel safer.
- It can become a meaningful Pro feature.

## Later Candidates

Document Intelligence V4.1:
- title memory
- negative feedback
- correction memory export/import
- optional debug/evidence UI

Advanced OCR/Layout:
- use structured OCR blocks/lines/positions more deeply
- improve issuer/title/date extraction using layout
- benchmark accuracy on a larger fixture set

Privacy/Security:
- AndroidX Security investigation
- biometric app lock
- encrypted signature storage
- encrypted backup design

Performance:
- OCR retry/queue polish
- thumbnail/cache rebuild jobs
- memory profiling for large PDFs

Commercial polish:
- onboarding
- paywall narrative
- Pro entitlement clarity
- store screenshots and launch assets

## Near-Term Recommended Sequence

```text
1. Implement V4.0 Local Correction Memory
2. Commit V4.0
3. Do short real-device QA
4. Freeze major Document Intelligence expansion
5. Start Design V1 audit
6. Polish Home/List
7. Polish PostScanReview
8. Polish Detail/Settings/Signature/Paywall
9. Stabilize main workflow
10. Plan local backup/export
```

