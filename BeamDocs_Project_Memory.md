# BeamDocs - project memory

Last updated: 2026-05-27

Roadmap note:
- Primary planning now lives in Notion:
  `BeamDocs Design Roadmap Kanban`
  (`https://www.notion.so/c1c3a7dd01b64f0ca6157eca9be4b737`), under Rafael's
  `Beam Docs` page. Use that kanban as the active work board for current
  status, priorities, owners, design tasks, Definition of Done and QA notes.
- Keep `BeamDocs_Roadmap.md` as a lightweight repo snapshot / agent contract,
  not the main task board. It should preserve the current product principles,
  phase-level sequencing, major decisions, and verification expectations close
  to the code.
- Use memory for stable context and decisions; use Notion for operational
  planning; use the roadmap file for a concise, versioned baseline that future
  agents can read without needing Notion access.
- After any meaningful code, design, planning, QA or product decision change,
  update the relevant Notion kanban card before considering the work complete.
  Keep status, priority, owner, Definition of Done, implementation notes and QA
  notes current. If no card exists, create one or ask Rafael where it should
  live.
- When a fundamental product/design/architecture decision changes, also update
  `BeamDocs_Project_Memory.md` and, if it changes sequencing or phase scope,
  update `BeamDocs_Roadmap.md`.
- Keep the roadmap status-aware but compact. Completed work should become the
  new baseline, not a task to redo. For the current Phase 3 work: P0/P0a is
  done, P1 is implemented/manual-QA checked, P2 search/filter/retrieval states
  are implemented and smoke-tested, P3 direct scan flow is implemented and
  verified, P0b should be handled incrementally in files touched by later work,
  and the next design pass should start from the Notion kanban sequence.
- Flow/UI audit (2026-05-17): conclusions from device screenshots, the prior
  research report, and flow review are captured as **action items in Roadmap
  Phase 3 (P1-P6, P3b, P3c)** rather than kept as separate archive documents.
  Key product decisions:
  - Main loop stays: Home → Scan/Import → PostScanReview → list/detail/sign.
  - Primary Home scan action should open ML Kit Scanner immediately; PDF import
    is secondary.
  - PostScanReview = **check, decide, save** screen: preview/share/print/discard
    first, then name/folder and intentional save. OCR stays in background.
  - Paywall **before** blocked Pro actions when possible (especially signatures).
  - Add-source sheet is no longer the default primary scan path; keep it only
    if useful as a secondary/menu surface.
  - Scan-to-sign should not be a normal Home primary option. Signing belongs to
    explicit post-save document actions.
  - Signature onboarding uses scan/gallery, not on-screen drawing.
- Hardcoded `dp` / touch-target audit (2026-05-17, 141 `.kt` files): P0/P0a is
  complete. `BeamUi` now has the Phase 3 touch-target/layout foundation,
  `BeamIconButton` exists for icon-only actions, and critical real touch
  targets in detail OCR, detail actions, post-scan OCR retry, settings icon
  surfaces and signature placement/actions use at least 48dp. P0b token sweeps
  remain incremental by file (`DocumentsScreen`, `SettingsScreen`, paywall,
  signature, detail smart sections, etc.).

Design mockup reference - 2026-05-24:
- Rafael provided `scanner (1).zip` as the current design reference pack. It is
  a local design-canvas export and should stay local, not committed to GitHub.
- Use the v3 mockups inside that archive as the visual target for the ongoing
  design pass, especially:
  - `v3/scan-review-redesign.jsx`
  - `v3/settings-redesign.jsx`
  - `v3/doc-detail-redesign.jsx`
  - `v3/home-redesign.jsx`
- When updating screens, translate the mockup into production Compose while
  preserving real app behavior, stable IDs/keys, localization and accessibility.
  Do not copy placeholder/mock behavior if it conflicts with the current app
  flow.
- Adopt the provided v3 palette for touched redesigned screens unless the app
  theme system is being intentionally reconciled:
  - Dark: background `#0B1117`, surface `#161B22`, surface variant `#21262D`,
    primary teal `#2DD4BF`, success `#3FBA77`, danger `#F87171`.
  - Light: background `#F6F8FA`, surface `#FFFFFF`, surface variant `#EEF2F4`,
    primary teal `#006D68`, success `#1F8A5B`, danger `#D92D20`.
- Current implementation progress from this pass:
  - PostScanReview now follows the v3 compact scan-review direction with v3
    palette tokens, compact action pills, combined name/folder card, compact
    Smart suggestion bar, pill-shaped sticky save CTA and a larger fixed-height
    preview so the review screen fills the phone better.
  - Document Detail now follows the v3 document-detail direction: larger
    full-width preview, primary Open PDF / Sign action overlay, compact
    secondary action strip, inline category/folder chips, combined OCR card,
    inline Smart suggestion and separated delete row.
  - Home was matched closer to `v3/home-redesign.jsx`, but with Rafael's
    product correction: the bottom dock contains only the dominant Scan
    document CTA. Import stays in the top navigation; Folder and Sign remain
    contextual actions elsewhere instead of competing on Home.
  - Settings now follows the v3 grouped-card direction: a Pro upgrade card is
    shown only for Free users, grouped cards cover
    appearance/signature/privacy/about, analytics was removed because the
    current product does not use analytics, and theme labels were shortened
    across locales (`Domyślny`, `Default`, `Standard`, etc.).
  - Shared `BeamQuickActions` is available for adaptive secondary action groups
    and is wired into Detail and Signature source actions.
  - The active Notion kanban task titles and descriptions were translated into
    Polish for Rafael while keeping Notion schema/status values stable.
  - `:app:compileDebugKotlin --console=plain` passed after the scan review,
    detail and Home v3 layout passes. Device screenshot/font-scale QA is still
    pending for the final Home dock simplification.

Resolved V4 review follow-ups:
- Added Local Correction Memory repository coverage for normalized writes,
  repeated corrections relying on DAO upsert, `count >= 2` lookup threshold,
  ranked DAO lookup usage, skip rules, and defensive folder lookup.
- Fixed dependency direction: `NO_ISSUER_KEY` / `NO_TITLE_KEY` now live with
  `CorrectionMemoryKeyNormalizer` in domain, while Room data code depends on the
  domain constants.
- PostScanReview Save is treated as explicit user confirmation for Correction
  Memory, including when an auto-prefilled suggestion is visible. Learning is
  still gated by analysis type, issuer, folder and confidence skip rules.
- Latest V4 verification run on 2026-05-15:
  `.\gradlew.bat --no-daemon :app:testDebugUnitTest --tests "com.rafaelpaula.beamdocs.documents.domain.intelligence.CorrectionMemoryKeyNormalizerTest" --tests "com.rafaelpaula.beamdocs.documents.data.repository.CorrectionMemoryRepositoryImplTest" --console=plain` passed.
  `.\gradlew.bat :app:compileDebugKotlin --console=plain` passed.
  `.\gradlew.bat :app:testDebugUnitTest --console=plain` passed.

## What BeamDocs Is

BeamDocs is a private, local-first Android PDF scanner for everyday documents:
invoices, receipts, contracts, tax documents, notes and other paperwork.

Core promise:
- fast scan-to-PDF flow
- private by default
- OCR and organization happen locally
- Free version stays useful
- Pro version adds speed, scale and Smart Organization

OCR engine note:
- BeamDocs already uses on-device Google ML Kit Text Recognition for raw OCR
  (`OcrManager` renders PDF pages to bitmaps and calls
  `TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)`).
- The custom BeamDocs logic is the local post-OCR intelligence layer:
  classification, suggested names, folder suggestions, confidence scoring and
  correction memory.
- Future OCR work should be framed as an ML Kit quality pass, not replacing a
  custom OCR engine: improve render resolution/preprocessing, consider
  language/script options, reuse block/line layout data where helpful, and keep
  the local-first privacy promise.

OCR / Smart Organization quality decision - 2026-05-24:
- Rafael explicitly called out that if BeamDocs advertises OCR and document
  recognition, the recognition must be genuinely good, not just visually
  polished. Treat this as a product-quality commitment before making stronger
  Smart Organization marketing claims.
- Previous OCR risk: `OcrManager` rendered OCR input too much like a preview
  path, which could be too low-quality for small fonts, receipts, tables, bank
  numbers and housing-fee statements. Current baseline after `7dbc73c`
  (`Start OCR P0 quality guardrails`): OCR bitmap sizing is centralized in
  `OcrRenderPolicy`, uses measured adaptive long-edge targets, keeps a
  max-pixel memory cap and has unit coverage before deeper ML Kit tuning.
- Current Smart risk: Document Intelligence is deterministic and rule-based. It
  depends on OCR text quality, exact/near-exact rule matches, issuer/date
  extraction and confidence gates. A weak type should not be rescued by a
  random issuer/date and shown as a confident recognition.
- Current workflow baseline after `7dbc73c`: `DocumentsRepositoryImpl` has unit
  coverage proving non-`DONE` OCR statuses clear stale Smart/analysis metadata,
  partial failure may keep readable text without keeping invalid analysis, and
  successful OCR+analysis still goes through the atomic
  `updateOcrSuccessWithAnalysis(...)` DAO path. Remaining workflow risk:
  `OcrWorker`, retry behavior and Review/Detail observation still need deeper
  coverage/refactor so UI does not rely on polling or ambiguous final states.
- New Notion kanban cards created from this analysis:
  - `OCR P0: lepszy render i preprocessing pod ML Kit`
  - `OCR P0: spójny zapis statusu, analizy i retry`
  - `Smart P0: bezpieczne confidence i mniej fałszywych rozpoznań`
  - `Smart P1: wykorzystać linie i bloki ML Kit do lepszych encji`
  - `OCR P1: importowane PDF-y czytać natywnie przed OCR`
  - `OCR P1: wielojęzyczne rozpoznawanie dokumentów`
  - `UX P1: uczciwe copy OCR i feedback dla sugestii`
  - `QA P2: fixture i benchmark rozpoznawania dokumentów`
- Near-term implementation bias: start with OCR input quality, status
  consistency and confidence gating. Then improve structured OCR/layout and PDF
  text extraction. Use fixtures/benchmarks before claiming accuracy gains.
- Multilingual requirement: document language is independent from app locale.
  Start with PL/DE/EN fixtures and rules, but keep the architecture open for
  more languages. Suggested names must not awkwardly mix UI language and document
  language; prefer neutral stable formats or UI-layer localized type labels.

Smart Recognition V1 foundation - 2026-05-26:
- Commit `4763648` (`Add Smart Recognition V1 foundation`) implemented the
  first local hybrid-recognition foundation without adding a model yet.
- Added manifest-driven Document Intelligence fixtures via
  `document_intelligence_manifest.csv`, including real OCR cases for Poczta
  Polska postal authorization and BIG InfoMonitor debt registry notice.
- Added shared `RecognitionThresholds`, explicit `DocumentNamingPolicy`,
  `OcrDocumentText`, `DocumentCandidate`, `EvidencePenalty` and
  `DocumentCandidateExtractor`.
- `DocumentAnalyzer` now routes through the selected candidate while preserving
  deterministic output. Candidate evidence can now represent cases such as
  "bank-like terms inside an official debt notice" without letting generic
  section labels become titles.
- Naming fixes from the real cases: recognized official letters/forms can omit
  scan dates; fallback English `Document` was replaced by neutral `Scan`; known
  issuers/titles include `Poczta Polska`, `Pelnomocnictwo pocztowe`,
  `BIG InfoMonitor` and debt-registry notices.
- Verification for the committed foundation passed:
  `:app:compileDebugKotlin`, full `:app:testDebugUnitTest`, targeted
  Smart Recognition tests and `git diff --check`.

Smart Recognition fixture/naming cleanup - 2026-05-26:
- Added redacted real OCR fixtures for Rafael's ING cases:
  a German ING foreign-data bank letter and an English ING FATCA/CRS tax
  self-certification form.
- This deliberately does not add a global bank database. The cleanup uses
  scalable patterns plus a tiny real-case issuer normalization layer:
  `ING-DiBa` / `ING-DiBo` / `ING-DiRo` OCR variants normalize to `ING`.
- `DocumentEntityExtractor` now detects `FATCA CRS Self-certification` as a tax
  document title and filters technical alphanumeric OCR codes from issuer/title
  candidates. `DocumentNameGenerator` also ignores such codes when building
  names.
- Expected behavior from the new fixtures: German ING letter stays `BANK` with
  a clean `ING Bank ...` style name; English ING FATCA/CRS stays `TAX` with a
  clean `ING FATCA CRS Self-certification ...` style name; BIG/Poczta fixtures
  continue to guard against false `Bank`, `Document`, date and section-label
  names.
- Verification passed: targeted Document Intelligence/component tests, full
  `:app:testDebugUnitTest`, and `:app:compileDebugKotlin`.

Smart benchmark + UnderstandingEngine foundation - 2026-05-26:
- Added `DocumentUnderstandingEngine` as the thin fusion/decision layer above
  extracted candidates, confidence scoring and naming. V1 still preserves the
  deterministic selected candidate; future TFLite/LiteRT work should enter the
  engine first as a shadow `ModelUnderstandingSignal`.
- Added a manifest-driven benchmark report test for approved fixtures. The
  report prints fixture count, pass/fail count, language/quality coverage,
  confidence bands and name include/exclude checks without logging raw OCR text.
- The first benchmark run caught a housing-fees naming gap, so
  `DocumentEntityExtractor` now normalizes the real housing issuer pattern to
  `Biuro Obslugi Nieruchomosci`.
- Current benchmark baseline: 10 approved fixtures, 10 passing; PL/DE/EN are
  covered; `de_ing_bank_foreign_data_001` remains the intentional
  medium-confidence case.
- Verification passed:
  targeted `:app:testDebugUnitTest --tests "com.rafaelpaula.beamdocs.documents.domain.intelligence.*"`,
  full `:app:testDebugUnitTest`, and `:app:compileDebugKotlin`.

Smart shadow-model boundary - 2026-05-26:
- Added `DocumentTypeModelClassifier` and default
  `NoOpDocumentTypeModelClassifier` so the analyzer can request a local model
  signal without changing UI behavior or requiring a bundled model asset.
- `DocumentAnalyzer` now passes the optional model signal into
  `DocumentUnderstandingEngine`; the final type/name/category still come from
  deterministic candidates.
- Added `DocumentTypeModelConfig` as the model contract: target runtime is
  TFLite/LiteRT CPU, asset path is `models/document_type_v1.tflite`, and label
  order covers every `DocumentType` exactly once.
- `DocumentIntelligenceBenchmarkTest` now reports `ruleType`, `modelType`,
  `modelConfidence`, `agreement` and `finalType`. With the current NoOp model,
  the report explicitly shows `modelType=none` / `agreement=NO_SIGNAL`.
- Gradle is configured not to compress `.tflite` assets, preparing the APK
  packaging path for a later real local model.

Smart entity-evidence planning - 2026-05-27:
- Rafael asked whether the new OCR entity recognition should feed the local AI
  layer. Decision: yes, but as a defensive domain signal before any real bundled
  model, not as UI-driven magic.
- New Notion card:
  `Smart P1: podpiac encje OCR do lokalnego UnderstandingEngine`
  (`https://www.notion.so/36d14d57d6ef814a8a0bc5db8d425ad0`).
- The OCR entity detectors currently used by the full-screen OCR viewer should
  move into the Document Intelligence pipeline. `DocumentUnderstandingEngine`
  should receive typed detected entities such as amount, date, IBAN, PL bank
  account, email, phone, URL and reference alongside deterministic candidates
  and future model shadow signals.
- Keep the approach conservative: entity evidence can improve primary values,
  support confidence and help the model compare signals, but should not turn a
  weak classification into a confident suggestion. Raw entity values are
  sensitive and must not be logged or exported in diagnostics.
- Logical sequence agreed after sub-agent review:
  OCR Quality Pass -> OCR entities as domain evidence -> Smart Recognition V1
  with shadow model comparison -> PostScan/Detail UX -> Paywall narrative ->
  Signature polish -> QA/release gates.

Smart entity-evidence execution baseline - 2026-05-27:
- Active Notion card remains:
  `Smart P1: podpiac encje OCR do lokalnego UnderstandingEngine`
  (`https://www.notion.so/36d14d57d6ef814a8a0bc5db8d425ad0`).
- OCR entity recognition is no longer viewer-only. `OcrTextEntityReader`
  centralizes layout formatting + entity detection and is used by both
  `DocumentAnalyzer` and `OcrTextViewerDialog`.
- `DocumentCandidateExtractor` accepts detected OCR entities and attaches
  conservative `EvidenceType.ENTITY` evidence without raw values. Entity
  evidence can support candidate analysis but does not create candidate types by
  itself and cannot rescue weak OCR into confident Smart suggestions.
- `DocumentUnderstandingResult` carries detected entities, and the benchmark
  report now separates rule type, entity evidence/alignment, model-shadow signal
  and final decision source.
- PostScanReview and Detail use shared confidence gates:
  low-confidence/non-`DONE` OCR hides Smart suggestions, medium confidence can
  show calm suggestions, and high confidence can auto-prefill for Pro.
- Non-`DONE` document UI models hide stale Smart metadata while preserving
  readable partial OCR text and folder/document state.
- PostScanReview recovery copy now distinguishes full OCR failure from partial
  readable text. Partial text does not unblock Smart suggestions.
- OCR Flow observation now has a sanitized `OcrFlowObserver` trail from worker
  and extraction boundaries: work/status, PDF open/reject, page render,
  preprocess, ML Kit recognition, page failure, extraction done, no-text,
  partial failure, analysis start/done/fail, retry and final failure. The trail
  logs technical metadata only, not OCR text, file paths or document names.
- ML Kit structured text is preserved: `OcrExtractionResult` now carries
  `OcrExtractedTextBlock` / `OcrExtractedTextLine` with page/block/line indices,
  `TextCleaner` converts it into `OcrDocumentText`, and
  `OcrWorkProcessor` passes that structured text into
  `DocumentIntelligenceAnalyzer`.
- `DocumentEntityExtractor` now uses structured layout in issuer/date ranking:
  top-page/top-block lines are preferred, labelled date lines are prioritized,
  and table-like lower blocks are penalized so invoice/housing tables are less
  likely to become issuer/date sources.
- Added three approved synthetic table-heavy fixtures to the benchmark:
  `en_invoice_table_heavy_001`, `de_invoice_table_heavy_001` and
  `pl_housing_table_heavy_001`. They require correct issuer/date/name and
  forbid table rows such as service partners, meter lines, water/fee items and
  table-period dates from leaking into suggested names.
- Current benchmark now covers 32 approved fixtures across PL/DE/EN. The new
  table-heavy cases are intentionally accepted at medium confidence (`>=0.40`)
  because complex table OCR should show as a possible suggestion rather than an
  overconfident auto-prefill.
- Added Rafael's first monitor-scan OCR fixture,
  `pl_deo_monitor_invoice_001`, from a screen-scanned Polish invoice. Rafael
  corrected the expected title direction from weak `Usugowa DEO` toward
  `Faktura Intaxo`; with the current neutral naming policy, the benchmark
  expects `Intaxo Invoice 2015-08-08`. Sensitive numbers are redacted, and the
  fixture forbids noisy OCR/table terms such as `Usugowa DEO`, `PEGASUS`,
  `KONAWA`, hardware/item names, `NIP`, redaction placeholders and the later
  2016 date from leaking into the suggested name. This raised the approved
  benchmark set to 33 fixtures.
- The DEO case exposed a real issuer extraction gap: OCR can read `Intaxo` as
  leading `ntaxo` and then attach noisy `Firma Usugowa DEO ...` details.
  `DocumentEntityExtractor` now normalizes this case to issuer `Intaxo` before
  considering the noisy service-company fragment.
- Added Rafael's second monitor-scan OCR fixture,
  `pl_housing_monitor_bank_false_positive_001`, from a screen-scanned Polish
  apartment-fee notice. The app had treated the document as bank-related because
  OCR included `Konto bankowe`; the benchmark now expects `HOUSING_FEES`,
  receipt category and a name containing `Administracja Domow Mieszkalnych`,
  `Housing Fees` and `2023-02-01`, while forbidding bank/folder terms from
  leaking into the suggestion.
- The housing monitor case added rule evidence for noisy administration/fee
  wording (`administraca domow`, `wymiarze oplat`, `eksploatacja i media`,
  `ogolem oplaty`) and date parsing for OCR-compacted `dd.MMyyyyr` values such
  as `01.022023r`. Known housing issuers are normalized narrowly so synthetic
  `Administracja Domow Miejskich` and noisy real `Administracja Domow
  Mieszkalnych` cases do not collapse into one generic label.
- PostScan Smart hints now prioritize the suggested document name over proposed
  folder text. When both a name and folder are available, the primary action
  applies the name first; folder creation remains secondary. This keeps the
  after-scan review consistent with Detail, where accepting the Smart name was
  already available.
- Added Rafael's third monitor-scan OCR fixture,
  `de_ing_umsatzdetails_monitor_001`, from a German ING transaction details
  PDF. The app had suggested the unchanged PDF-style name; the benchmark now
  expects `ING Umsatzdetails 2020-12-07`, forbids transaction counterparty,
  amount, redaction placeholders and the upload timestamp from leaking into the
  name, and treats `Umsatzdetails` as a bank document title.
- The same ING PDF has no extractable text layer (`pypdf` reads one page with
  zero characters), so OCR/entity QA must rely on the recognized text. The OCR
  can corrupt a second German IBAN as `DEG9 Z001 ...`; `GlobalOcrTextEntityDetector`
  now has a German-specific full IBAN pattern and a narrow OCR-confusion
  fallback (`G/Z/O/I/L/S/B` to digits) that only accepts candidates normalizing
  to a full `DE` IBAN length. This lets the viewer/domain entity layer highlight
  two IBAN-like spans in this ING case without treating arbitrary codes as IBANs.
- Added local OCR QA export tooling so Rafael does not need to screenshot/copy
  OCR text manually. `scripts/export_ocr_qa_from_device.ps1` pulls `scanner_db`
  from a connected debug device via `adb run-as`, and
  `scripts/export_ocr_qa_from_db.py` creates a redacted Markdown/JSON export
  with document file name, OCR status, suggested name, category, Smart analysis
  fields and redacted OCR text. Tested against the connected device; output
  lands under `qa_ocr_exports/<timestamp>/`.
- First exporter-driven scan fixture is approved:
  `en_ing_fatca_crs_monitor_001`. It caught two naming bugs in the noisy ING
  FATCA/CRS scan: a personal `Date of birth` value was leaking into the document
  date/name through the final date fallback, and short OCR fragments from words
  such as `refered` / `for` could be captured as document numbers. Date fallback
  now stays on non-personal OCR lines, reference labels require word boundaries,
  and extracted reference values must contain at least one digit.
- Second exporter-driven scan fixture is approved:
  `pl_big_infomonitor_monitor_001`. Type/name were already good
  (`OFFICIAL_LETTER`, `BIG InfoMonitor`, debt-registry title), but the date was
  using a postal stamp (`2024-07-01`). `DocumentEntityExtractor` now recognizes
  Polish issue-place dates such as `Warszawa, 27 czerwca 2024 r.`, prefers them
  over registry/postal dates, and avoids dropping one-line OCR exports that
  contain both a postal marker and the issue-place date.
- Third exporter-driven scan batch is approved from Rafael's four new scans:
  `pl_zbk_media_settlement_monitor_001`,
  `pl_poczta_polska_authorization_monitor_001`,
  `pl_zkm_payment_notice_monitor_001`, and
  `pl_interrisk_home_insurance_monitor_001`. These guard ZBK housing/media
  settlement naming, degraded Poczta Polska authorization recognition, ZKM
  payment-notice date/reference priority, and InterRisk insurance naming.
- `DocumentTypeClassifier` / `DocumentEntityExtractor` now recognize noisy
  postal authorization OCR such as `PElnonmocnictno pocztowe`; InterRisk policy
  references prefer the real number after `Polisa seria ... nr` instead of the
  label `seria`; date ranking scores multiple dates in one OCR line so payment
  notices prefer `wezwanie ... data`, insurance periods prefer the start date,
  and ZBK table/period dates are penalized.
- QA exporter redaction is cleaned up: IBAN redaction now requires a real IBAN
  shape plus checksum, with a narrow German OCR-confusion fallback aligned with
  the app detector. The exporter also redacts common person/address patterns
  from Rafael's scan QA without using false IBAN matches as accidental privacy
  masking. Covered by `scripts/test_export_ocr_qa_from_db.py`.
- Current benchmark now covers 41 approved fixtures across PL/DE/EN.
- Smart P1 entity-evidence slice is technically closed for now: OCR entities
  are domain evidence, UI viewer/highlights consume shared detection, the
  benchmark reports entity evidence/model-shadow boundaries, and QA export is
  usable for further scan batches. Next product slice should move to
  PostScanReview / Detail UX polish.
- First PostScanReview / Detail UX polish slice is implemented: Smart hint copy
  now presents a calm suggestion with the proposed name as the main value and
  recognized type/folder as secondary context, instead of slash/arrow-style
  evidence strings. Detail uses the same confidence gate as PostScanReview.
  The OCR viewer is now a reading/selection surface only: it keeps subtle
  entity highlights in the text and copy-all, but removes the top entity count
  and entity summary strip.
- Manual phone QA on 2026-05-28 with 7 rapid scans found a separate
  correctness issue: multiple saved documents could share the same
  `thumbnailUri` when default scan names landed in the same minute and Smart
  rename later changed the PDF name. The visible symptom was a correct document
  title/category paired with another document's thumbnail in Home/Detail.
  Fix in PR #4: thumbnail generation now chooses a unique thumbnail file name,
  Smart/manual rename refreshes the stored thumbnail path, and repository reads
  repair existing duplicate thumbnail paths from the correct PDF. Verification:
  targeted `DocumentsRepositoryImplTest`, `compileDebugKotlin`, and
  `git diff --check`.
- The same 7-scan QA batch left naming polish follow-ups, not blockers for the
  thumbnail fix: suggestions such as `ING Tax 2003-05-31 erred`,
  `InterRisk Insurance 2021-08-24 seria`, and mixed-language labels like
  `Invoice` / `Insurance` / `Housing Fees` on Polish documents should be
  addressed in the next Smart naming-policy slice.

Smart benchmark quality gates + dataset expansion - 2026-05-26:
- Expanded the manifest-driven Smart Recognition dataset from 10 to 25 approved
  fixtures. The new cases add PL/DE/EN synthetic and degraded OCR coverage for
  invoices, receipts, tax notices, contracts, insurance, bank statements, notes,
  car/work documents and negative OTHER cases with tempting words such as
  `bank` or `invoice`.
- `DocumentIntelligenceBenchmarkTest` now enforces quality gates in addition to
  per-case assertions: at least 25 fixtures, at least five cases per PL/DE/EN,
  at least three degraded OCR cases, zero visible OTHER false positives and no
  high-confidence failed cases.
- Current benchmark baseline: 25/25 approved fixtures pass; language coverage is
  PL=10, DE=6, EN=9; degraded OCR coverage is 3; OTHER false-visible count is
  0. Medium-confidence cases are reported explicitly for later model
  comparison.
- This remains pre-model work. The default model classifier still emits no
  signal, so the report shows `modelType=none` / `agreement=NO_SIGNAL` until a
  real local model asset exists.

Smart benchmark latency/report polish - 2026-05-26:
- `DocumentIntelligenceBenchmarkTest` now measures Smart pipeline latency per
  fixture from text cleaning through candidate extraction, optional model signal
  and understanding fusion. Fixture classpath I/O is excluded from the timing.
- The report now includes confidence-band counts, model-agreement counts,
  latency min/median/p95/max and per-row latency.
- Quality gates now enforce `p95LatencyMs <= 25.0` in addition to fixture
  coverage, language coverage, degraded OCR coverage, OTHER false-visible
  protection and high-confidence failure protection.
- Current targeted benchmark baseline: 25/25 passing, confidence bands
  LOW=4 / MEDIUM=7 / HIGH=14, model agreement `NO_SIGNAL=25`, and latency
  p95 around 3.85 ms on the local JVM run.

Real OCR fixture pack - insurance/housing/payment/ING - 2026-05-26:
- Added redacted real OCR fixtures from Rafael's manual QA for InterRisk home
  insurance, ZBK Elblag housing/media settlement, ZKM Elblag payment/invoice
  proof and the ING-DiBa foreign-data bank letter. The BIG
  InfoMonitor sample was treated as already covered by the existing debt
  registry fixture.
- Added narrow issuer/rule support for `InterRisk`,
  `Zarzad Budynkow Komunalnych`, `Zarzad Komunikacji Miejskiej` and `ING-DiBa`
  without committing raw names, addresses, PESEL/REGON/NIP, policy numbers or
  bank account numbers. The code keeps a defensive `ING-Di8o` OCR-confusion
  alias, but the fixture/documentation uses the real `ING-DiBa` name.
- Improved date extraction to prefer explicit document-date lines such as
  `data:`, `datum`, `statement date` and `dn`, so housing settlement names can
  use the letter date instead of the first accounting-period date.
- Hardened reference extraction so `KP` / redaction placeholders do not become
  invoice document numbers in suggested names.
- Current targeted Smart benchmark baseline after this pack: 29/29 passing,
  PL=13, DE=7, EN=9, real OCR fixtures=11, confidence bands LOW=4 / MEDIUM=6 /
  HIGH=19, OTHER false-visible count 0 and p95 latency around 3.75 ms.

OCR P0 first guardrails - 2026-05-26:
- Commit `7dbc73c` (`Start OCR P0 quality guardrails`) started the OCR Quality
  Pass with testable guardrails rather than broad behavior changes.
- `OcrManager` delegates render sizing to pure `OcrRenderPolicy`.
  `OcrRenderPolicyTest` covers low-resolution upscaling, normal document target
  sizing and max-pixel memory cap.
- `DocumentsRepositoryImplTest` now covers OCR status/analysis consistency:
  retry/processing/failure states clear stale Smart metadata, partial failure
  can preserve readable text, and atomic success delegates through
  `updateOcrSuccessWithAnalysis(...)`.
- Notion cards updated:
  `OCR P0: lepszy render i preprocessing pod ML Kit` and
  `OCR P0: spójny zapis statusu, analizy i retry`.
- Next OCR P0 steps: add worker-level status/retry tests, consider a small
  `OcrTextExtractor` abstraction for testability, add `getDocumentFlow(id)` and
  move PostScanReview/Detail away from polling, then tune actual preprocessing
  only after measurements/tests are in place.

OCR P0 worker reliability slice - 2026-05-26:
- `OcrWorker` is now a thin WorkManager adapter. The decision logic moved into
  pure `OcrWorkProcessor`, which is unit-testable without real ML Kit,
  `PdfRenderer` or Android WorkManager test dependencies.
- Added `OcrTextExtractor` / `OcrExtractionResult`; `OcrManager` implements the
  extractor interface. Added `DocumentIntelligenceAnalyzer`; `DocumentAnalyzer`
  implements it. Hilt binds both interfaces in `AppModule`.
- `OcrWorkProcessorTest` covers: atomic success with normalized text and
  analysis metadata, blank OCR -> `NO_TEXT`, extraction null -> `FAILED`,
  partial page failure -> `FAILED` with readable text preserved, analyzer
  exception -> `FAILED` with readable text preserved, transient crash -> retry,
  and final crash attempt -> persisted `FAILED`.
- Verification passed: targeted OCR worker/guardrail tests,
  `:app:compileDebugKotlin`, full `:app:testDebugUnitTest`, and
  `git diff --check`.
- Next OCR P0 steps now shift to state observation and UX consistency:
  add `getDocumentFlow(id)` through DAO/repository and move PostScanReview /
  Detail away from polling/reload; after that, tune preprocessing with fixtures.

OCR P0 Flow observation slice - 2026-05-26:
- Added `DocumentsDao.observeById(id)`, `DocumentsRepository.getDocumentFlow(id)`
  and `DocumentsRepositoryImpl.getDocumentFlow(id)` so a single document can be
  observed directly from Room.
- `DocumentDetailViewModel.loadDocument(id)` now starts one document observer
  job per id. The UI state updates when OCR/status/Smart metadata changes,
  instead of relying on screen-level polling.
- Removed `delay(1500)` OCR polling loops from `PostScanReviewRoute` and
  `DocumentDetailRoute`. Retry/save/move/rename paths no longer need explicit
  reload calls; the active flow observer picks up Room updates.
- `DocumentsRepositoryImplTest` covers the new single-document flow contract.
- Verification passed: targeted repository/worker tests,
  `:app:compileDebugKotlin`, full `:app:testDebugUnitTest`, and
  `git diff --check`.
- Next OCR P0 step: tune actual OCR preprocessing/render behavior with fixtures
  and device/manual checks, or add richer partial-failure UX if needed.

OCR P0 preprocessing slice - 2026-05-26:
- Extracted `OcrImagePreprocessor` from `OcrManager` so OCR bitmap cleanup is a
  focused, testable component instead of private manager code.
- OCR preprocessing still stays local and memory-bounded: pages are rendered on
  a white background, then processed row-by-row with grayscale conversion,
  robust histogram tone mapping and conservative contrast. The intent is to
  help ML Kit with gray/low-contrast document photos without introducing a
  second OCR engine or logging raw document text.
- Added `OcrImagePreprocessorTest` for histogram percentile selection, blank /
  nearly-flat page protection and low-contrast gray range mapping.
- Verification so far:
  targeted `:app:testDebugUnitTest --tests "com.rafaelpaula.beamdocs.core.ocr.*"`
  passed. Run compile and full unit tests before committing this slice.

Full app audit decision - 2026-05-24:
- Rafael asked for a full multi-agent app review across security, privacy,
  design, architecture, reliability, product and QA. The operational findings
  were added to the Notion kanban under `Audyt aplikacji 2026-05-24`.
- Release blockers / P0:
  - Replace release-facing `FakePurchaseManager` behavior with real billing.
    Paywall must not call a fake `setProStatus(true)` path in release, and the
    hidden Settings Pro toggle must be debug-only or removed before publishing.
  - Pending/committed document model for scan/import review is implemented:
    scan/import creates a hidden pending row and local file; PostScanReview Save
    commits it to the library and scan quota is counted then; Discard deletes
    the pending row/file.
  - Pending cleanup follow-up is implemented: OCR enqueue/cancel is centralized
    in `OcrScheduler`, discard/delete cancels unique OCR work before file
    deletion, and Home/list startup removes hidden pending drafts older than
    24 hours.
  - Large PDF guard first slice is implemented: `PdfFileManager` validates
    copied PDFs before thumbnail/DB/OCR work, rejects unreadable/empty, >50 MB,
    or >30-page PDFs with localized errors, OCR skips PDFs above the page cap,
    and signing caps page count plus render width to reduce memory pressure.
    Remaining P0/P1 hardening: progress/cancel UX and benchmark fixtures.
  - P3c error-state slice is implemented for document external actions:
    Detail, PostScanReview and list share/open/print paths now show localized
    user-facing errors instead of silently ignoring missing files, missing
    target apps or failed external handoffs.
  - Add memory, page and file-size guards for large PDFs across import, OCR and
    signing. Avoid OOM/battery-drain paths and provide calm recovery states.
- P1 audit backlog:
  - Validate imported PDFs before processing: PDF header/readability, encrypted
    or corrupted files, 0-page files, unknown length and extreme size.
  - Sanitize diagnostics/logging so file names, file paths, OCR text and Smart
    suggestions are not sent through Crashlytics/Timber accidentally.
  - Decide whether Android app sandbox is enough for the privacy promise or
    whether signatures, OCR text, DB and/or PDFs need encrypted-at-rest storage.
  - Add an `OcrScheduler`/use-case boundary instead of letting ViewModels depend
    directly on `OcrWorker`.
  - Make PostScanReview and Detail observe document state as a Flow rather than
    polling/reloading for OCR updates.
  - Move thumbnail self-healing out of `getDocuments()` read paths.
  - Split the largest Compose screens into route/screen/components files:
    Settings, Detail, PostScanReview, Paywall and Sign.
  - Improve action hierarchy and font-scale resilience for PostScanReview and
    Detail, then redesign Signatures to the same visual quality as v3 Detail.
  - Reconcile v3/v5 color tokens into shared theme decisions instead of letting
    each redesigned screen drift with local palettes.
  - Add instrumented smoke tests for scan/import -> review, save/discard, detail,
    sign/paywall gates, folders and OCR recovery.
- P2 audit backlog:
  - Room schema export/migration tests, unified error model, FileProvider scope
    tightening, backup/data-extraction defense-in-depth, dependency/manifest
    release audit, PL/DE font-scale localization QA and explicit recent-document
    ordering on Home.
- Positive security baseline from the audit: current manifest is local-first,
  removes Internet/network permissions, disables cleartext and backup, keeps
  FileProvider non-exported/read-grant only, and signing creates a copy instead
  of overwriting the original.

## Product Direction

BeamDocs should feel like a practical document desk, not a marketing app.
The main experience is the document list and scan flow.

Important UX principle:
- The user scans first, then quickly decides what to do with the scan.
- Long-term document management happens later in detail.

Current intended flow:

```text
Scan -> PostScanReviewScreen -> Preview / Share / Print / Discard / Save
Save -> Documents list -> Detail / Sign / Share / Organize
```

The document detail screen is not the main post-scan decision screen anymore.
It should behave as a maintenance panel.

Home quick actions note:
- Decision from 2026-05-25 UI/UX audit follow-up: do **not** introduce bottom
  navigation for now. Keep BeamDocs as a scanner-first document hub. Folders
  stay contextual inside the Documents/Home model via chips/sections/sheets
  rather than becoming a separate bottom tab. Revisit only if the product model
  intentionally shifts toward a stronger file-manager structure.
- Latest Home direction from 2026-05-24: do not show Import, Folder or Sign in
  the bottom dock. The dock should be a quiet bottom surface with only the
  dominant Scan document CTA.
- PDF import remains discoverable from the Home top navigation and empty-state
  secondary action.
- Folder creation is available from the folder/filter chip flow; Sign stays a
  contextual document action from detail/menu/signature flows.
- Keep the scrollable document list padded for the single bottom scan CTA so
  the last card is never hidden.

Home polish checkpoint - 2026-05-19:
- Empty/start Home was redesigned as a responsive scanner-first screen with a
  larger document illustration, two-tone headline, stronger primary scan CTA,
  secondary PDF import action and no hardcoded one-off palette in the final
  implementation.
- Populated Home now uses a tighter document hub structure: brand/count header,
  compact search row, folder/filter chips, recent documents and a single-action
  bottom scan dock. Header/search/chips spacing should follow the rhythm
  discussed in review: more air above search, modest gap before chips and
  stronger spacing before the recent-documents section.
- The "View all" action for recent documents is only shown when there are more
  than three recent documents.
- Recent document cards should feel lighter and less cramped: subtler PDF
  badge, larger thumbnail, more card padding, separate folder/OCR chips, and
  positive OCR status only on Home. Do not show negative OCR states such as "no
  text found" on the card; reserve that detail for document detail/review.
- The earlier multi-action bottom dock was simplified after Rafael's review:
  keep only the primary Scan CTA there. Import/Folder/Sign are intentionally
  handled by top navigation or contextual surfaces so Home does not feel
  cluttered.
- If the last PDF is deleted, BeamDocs should only return to the first-start
  empty screen when there are no documents and no folders. If folders still
  exist, keep the normal Home workspace with chips/actions visible.

## UI Consistency Rules — UI Norm V3 (current)

All screens and components must use the shared token system defined in
`core/ui/theme/` and `core/ui/components/` instead of local `dp`/`sp` values.

### Design Tokens

- **`BeamRadius`** — `xs`(6) · `sm`(8) · `md`(12) · `lg`(16) · `xl`(20) · `sheet`(24) · `pill`(999)
- **`BeamElevation`** — `none` · `raised`(2) · `floating`(6) · `modal`(8)
- **`BeamSurface`** — `background` · `surface` · `surfaceRaised` · `surfaceFloating` · `surfacePressed` · `borderSubtle` (all via `MaterialTheme.colorScheme`, dark-mode safe)
- **`BeamType`** — `screenTitle` · `sectionTitle` · `cardTitle` · `cardMeta` · `chipLabel` · `buttonLabel` · `caption` (aliases over `MaterialTheme.typography`, scale with Dynamic Type)
- **`BeamSemanticColors`** — `success` · `warning` · `destructive` · `info` · `premium` · `signature` · `ocrProcessing` · `ocrFailed` (use instead of hardcoded `Color(0xFF...)`)
- **`BeamMotion`** — `fast(150ms)` · `standard(250ms)` · `emphasized(300ms)` · `slow(380ms)` · `springSnappy()` · `springSubtle()` · `springCritical()` (use for all animations)
- **`BeamUi`** — spacing `space4`…`space48`, `minTouchTarget(48dp)`, `compactPadding(16)` · `mediumPadding(24)` · `expandedPadding(32)`, `maxContentWidthMedium(720dp)` · `maxContentWidthExpanded(840dp)`, thumbnail sizes, `layoutFor(width)` → `LayoutMetrics`
- **`DensityMode`** — `Compact` (phone) · `Comfortable` (tablet/foldable)

### Shared Components (`core/ui/components/`)

- **`BeamAdaptiveContent`** — wraps all main screen content; centers and limits width via `LayoutMetrics`; provides `metrics.screenPaddingHorizontal` to children. **Required on every new screen.**
- **`BeamSearchBar`** — height 56dp, min touch target, standard search icon + trailing action
- **`BeamFilterChip`** — min 48dp, selected/unselected surface roles
- **`BeamSectionHeader`** — `onSurface` text, optional trailing action, min 48dp when clickable
- **`BeamEmptyState`** — standard empty-state with image, title, body, primary and secondary actions
- **`BeamPrimaryFab`** — animated capsule FAB; `expanded` collapses to icon on scroll; `visible=false` hides during selection mode with spring animation
- **`BeamThumbnail`** — document thumbnail with OCR/signature status overlays

### Dynamic Type Rules

- Never use hardcoded `fontSize = N.sp` in components. Use `BeamType.*` or `MaterialTheme.typography.*`.
- Never override `lineHeight` with hardcoded `sp` values. Let the type scale define it.
- Never use `Color.Black` / `Color.White` for text; use semantic roles (`onPrimary`, `onSurface`, etc.).
- Never use `Color(0xFF...)` for status colors; use `BeamSemanticColors.*`.
- All text in list rows, chips and action buttons must have `maxLines` + `overflow = TextOverflow.Ellipsis`.

### Adaptive Layout Rules

- Screen padding comes from `metrics.screenPaddingHorizontal` (via `BeamAdaptiveContent`), not from `BeamUi.space16`.
- Touch targets: minimum **48dp** for all interactive elements.
- Cards, sheets, inputs use `BeamRadius.*` — never raw `dp` values for shape.
- Avoid `copy(alpha = 0.4f)` on text color; use `onSurfaceVariant` or `onSurface.copy(alpha = 0.75f)` max.

Do not add one-off `dp` values for common layout structure unless the screen has
a clear reason to differ. Exceptions should be deliberate and local to the
specific component, not a new visual pattern by accident.

## Free vs Pro

Free should include:
- 20 scanned pages per month
- up to 3 folders
- manual document name
- manual folder assignment
- PDF import as a normal local document
- marking a document as requiring a signature
- local PDF storage
- basic OCR/status visibility

Pro should include:
- unlimited scanned pages
- multi-page PDFs
- unlimited folders
- local PDF signatures, including imported PDFs
- Smart Organization
- smart names
- smart categories
- smart folder suggestions
- preferred folder memory
- search and advanced sorting
- local PDF signatures

Paywall should clearly explain more than just "1 page vs unlimited pages".
It currently compares Free and Pro with multiple feature bullets.

## Current Important Screens

### Documents List

The list is the main home surface.

Current expectations:
- search bar at top
- folder chips below search
- main add/FAB opens a source choice rather than starting scanner immediately
- source choices are paper scan and PDF import
- documents requiring signature are visible in the list and filterable as a task
- "Documents" header plus filter/sort icon stays fixed while the document cards scroll
- only document cards scroll
- folder chips need enough spacing below the "Folders/Ordner" title
- document cards show name, date/time, page count, folder and OCR state

Known recent UX decision:
- default generated document names should not include date/time
- date/time is already shown as metadata below the title
- default visible name is now `Document`
- file uniqueness is handled by suffixes like `Document (1).pdf`
- visible document names should be human-friendly: underscores in stored file names should be shown as spaces in UI
- new Smart Names should use spaces between parts, not underscores

### PostScanReviewScreen

This is the screen after a successful scan.

It should stay lightweight:
- document preview
- OCR status
- rename field
- folder assignment
- optional "requires signature" toggle
- "sign now" / "save and sign later" only when signature is required
- save button
- Pro Smart Organization card

It should not contain heavy maintenance actions:
- no delete as a primary action
- no open PDF as primary action
- no share as primary action
- no full OCR text as main block

Recent scan-flow decision:
- do not show a separate rename popup immediately after scanning
- the user edits the document name/folder in the post-scan review screen
- after saving, a `PostSaveActionSheet` appears to offer "Open" or "Sign now" as the next step, instead of navigating away immediately

### Document Detail

Detail is now a maintenance panel.

It should include:
- document name
- preview
- date/page count
- category
- folder
- compact OCR status only; do not show the full OCR text block here by default
- actions: open, share, rename, delete
- Smart card only as a second chance if a suggestion still exists

Recent detail UX decisions:
- top app bar should not repeat the document name; keep the back button and show the actual name in the content heading
- PDF preview should be relatively large
- do not show `Sign document` on already signed copies
- action hierarchy should stay context-first: sign required documents show `Sign document` as the primary action; other documents show `Open PDF` as primary
- secondary actions such as share and rename should be visually quieter
- delete should stay visually separated as a destructive action with confirmation

### Settings

Settings should feel like a quiet productivity settings surface, not a legacy preference list.

Current expectations:
- theme selection uses a Material 3 bottom sheet with preview cards for System / Light / Dark
- language selection uses a scrollable bottom sheet, not a long AlertDialog
- settings rows use clear touch targets, icon surfaces, and stronger text hierarchy
- language changes must continue using stable language tags and Android app locales
- do not tie app behavior to localized labels
- the "My Signature" / "Mój podpis" section lets Pro users preview, replace and delete the saved local signature
- Free users can see the signature management section, but add/replace routes to the PDF signatures paywall

Recent settings UX decisions:
- long lists such as language selection should be sheet-based and scrollable on smaller phones
- German UI is an important manual QA target because labels are longer

### PDF Signatures

PDF signatures are a Pro-only feature.

Intended behavior:
- Free users can see the entry point but should be sent to the paywall
- Pro users can add one default signature locally, then reuse it across documents
- no finger drawing on screen
- signature input sources: ML Kit document scanner or gallery image
- signature image is saved locally in app private storage as a processed PNG
- the saved signature is observable through `SignatureRepository.savedSignatureFlow` so Settings and signing UI stay in sync after save/delete
- Settings includes a "My Signature" management section with preview, replace and delete confirmation
- preprocessing should remove paper/background while preserving ink color, including blue ink
- the UI should clearly say when a saved local signature is loaded, so users know they do not need to scan/select it every time
- users can rescan/change the saved signature
- while positioning the signature, show temporary corner guides around the signature bounds; these guides must never be written into the saved PDF
- users can drag and resize the signature, then save a signed copy
- bottom actions in signing flow should be `Cancel` / `Save signed copy`
- saving should create a new signed copy, never overwrite the original
- signing UI should explicitly say the original remains unchanged and BeamDocs creates a signed copy
- signed copies are recognized in UI by filename suffixes such as `- signed`, `- podpisane`, `- signiert`
- signed copies should not show the `Sign document` action again

OCR field detection:
- when signing, BeamDocs should try to find likely signature fields with OCR keywords such as `signature`, `signed by`, `podpis`, `data i podpis`, `unterschrift`
- OCR suggestion is a convenience only; manual drag/resize must always remain available

Important current technical limitation:
- the MVP signs by rendering pages to bitmaps and writing a new PDF, so output is effectively flattened
- this is acceptable for scanned documents, but PdfBox-Android may be worth revisiting later if preserving original PDF text/layers becomes important

## Smart Organization

Smart Organization should classify documents into stable category keys, not localized labels.

Known category keys:
- invoice
- receipt
- contract
- tax
- note
- other

Important rule:
- folder preferences must be based on stable category + folder ID, not translated folder names.
- changing app language must not create duplicate category folders.

Example bug already fixed:
- User scanned receipts in Polish and assigned them to `Rachunki`.
- After switching app language to German, Smart suggested/created `Rechnungen`.
- Fix: record manual post-scan folder choices as category preferences immediately, and match known folder aliases across languages before creating a new folder.

Folder aliases currently considered:
- invoice: Invoices, Rechnungen, Faktury, Rachunki
- receipt: Receipts, Belege, Rachunki, Paragony
- contract: Contracts, Verträge, Umowy
- tax: Taxes, Steuern, Podatki
- note: Notes, Notizen, Notatki
- other: Other, Sonstiges, Inne

## Localization

The app currently has strings for:
- English default
- Polish
- German
- Spanish
- French
- Italian
- Dutch
- Portuguese

Important:
- The user may test in German, but project discussion with Codex should continue in Polish unless explicitly changed.
- Avoid tying data model behavior to translated UI strings.
- Keep all locale files key-complete against `app/src/main/res/values/strings.xml`.
- Android string resources are sensitive to plain apostrophes in some locales; prefer typographic apostrophes like `’` in translated strings when possible.

## Recent Technical Changes

Recent work included:
- added `PostScanReviewScreen`
- changed scan success navigation to post-scan review
- removed the old Pro rename-before-save popup after scanning
- changed normal document tap to normal detail
- removed date/time from generated default document name
- made detail more maintenance-oriented
- removed full OCR text from detail and kept compact OCR status
- fixed duplicated folder issue after language changes
- made documents header/filter fixed while list scrolls
- increased spacing between folder title and chips
- expanded paywall Free vs Pro comparison
- added Pro-only local PDF signatures flow
- added local signature repository and PDF signing screen
- added signature preprocessing with background removal, EXIF orientation handling, image downsampling and ink color preservation
- added temporary signature corner guides in the signing UI
- added signed-copy detection to hide repeated signing actions
- changed Smart Name generation/display to use spaces instead of underscores
- added `DisplayNameFormatter` for user-friendly visible document names
- completed missing translations across all locale files
- removed NavGraph debug logging
- removed hardcoded German and Polish strings from ViewModels, replacing them with typed `@StringRes` events mapped in the UI
- removed domain-layer dependency on `Locale.getDefault()`, introducing `CategoryLabelMapper` in the UI layer for localized category display
- cleaned up duplicate sort orders and dead code (`Quad`/`Quint`) in `DocumentsViewModel`
- refactored `DocumentsScreen.kt` by extracting large components (`SelectionTopAppBar`, `SortDialog`, `FolderOptionsBottomSheet`, `RenameFolderDialog`, `MoveToFolderDialog`, `DeleteFolderConfirmDialog`, `DeleteConfirmDialog`) into a new `components` subpackage
- changed the main add workflow to `Add document -> Scan paper document / Import PDF`
- added PDF import from the Android file picker into BeamDocs local storage
- changed Free scanning from 1 page per scan to 20 scanned pages per month
- added monthly scanned-page quota tracking and visible remaining-page copy
- added document metadata for `requiresSignature`, `signatureSourceDocumentId`, and `sourceType`
- added "requires signature" review flow with `Sign now` and `Save and sign later`
- added list/detail "To sign" status behavior so signature actions are task-specific instead of shown as primary actions on every PDF
- completed first core-flow design upgrade from the UI modernization audit
- changed document list sort from AlertDialog to a Material 3 bottom sheet
- changed main list FAB to an extended primary action and kept add-source choices in a sheet
- simplified document cards so title, metadata and status chips have clearer hierarchy
- moved list-card delete and multi-select delete behind confirmation instead of immediate deletion
- made document detail action hierarchy context-aware: sign-needed documents prioritize signing; other documents prioritize opening the PDF
- added more explanatory OCR status body copy for the detail screen across locale files
- simplified scan action labels from "Scan paper document" / "Skanuj dokument papierowy" / "Papierdokument scannen" to "Scan document" / "Skanuj dokument" / "Dokument scannen"
- modernized Settings theme and language selection with bottom sheets
- added theme preview cards and a scrollable language selector sheet
- visually refreshed Settings rows with larger touch targets and icon surfaces
- implemented comprehensive document signature workflow
- added red signature status badge to document thumbnails in the list
- added context-aware signature actions ("Sign now", "Mark to sign") to document list and detail menus
- created `PostSaveActionSheet` to provide immediate next actions (Open / Sign now) after scanning or applying smart suggestions
- added "Scan to Sign" entry point in the main FAB, allowing documents to be born with "To Sign" status
- implemented post-signature cleanup: original document signature status is automatically reset after a signed copy is saved
- updated `ScanViewModel` to support `requiresSignature` parameter throughout the scanning flow
- updated `PostScanReviewScreen` to handle `SmartSuggestionApplied` and `PostScanReviewSaved` by showing the new action sheet instead of immediate navigation
- added `DocumentSearchMatcher` for normalized, diacritic-tolerant document search across display name, suggested name, folder, localized category and Pro OCR text
- added `DocumentSearchMatcherTest` and fixed Polish `ł/Ł` normalization so searches like `lodz` can match `Łódź`
- added a Pro OCR search hint when Free users search and only OCR text would have made the result discoverable
- added `StringResourceProvider` and Hilt binding for localized strings outside Compose-only call sites
- removed newly introduced hardcoded UI/ViewModel strings from the search and signature flows
- completed new signature/search/post-save strings across English, Polish, German, Spanish, French, Italian, Dutch and Portuguese
- fixed Free bypass from the document-list `Sign now` action by routing non-Pro users to the paywall
- changed the post-scan "requires signature" toggle so it only updates local review state until the user saves
- verified XML string files parse correctly and all locale files are key-complete against default `values/strings.xml`
- replaced stringly-typed scan errors with typed `ScanError` and shared UI mapping helpers (`toMessageRes`, `toActionRes`, `toPaywallSource`)
- removed `fallbackToDestructiveMigration()` from Room setup in `AppModule` to avoid silent destructive resets
- split route wiring from list UI by extracting `DocumentsRoute.kt` from `DocumentsScreen.kt`
- centralized Free/Pro policy usage in `FeatureManager` across list/detail/scan flows
- added centralized paywall source keys in `PaywallSource.kt` and removed repeated hardcoded source strings
- implemented Home quick filters (`To sign`, `Unfiled`, `Recent`, `This month`, `Receipts`, `Invoices`) with stable-key filtering in `DocumentsViewModel`
- added `QuickFilter` model and `QuickFilterTest` for filter behavior coverage
- improved filtered empty-state reset flow to clear both views and quick filters
- switched multi-select move flow from dialog to Material 3 bottom sheet in `MoveToFolderDialog`
- implemented the bottom sticky bulk action bar (`BulkActionBar`) with Move / Share / Mark-to-sign / Delete, slimmed `SelectionTopAppBar` down to count + clear, and added `ShareManager.buildBulkShareIntent` for `ACTION_SEND_MULTIPLE` flows
- Mark-to-sign in bulk mode goes through `FeatureManager.canUsePdfSignatures()` and routes free users to the PDF_SIGNATURE paywall instead of silently failing
- updated PostScanReview 2.0 with source-aware title (`Review PDF` for imports) and automatic smart prefill with inline undo
- finished Detail 2.0 polish by adding OCR copy action and a stronger signed/to-sign status badge near metadata
- improved signature source panel with explicit "Use saved signature" action and state handling
- added contextual paywall hint chip in `PaywallScreen` based on `PaywallSource`
- completed new locale keys across EN, PL, DE, ES, FR, IT, NL, PT for quick filters, post-scan PDF title, smart prefill, OCR copy, saved signature CTA, and paywall context copy
- added regression-oriented tests for `FeatureManager` policy behavior and `ScanError` mapping
- removed remaining hardcoded Polish strings from `DocumentDetailViewModel` by converting `DocumentDetailEvent.ShowError` to carry `@StringRes` ids; new error strings `error_share_no_app`, `error_apply_suggestion_failed`, `error_save_changes_failed`, `error_move_failed` added for all locales
- added accessibility string resources `cd_paywall_close` and `cd_search_clear` and replaced the hardcoded `"Close"` content description in `PaywallScreen`
- refactored `PostScanReviewScreen.kt` by extracting UI components (`PreviewBox`, `SaveActions`, `OcrStatusPill`, `InlineOcrRetry`, `FolderRowSelector`, `FolderPickerSheet`, `SmartHintRow`, `SignatureCompactRow`) into a new `documents.ui.postscan.components` subpackage
- moved `CreateFolderDialog.kt` from `documents.ui.list.components` to a new shared `documents.ui.components` package to break the `postscan -> list` dependency
- marked all newly extracted UI components as `internal` to maintain strict package visibility
- updated `DocumentsScreen.kt` and `HomeDashboardContent.kt` imports to point to the new shared `CreateFolderDialog` location
- implemented **Design Consistency Sweep v2** to standardize UI tokens across the app:
  - screen horizontal padding unified to `BeamUi.screenPaddingHorizontal` (16dp) in `PostScanReview`, `Home`, `Settings`, and `SignDocument` screens
  - section spacing unified to `BeamUi.sectionSpacing` (24dp) in `PostScanReview` and `DetailContent`
  - button heights unified to `BeamUi.buttonHeight` (52dp) and radii to `BeamUi.buttonRadius` (14dp)
  - search bar unified to `BeamUi.inputHeight` (56dp) and `BeamUi.pillRadius` (18dp)
  - card radii unified to `BeamUi.cardRadius` (18dp) in `PreviewBox`, `Paywall`, and list components
  - sheet top radii unified to `BeamUi.sheetTopRadius` (24dp) in `FolderPickerSheet`
- completed Quick Filters UI integration:
  - `ViewSelectorSheet` now exposes 7 standard views: All, Unsorted, To sign,
    Recent, This month, Receipts, Invoices
  - `HomeViewCounts` now includes `recent`, `thisMonth`, and `invoices`
  - counts use the same `applyQuickFilter` logic as actual filtering with one
    shared `nowMillis`
  - filtered empty states now include Recent / This month / Invoices
  - new localized strings added across EN, PL, DE, ES, FR, IT, NL, PT
- normalized remaining mojibake in Portuguese, Italian and Dutch locale files
  (`values-pt`, `values-it`, `values-nl`) after the earlier French encoding fix;
  typographic apostrophes are used in resource text to keep aapt happy
- implemented OCR recovery v2 in post-scan review with a richer recovery card
  for `NO_TEXT` / `FAILED`, retry OCR and continue-manually actions, and copy
  that does not pretend blur/crop detection exists when there is no data
- added `AGENTS.md` working rules for `BeamUi` consistency, Compose file
  structure and discussing larger product blocks before implementation
- added Settings "My Signature" management:
  - `SignatureRepository.savedSignatureFlow` keeps Settings/signing UI in sync
  - Pro users can preview, replace and delete the saved local signature
  - add/replace uses scan or gallery without creating a document
  - delete has confirmation and save failures show a Settings snackbar
  - Free users are routed to `PaywallSource.PDF_SIGNATURE` for add/replace
- added signing trust copy that clearly says the original remains unchanged and
  BeamDocs creates a signed copy
- extracted Settings signature UI into `settings.ui.components`
- completed new signature-management strings across EN, PL, DE, ES, FR, IT, NL
  and PT, including `cd_signature_preview`
- verified all structural, OCR recovery and signature-management changes with
  `:app:compileDebugKotlin`
- implemented **UI Norm V3** — complete design system overhaul:
  - `BeamSurface`, `BeamRadius`, `BeamType`, `BeamElevation`, `BeamSemanticColors` tokens in `core/ui/theme/`
  - `DensityMode` (`Compact` / `Comfortable`) tied to `LayoutMetrics`
  - `BeamUi.layoutFor(width)` returns adaptive `LayoutMetrics` for spacing, padding, max-width and thumbnail size
  - new `BeamMotion` token file: `fast`/`standard`/`emphasized`/`slow` tweens + `springSnappy`/`springSubtle`/`springCritical` presets
  - `BeamThumbnail` with OCR/signature status overlays
  - shared components: `BeamAdaptiveContent`, `BeamSearchBar`, `BeamFilterChip`, `BeamSectionHeader`, `BeamEmptyState`, `BeamPrimaryFab`
  - all main screens wrapped in `BeamAdaptiveContent`: `HomeDashboardContent`, `PostScanReviewScreen`, `DetailContent`, `SettingsScreen`, `SettingsPrivacyScreen`, `SignDocumentScreen`
  - `BeamPrimaryFab` fully animated: spring collapse/expand on scroll, scale+fade on `visible=false` during selection mode
  - state transition changed from `Crossfade` to `AnimatedContent` with M3 emphasized easing
  - `animateItem(fadeInSpec, placementSpec)` on folder rows for staggered list animation
  - press-scale micro-interaction (`0.97f` spring) on `HomeFolderRow`
  - `AnimatedVisibility` fade+slide for `HomeEmptyState` on first composition
  - `AnimatedVisibility` expand/shrink for summary subtitle in `HomeTopBar`
  - Dynamic Type QA audit: removed all hardcoded `fontSize = N.sp`, `lineHeight = N.sp`, `Color(0xFF...)` in `HomeEmptyState`, `DetailOcrSection`, `DocumentsScreen` status chips and `PaywallScreen`; replaced with `BeamType.*`, `MaterialTheme.typography.*` and `BeamSemanticColors.*`
- latest verification 2026-05-17:
  - `:app:compileDebugKotlin` → `BUILD SUCCESSFUL`
  - `:app:testDebugUnitTest` → `BUILD SUCCESSFUL` (all tests pass)

Important files:
- `app/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/DocumentsScreen.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/DocumentSearchMatcher.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/PostScanReviewScreen.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/PostSaveActionSheet.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentDetailScreen.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentDetailUiModel.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentDetailViewModel.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/documents/domain/classifier/DocumentClassifier.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/core/file/DisplayNameFormatter.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/paywall/ui/PaywallScreen.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/core/navigation/NavGraph.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/core/navigation/Routes.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/core/common/Constants.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/core/common/StringResourceProvider.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/core/common/StringResourceProviderImpl.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/scanner/ui/ScanViewModel.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/scanner/ui/ScanUiState.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/signatures/data/SignatureRepository.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/signatures/data/PdfSigningRepository.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SignDocumentScreen.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SignDocumentViewModel.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/settings/ui/SettingsScreen.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/settings/ui/SettingsViewModel.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/settings/ui/components/MySignatureSection.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/settings/ui/components/SignatureDialogs.kt`
- `app/src/main/res/values/strings.xml`
- `app/src/main/res/values-pl/strings.xml`
- `app/src/main/res/values-de/strings.xml`
- `app/src/main/res/values-es/strings.xml`
- `app/src/main/res/values-fr/strings.xml`
- `app/src/main/res/values-it/strings.xml`
- `app/src/main/res/values-nl/strings.xml`
- `app/src/main/res/values-pt/strings.xml`

## GitHub Sync Notes

As of 2026-05-25:
- branch: `feat/bulk-action-bar`
- latest pushed commit: `925361e Handle document action failures`
- remote branch `origin/feat/bulk-action-bar` is synced with local `HEAD` as of that commit
- active PR: https://github.com/sagrael1974/BeamDocs/pull/3
- PR title: `[codex] Improve scan review reliability and document errors`
- `gh` CLI is available and authenticated locally
- local QA artifacts such as `qa-home.png`, `qa-settings.xml`, etc. are test screenshots/UI dumps and should not be committed unless explicitly requested
- `.idea/misc.xml` was left uncommitted and should be treated as unrelated local IDE state unless the user asks otherwise
- untracked helper scripts such as `replace_*.py` and `update_strings.py` are local scratch files unless the user explicitly asks to keep them

Recent verification:
- `.\gradlew.bat :app:compileDebugKotlin --console=plain` passed after OCR/pending/PDF guard/P3c action-failure changes
- `.\gradlew.bat :app:testDebugUnitTest --console=plain` passed after OCR/pending/PDF guard/P3c action-failure changes
- `git diff --check` passed after the P3c action-failure slice
- `.\gradlew.bat --no-daemon --max-workers=1 :app:compileDebugKotlin --console=plain --stacktrace` passed
- `DocumentSearchMatcherTest` report showed 7 tests, 0 failures, 100% success
- full `:app:testDebugUnitTest` timed out in the local environment, but the previously failing search matcher test passed when run in isolation
- `git diff --check` passed after whitespace cleanup
- all string XML files parsed successfully and locale key-completeness check passed
- `.\gradlew.bat :app:compileDebugKotlin --console=plain` passed after Home/Review/Detail/Signature/Paywall plan implementation
- `.\gradlew.bat :app:testDebugUnitTest --console=plain` passed after adding `QuickFilterTest`, `FeatureManagerTest`, and `ScanErrorTest`
- `.\gradlew.bat :app:compileDebugKotlin --console=plain` passed after UI Norm V3 full implementation (2026-05-17)
- `.\gradlew.bat :app:testDebugUnitTest --console=plain` passed after UI Norm V3 (2026-05-17) — all tests pass

## Verification Commands

Use these after meaningful code changes:

```powershell
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"; $env:ANDROID_SDK_ROOT=$env:ANDROID_HOME; .\gradlew.bat :app:compileDebugKotlin --console=plain
```

```powershell
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"; $env:ANDROID_SDK_ROOT=$env:ANDROID_HOME; .\gradlew.bat :app:testDebugUnitTest --console=plain
```

## Open Product Notes

## Home / Folder IA Update - 2026-05-12

Today’s home-screen direction moved away from folder-heavy chips and dashboard-like
tiles toward a calmer document-manager layout.

Implemented today:
- Home no longer shows every custom folder as a chip on the first screen.
- Full folder access moved behind an `All folders` / `Alle Ordner` entry.
- Search is no longer a persistent field under the app bar.
  - Default home shows only a search icon in the top app bar.
  - Tapping search opens an expandable search top bar with focus.
  - Closing search clears the query and returns to the calm home state.
- Multi-select actions no longer use a heavy fixed bottom bar.
  - Selection now opens a Material-style bottom sheet with Move / Share / Mark to sign / Delete.
  - Delete stays visually separated and destructive.
- A temporary 2x2 `Views/Ansichten` card grid was implemented as an intermediate visual pass,
  with counts for All / Unfiled / To sign / Receipts.
  - This improved polish, but the agreed next direction is to replace it with a single view selector.

Agreed next home IA:
- The document list should be the hero, not a dashboard of filters.
- Use one view selector instead of four large cards.
- Show the document count near the selected view/header.
- Use a bottom sheet on mobile for view/folder selection.
- Keep quick visible access only for views that require action, such as `To sign`, when relevant.
- Do not show large tiles with zero counts.
- Do not spend the first screen on filters.
- Do not create fake symmetry by showing two folders/views just to fill a grid.

Planned home structure:
```text
Top app bar: BeamDocs PRO | Search | Settings

Documents
1 document

[All documents v] [Date (Newest) v]

Document list

FAB: Scan document
```

View selector sheet should separate concepts clearly:
- System views: All documents, Unfiled, To sign
- Categories/tags: Receipts (and later Invoices/Contracts/Taxes if useful)
- Real folders: user-created folders by stable `folderId`
- New folder action, where allowed by Free/Pro policy

Folder architecture findings:
- Data model is mostly sound:
  - documents store stable `folderId`
  - folders have stable IDs and names
  - deleting a folder detaches documents (`folderId = null`) and clears folder preferences
  - folder preferences are recorded by stable category + folder ID
- Smart suggestion flow still passes a proposed folder name, but `ensureFolder()` first checks existing
  folders by exact name and category aliases across languages before creating one.
- Manual move/save records category folder preferences, so Smart can learn user choices.

Folder follow-up fixes before/with the selector:
- Add an explicit case-insensitive duplicate guard in `createFolder()` and `renameFolder()`,
  independent of SQLite collation, to protect fresh installs and user-entered casing variants.
- Add `New folder` support to PostScanReview folder selection, not only bulk move.
- Keep folder behavior based on IDs and category keys, never localized labels.

Design-system baseline — **UI Norm V3** (supersedes old token list, codified in `core/ui/theme/`):
- Use `BeamAdaptiveContent` on every main screen (centers + limits width on tablets/foldables).
- Screen padding: `metrics.screenPaddingHorizontal` from `LayoutMetrics` (16dp compact / 24dp medium / 32dp expanded).
- Section spacing: `metrics.sectionSpacing` (24dp compact, 32dp expanded).
- Touch targets: at least 48dp (`BeamUi.minTouchTarget`).
- Cards: `BeamRadius.lg` (16dp) or `BeamRadius.xl` (20dp) for hero cards.
- Sheets: `BeamRadius.sheet` (24dp).
- FAB: `BeamPrimaryFab` with spring collapse/expand on scroll and animated hide during selection.
- Animations: always use `BeamMotion.*` presets — never hardcode `tween(300)` or similar.
- Surface colors: always `BeamSurface.*` — never `Color(0xFF...)` for surface/background.
- Status colors: always `BeamSemanticColors.*` — never `Color(0xFF4CAF50)` etc.
- Text: always `BeamType.*` or `MaterialTheme.typography.*` — never `fontSize = N.sp`.
- Primary color: use sparingly for primary action, active selector, meaningful status only.

## Deep Research Roadmap - Current Working Queue

Added 2026-05-10 after reviewing the prior deep-research notes. The raw
research artifact is no longer a canonical repo document; keep the actionable
conclusions here and in `BeamDocs_Roadmap.md`.

Strategic positioning:
- BeamDocs should not become a smaller Adobe Scan or a broad PDF suite.
- Position it as a private Android document desk: scan, organize, find and sign PDFs locally.
- Core promise should emphasize: no account, no forced cloud, local OCR/organization, local signing, calm productivity UX.
- Pro should sell time savings and trust, not just unlocked feature count.

Immediate stabilization:
1. Unblock Android verification.
   - `:app:compileDebugKotlin` has recently timed out without compiler errors.
   - Before committing further product work, retry compile and inspect any Gradle/environment issue if it continues.
   - Keep stopping leftover Gradle/Java processes after timeouts.
2. Keep local scratch state out of product commits unless explicitly requested.
   - Treat `.idea/misc.xml`, `qa-*.png/xml`, `replace_*.py`, `update_strings.py`, and downloaded research files as local scratch unless the user asks to keep them.

Current completed/in-progress from this roadmap:
- OCR recovery v1 is implemented: `NO_TEXT`, retry OCR, rescan/continue manually in post-scan, better OCR states.
- Document Detail 2.0 pass started: clearer sections, collapsed OCR text, move-to-folder from detail, localized folder move strings.
- Folder dialog localization cleanup started: list move-to-folder dialog no longer uses hardcoded German strings.

Recommended next execution order:

1. Home information architecture quick win
   - Rename the home chip section from `Folders/Ordner/Foldery` to a concept closer to `Views/Ansichten/Widoki`.
   - Reason: `All`, `Unfiled`, and `To sign` are system views/status filters, not folders.
   - Make current sort state visible, e.g. a `Newest` chip/label near the sort control.
   - Reduce duplicated/competing status/category/folder chips on document cards.
   - Improve empty states: no documents, no search results, filtered-out results, and reset-filter affordance.

2. Search quick filters
   - Add fast filters on the home/list surface:
     - To sign
     - Unfiled
     - Recent
     - This month
     - Receipts
     - Invoices
     - later: Contracts, Taxes
   - Keep filter logic based on stable keys/statuses, never localized labels.
   - Free should support basic title/search usability; Pro can keep OCR full-text/search snippets as stronger value.

3. PostScanReviewScreen 2.0
   - Reduce decision density after scanning.
   - For imported PDFs, use copy like `Review PDF`, not `Review scan`.
   - Smart suggestions should prefill name/folder fields when confidence is good.
   - Replace the heavy `Apply / Ignore` pattern where possible with a small line such as `Automatically suggested - Undo`.
   - If the user entered via `Scan to Sign`, prefill or de-emphasize the signature toggle.
   - Smart names should stay short and human: entity + type + date, not raw OCR-like fragments.

4. Paywall rewrite
   - Reframe Pro around time savings and local trust:
     - unlimited pages and multi-page PDFs
     - Smart Name / Category / Folder
     - OCR search
     - local PDF signing
     - saved local signature
     - one-time purchase / no subscription if this remains the pricing model
   - Add contextual paywalls:
     - Signature intent: `Ready to sign? Unlock local PDF signing.`
     - Smart/OCR intent: `Less typing. Faster finding.`
     - Scan limit: `Keep scanning without monthly limits.`

5. Finish Document Detail 2.0
   - Convert signed status into a badge/banner, never a CTA-looking button.
   - For signed copies, primary CTA should clearly open the signed PDF.
   - Add Smart micro-actions where useful:
     - Apply name
     - Move to suggested folder
     - Confirm category
   - Add copy action for OCR text if practical.
   - Keep delete visually separated and protected.

6. Folder architecture v2
   - Separate these concepts in both UI and model behavior:
     - System views: All, To sign, Unfiled
     - Folders: user-defined storage/organization buckets
     - Categories/tags: invoice, receipt, contract, tax, note, other
   - Short term:
     - home shows only a small set of recent folders plus `All folders`
     - unify folder picker between list, detail and post-scan
   - Long term:
     - add a real folder browser
     - consider safe cleanup for empty legacy duplicate folders created before the language-folder fix

7. Signature flow polish
   - Improve signature source picker:
     - saved signature
     - scan
     - gallery/photo
   - Make `Saved local signature loaded` very visible.
   - Add signature management in Settings.
   - Improve drag/resize handles and placement affordances.
   - Consider optional date text/stamp.
   - After signing, clarify the relationship between original and signed copy.
   - Longer term: group original/signed versions to avoid list clutter.

8. Settings trust layer
   - Add a `Security & Data` style section.
   - Include:
     - manage saved signature
     - local export
     - restore/import backup
     - storage usage
     - purchase restore / premium info
     - clearer diagnostics/privacy explanation
   - Later: app lock / biometrics.

9. Scan quality pipeline
   - Biggest long-term competitiveness lever.
   - Investigate:
     - better perspective/crop/contrast pipeline
     - blur/glare warning
     - retake a single page
     - better default document filter
     - OCR quality tests in poor lighting
     - limits of ML Kit scanner vs app-side postprocessing

10. Free vs Pro tuning
   - Do not simply give everything away; make the first value moment more generous.
   - Options to evaluate:
     - starter boost such as 50 pages for first 30 days
     - title search in Free, OCR full-text/snippets in Pro
     - raise folder limit from 3 to 5, or keep 3 custom folders plus unlimited system views
     - one free signing sample or an interactive signing preview
     - Smart Organization preview in Free, full automation in Pro

11. Store / ASO / launch narrative
   - Use the core claim: private PDF scanner for everyday documents.
   - Short description direction:
     - Scan, organize, find and sign PDFs locally on Android. No account. No forced cloud.
   - Screenshot headline order:
     - Scan documents in seconds
     - Everything stays on your device
     - Organize receipts and contracts locally
     - Find documents with OCR
     - Sign PDFs without another app
     - Pro saves time without a subscription
   - Keywords direction:
     - private PDF scanner
     - local document scanner
     - no cloud scanner
     - sign PDF locally
     - Microsoft Lens alternative
     - receipt scanner private
     - document organizer local

Modernization audit status:
- completed: first core-flow hierarchy pass on home/list, list cards and add-source flow
- completed: sort moved from dialog to Material 3 bottom sheet
- completed: Settings theme/language selection modernized with bottom sheets and preview cards
- completed: delete from list and multi-select now has confirmation/undo-style protection instead of immediate destructive removal
- completed: document detail action hierarchy is more context-aware: sign-needed documents prioritize signing, normal documents prioritize opening
- completed: post-scan review is the main scan decision screen and now ends with a lightweight `PostSaveActionSheet`
- completed: To Sign status is visible in list/detail and Scan to Sign can create documents already marked for signature
- completed: search now covers names, folders, localized category labels and Pro OCR text through stable matching rather than localized model behavior
- completed: new UI/search/signature text is localized across all supported app languages

Modernization audit follow-up queue to be "clean" with `UI-Audit und Modernisierungsstrategie`:

1. OCR recovery flow
   - Make failed/empty OCR states more actionable with clear next steps: retry OCR, rescan, continue manually.
   - Replace generic OCR failure copy with user-facing reasons where possible: text too blurry, no document-like content, language uncertain, crop/bounds likely wrong.
   - Add recovery actions in post-scan review and detail, with localized strings.
   - Keep basic Free visibility, but reserve richer OCR search/automation for Pro where product rules require it.

2. Document Detail 2.0
   - Turn detail into a clearer maintenance panel with a stronger "next best action".
   - Consider segmented sections: Preview, Text, Info.
   - Keep full OCR text out of the default view; show it in a Text tab or expandable section.
   - Move share/rename/move into quieter secondary actions or overflow.
   - Keep delete visually separated and protected with confirmation and/or undo.
   - Convert heavy Smart cards into quick micro-actions where practical: apply name, apply folder, confirm type.

3. Search and organization
   - Continue expanding search ergonomics: OCR text, categories, suggestions and recent queries.
   - Consider tags, saved filters or richer retrieval after the core search experience is stable.
   - Consider quick filters for To sign, Unfiled, recent/monthly documents and common categories.
   - Keep all organization logic based on stable IDs/keys, never localized labels.

4. Signature flow modernization
   - Add a richer signature source choice: saved signature, draw, scan, photo.
   - Consider initials, date and simple text annotations.
   - Improve placement controls: clearer resize/drag handles, optional rotate, better edit affordances.
   - Keep saved local signature reuse prominent so users know they do not need to scan/select every time.
   - Preserve the rule that guides/handles are temporary UI only and never written into the PDF.

5. Material 3 system polish and accessibility
   - Review color roles and surface-container usage across home, detail, post-scan, paywall and signing.
   - Consider dynamic color as an option after the current visual system settles.
   - Check text contrast for secondary labels and disabled states.
   - Verify touch targets are at least 48dp for icon buttons, chips and sheet rows.
   - Add subtle, purposeful motion for bottom sheets, status transitions and OCR processing without making the app feel playful.

6. Paywall polish
   - Visually verify spacing and hierarchy on smaller phones after the expanded Free/Pro comparison.
   - Manually test German labels because they are longer.
   - Make sure signature, OCR search, advanced sorting and unlimited folders are all clearly explained as Pro value.

7. Adaptive layouts
   - Consider list/detail split layouts for tablets and foldables.
   - Keep phone flow focused on list -> review/detail, but avoid simply stretching phone UI on large screens.

8. Folder cleanup
   - Consider migration/cleanup for empty duplicate folders created before the language-folder fix.
   - Be careful not to delete user-created folders with similar names unless empty and clearly legacy duplicates.

9. Smart UI reuse
   - Consider moving Smart card/micro-action composables into reusable shared UI.
   - Avoid duplication between detail and post-scan review as Smart Organization grows.

## Home IA + Folder Flow Update - 2026-05-12 (afternoon)

Follow-up implementation completed after the morning Home IA direction:

- Added explicit case-insensitive duplicate guards in folder persistence:
  - `FolderDao` now exposes case-insensitive duplicate checks for create and rename flows.
  - `FoldersRepositoryImpl.createFolder()` and `renameFolder()` now guard duplicates before insert/update, independent of SQLite collation behavior.
- Added "create folder" capability directly in PostScanReview:
  - `PostScanReviewScreen` folder selector now includes a `New folder...` entry (when allowed by Free/Pro limit).
  - Added lightweight create-folder dialog in review flow.
  - New folder can be created without leaving review and is auto-selected after creation.
  - `DocumentDetailViewModel` now handles create-folder action with proper folder-limit/paywall and duplicate/length error mapping.
- Replaced temporary 2x2 home view cards with a calmer selector architecture:
  - Removed dashboard-like `Views` card grid from Home.
  - Added document-focused header block with count context (`selected view count / all documents`).
  - Added pill-style view selector and compact sort chip row.
  - Tapping the selector opens a mobile-first bottom sheet with sections for system views and real folders.
  - Folder long-press options (rename/delete entry point) remain secondary and out of the primary selector CTA.
- Added empty-state copy for selector-based views:
  - unsorted empty
  - to-sign empty
  - folder empty
  - receipts empty
- Updated German home label consistency:
  - `values-de` `all_documents` changed to `Alle Dokumente` so selector and header language stay aligned with QA expectations.

Files touched in this pass:
- `app/src/main/java/com/rafaelpaula/beamdocs/documents/data/local/FolderDao.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/documents/data/repository/FoldersRepositoryImpl.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentDetailAction.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentDetailUiState.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentDetailViewModel.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentDetailScreen.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/PostScanReviewScreen.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/DocumentsAction.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/DocumentsViewModel.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/DocumentsRoute.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/DocumentsScreen.kt`
- `app/src/main/res/values/strings.xml`
- `app/src/main/res/values-de/strings.xml`
- `app/src/main/res/values-pl/strings.xml`

Verification (this pass):
- `.\gradlew.bat :app:compileDebugKotlin --console=plain` passed after fixing compile issues from new events/icons.
- `.\gradlew.bat :app:testDebugUnitTest --console=plain` passed.

Git sync:
- Committed as `8335800 Refine home organization and folder flows`.
- Pushed to `origin/feat/bulk-action-bar`.
- Local `.idea/misc.xml` remains uncommitted IDE state.

## Scan → Review → Save/Sign Calm Flow - 2026-05-12 (late afternoon)

Reduced the post-scan path to a single calm decision screen and removed the
"Scan to Sign" branch from Home. The flow is now:

```text
Home → Scan / Import → PostScanReview → Save / Sign
```

No second "Fertig" sheet after save, no rescan branch from review,
no oversized OCR/Smart cards.

Home / Add Document Sheet:
- Removed `Scan to Sign` entry from the FAB add sheet; only `Scan document` and
  `Import PDF` remain.
- Removed `DocumentsAction.ScanToSignClick` and its handling in `DocumentsRoute`.
- `scanViewModel.startScan(..., requiresSignature = false)` is the only home scan path.

PostScanReview UI (rewritten as a calm form):
- Top app bar keeps source-aware title (`Review scan` for scans, `Review PDF` for imports).
- Layout (16dp padding, 20dp section spacing):
  - large preview card (280dp, 18dp radius)
  - row with compact OCR status pill + date/page count
  - optional inline `Retry OCR` button when OCR is `NO_TEXT`/`FAILED`
  - `Document name` labeled section with `OutlinedTextField`
  - `Folder` labeled section as a single tappable row (icon + folder name / `No folder` + chevron)
  - calm smart hint surface (`SmartHintSurface`) instead of large Smart card
  - source-specific helper text (free pages remaining, import note)
  - compact signature row (`SignatureCompactRow`) with `Mark` / `Remove` text button
  - bottom save actions
- Removed heavy cards entirely: `SmartSuggestionCard`, `SmartSuggestionLoadingCard`,
  `OcrRecoveryCard`. Full OCR text stays only in Document Detail.

Folder selector behavior:
- Replaced horizontal chip `LazyRow` with a single row + bottom sheet picker
  (`FolderPickerSheet`) using `ModalBottomSheet` with 24dp top radius.
- Picker lists `No folder`, all existing folders, and `New folder...` action when
  `isPro || folders.size < 3`.
- `New folder` still goes through the same `DocumentDetailAction.CreateFolder`
  flow with 32-character limit and case-insensitive duplicate guard.
- Folder created during review is auto-selected via the existing
  `FolderCreated(folderId)` event.

Smart Suggestion as a hint, not a wall:
- Pro + OCR done + suggested name → auto-prefill name (and folder when proposed
  folder matches an existing folder by name).
- After auto-prefill the small `SmartHintSurface` shows:
  - title `Automatically suggested`
  - body `Name and folder were detected automatically.`
  - action `Undo` (resets just the name back to the displayed default)
- When no auto-prefill was applied but a suggestion exists, show a compact
  inline hint:
  - text `Suggestion: <category folder>` (e.g. `Suggestion: Receipts`)
  - action `Apply` (only applies locally — sets name + folder in form state,
    no ViewModel call, so the user can still edit before saving).
- Free users keep the existing `smart_free_hint` informational copy when a
  category was detected.
- `IgnoreSmartSuggestion` is no longer shown as a primary action in review.

Signature row:
- OFF state: `Could need a signature?` + `Mark` text button.
- ON state: `Marked to sign` + `Remove` text button.
- The toggle only updates the local form state; persistence happens on save.

Save actions:
- `requiresSignature = false` → single primary button `Save document`.
- `requiresSignature = true` → primary `Sign now` + secondary `Save and sign later`.
- `DocumentDetailAction.SavePostScanReview(name, folderId, requiresSignature, signNow)`
  - renames if needed
  - moves to folder
  - persists `requiresSignature`
  - records category folder preference
  - `signNow = true`: Pro → `NavigateToSignDocument`, Free → `PaywallSource.PDF_SIGNATURE`
  - `signNow = false`: emits `PostScanReviewSaved` which now routes straight to documents list.

Removed PostSaveActionSheet from review flow:
- Deleted `PostSaveActionSheet.kt` (was only used by review).
- Review no longer shows a `Document saved` / `Done` sheet.
- `PostScanReviewSaved` → `onNavigateToDocuments()` immediately.
- `SmartSuggestionApplied` no longer triggers a post-save sheet; the event is
  still emitted by `DocumentDetailViewModel.applySmartSuggestion()` for the
  Document Detail screen where it is still consumed for snackbar feedback.

Locale changes (key-complete across EN/PL/DE/ES/FR/IT/NL/PT, 306 keys each):
- Removed: `post_save_title`, `post_save_open`, `post_save_sign`,
  `post_save_mark_to_sign`, `post_save_done`, `scan_to_sign_hint`.
- Added: `review_document_name_label`, `review_folder_label`,
  `review_folder_picker_title`, `smart_auto_prefill_title`,
  `smart_auto_prefill_body`, `smart_suggestion_inline`,
  `signature_optional_title`, `signature_marked_title`,
  `action_mark_to_sign_short`, `action_remove_to_sign_short`.

Files touched:
- `app/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/PostScanReviewScreen.kt`
  (rewritten end-to-end as the calm review form)
- `app/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/PostSaveActionSheet.kt`
  (deleted)
- `app/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/DocumentsAction.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/DocumentsRoute.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/DocumentsScreen.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/core/navigation/NavGraph.kt`
- `app/src/main/res/values/strings.xml`
- `app/src/main/res/values-pl/strings.xml`
- `app/src/main/res/values-de/strings.xml`
- `app/src/main/res/values-es/strings.xml`
- `app/src/main/res/values-fr/strings.xml`
- `app/src/main/res/values-it/strings.xml`
- `app/src/main/res/values-nl/strings.xml`
- `app/src/main/res/values-pt/strings.xml`

Verification:
- `:app:compileDebugKotlin` passed (only pre-existing deprecation warnings on
  AutoMirrored icons in Detail/Documents screens, unrelated to this pass).
- `:app:testDebugUnitTest` passed.
- Locale key parity: 306 keys in `values/` and all 7 locale folders.
- `git diff --check` clean (only LF/CRLF warnings on `.idea/misc.xml` and the
  memory file).

Open follow-ups for next iteration:
- Manual QA in DE: confirm `Dokument speichern`, `Zur Unterschrift markiert`,
  `Speichern und später unterschreiben` fit on small phones.
- Decide whether `DocumentDetailScreen` should also collapse its large Smart
  card and OCR recovery card into similar compact rows, matching the new
  Review form aesthetic. Detail still shows the heavier cards for now.
- Smart auto-prefill currently silently maps the proposed folder name to the
  first matching existing folder; if no match exists we leave folder empty.
  Consider creating the proposed folder lazily (and recording the preference)
  on first save to keep the Smart flow learning user choices.

## Home / First-Start Visual Direction - 2026-05-12 (night)

Implemented the new Home visual direction based on the target dark mockups.

First-start / empty state:
- Replaced the old generic empty state with a dark onboarding-style first-start
  screen.
- The first-start screen now has its own BeamDocs top row, search/settings
  actions, scanner hero artwork, privacy/search/speed value row, primary scan
  CTA, and secondary PDF import CTA.
- No bottom navigation is included, even though the visual reference had one.
- Primary CTA routes directly to `DocumentsAction.ScanClick`.
- Secondary CTA routes directly to `DocumentsAction.ImportPdfClick`.
- Added processed onboarding scanner artwork as
  `app/src/main/res/drawable/onboarding_scanner.png`.
- The scanner artwork came from the user-provided generated image and was
  processed/cropped/darkened to sit on the dark first-start background.

Populated Home:
- Added a new dashboard-style Home for the normal all-documents view:
  - brand row with BeamDocs/search/settings
  - document/folder count header
  - large search/sort command bar
  - recent documents panel with PDF badge, thumbnail, metadata and menu
  - folder rows including Unfiled and user folders
  - New folder action
  - compact camera FAB
- Kept the existing list/filter implementation as fallback for search mode,
  selection mode, and active folder/category/quick filters.
- Did not add the mockup bottom navigation because Favorites and a Scan tab are
  not real product concepts yet.
- Avoided showing a permanent `FREE` badge; `PRO` remains shown only when Pro is
  unlocked.

Locale changes:
- Added first-start strings and Home search/folder count strings across
  EN, PL, DE, ES, FR, IT, NL, PT.

Verification:
- `.\gradlew.bat :app:compileDebugKotlin --console=plain` passed after adding
  the first-start artwork and locale resources.

Open follow-ups:
- Manual visual QA on device for the first-start screen against the supplied
  reference screenshot.
- If the scanner artwork still shows a visible light rectangle or too much haze
  on-device, regenerate/process a cleaner transparent WebP/PNG asset.
- Consider a tablet pass later: cap Home content width on >=600dp screens or
  split folders/recent documents into columns.

## Code Cleanup, Smart Flow Polish & First-Start Hero Fix - 2026-05-13

Round of small-but-important hygiene work after the home/first-start direction
landed. All changes verified with `:app:compileDebugKotlin` and
`:app:testDebugUnitTest` (41 tests, 0 failures).

DocumentsScreen split:
- Split the ~2360-line `DocumentsScreen.kt` into focused files under
  `documents/ui/list/home/`:
  - `FirstStartContent.kt` (first-start hero, value row, CTAs)
  - `HomeDashboardContent.kt` (brand row, search/sort card, recent documents
    panel, folder rows, new folder button, accent color helper)
  - `ViewSelector.kt` (`selectedViewLabel`, `ViewSelectorPill`,
    `ViewSelectorSheet`, `ViewSelectorRow`)
- Moved two reusable composables to `documents/ui/list/components/`:
  - `ThumbnailBox.kt` (shared between `DocumentCard` and `HomeDocumentRow`)
  - `CreateFolderDialog.kt` (shared between header toolbar and home dashboard)
- Deleted dead UI: `CategoryChipsRow`, `CategoryFilterChip`,
  `FolderFilterChip`. These were left over from earlier filter chip UI before
  the view selector pill / quick filters replaced them.
- `DocumentsScreen.kt` dropped to ~1086 lines and now mostly hosts the scaffold,
  toolbar, list, document card and a few small overlays.

Folder limit / folder-name length constants:
- Removed local `FREE_FOLDER_LIMIT = 3` in `PostScanReviewScreen.kt`. Both the
  post-scan review and the home view selector now call
  `FeatureManager.FREE_CUSTOM_FOLDER_LIMIT` directly. No more magic `3` in UI
  code paths.
- Replaced local `FOLDER_NAME_MAX_LENGTH = 32` in `PostScanReviewScreen.kt` and
  the hard-coded `32` in `DocumentsScreen.kt`'s `CreateFolderDialog` with the
  shared `MAX_FOLDER_NAME_LENGTH` constant from
  `documents/domain/model/FolderItem.kt`. Repository, post-scan review and
  documents-list dialog all use the same source of truth now.

Cross-language category folder aliases:
- Extracted the inline `categoryFolderAliases` map from
  `DocumentDetailViewModel` to a dedicated domain object
  `documents/domain/classifier/CategoryFolderAliases.kt`:
  - `aliasesFor(categoryKey: String?)` returns the known alias list per
    stable English category key (`invoice`, `receipt`, `contract`, `tax`,
    `note`).
  - `matches(categoryKey: String?, folderName: String)` is a case-insensitive
    check used during folder lookup.
  - Unknown / blank category keys fall back to the `other` alias group so
    legacy or manual categories still de-duplicate against existing
    "Other"-style folders.
- `DocumentDetailViewModel.ensureFolder` and
  `findExistingCategoryFolderName` use the new object instead of an inline
  `when` block.
- Added `CategoryFolderAliasesTest` (six unit tests) covering:
  - alias listing for known categories,
  - fallback for unknown / null / blank category keys,
  - case-insensitive and trim-tolerant matching,
  - no cross-category leakage (`Paragony` should not match `invoice`),
  - the deliberate `Rachunki` overlap between `invoice` and `receipt` while
    still rejecting unrelated categories like `tax`.

Lazy folder create on PostScan save:
- Closed the long-standing gap where Smart Organization could propose a
  folder name that did not exist locally and we silently left the document
  unfiled instead of creating the folder on save.
- `DocumentDetailAction.SavePostScanReview` gained an optional
  `proposedFolderName: String?` (default null) so existing call sites are
  unaffected.
- `DocumentDetailViewModel.resolveProposedFolderId` runs only when
  `folderId == null` and only if Smart actually proposed a folder name. It:
  - looks for an existing folder by exact name match,
  - then by `CategoryFolderAliases.matches` so a language switch never creates
    a second copy (e.g. `Faktury` vs `Rechnungen`),
  - if neither matches and `FeatureManager.hasReachedCustomFolderLimit` is
    false, creates the folder and uses its id,
  - swallows `FolderException` (too long / duplicate edge cases) so save
    never fails because of an unsolicited lazy create.
- `PostScanReviewContent` only forwards `proposedFolderName` when:
  - the user did not pick a folder manually (`selectedFolderId == null`),
  - Smart proposed a name (`suggestedFolderName != null`),
  - the Free folder limit allows another folder (`canCreateSuggestedFolder`).
  Otherwise it passes null and the old behavior is preserved.
- Because `foldersRepository.recordFolderPreference` still runs after save,
  the lazy-created folder becomes the user's preferred folder for that
  category, so Smart keeps learning.

First-start hero artwork fix:
- The new `onboarding_scanner.png` we landed on 2026-05-12 (night) actually
  shipped as a 24bpp RGB PNG with a hard pure-black background. Because the
  first-start screen sits on `#050B10`, the image rendered as a visible black
  rectangle in the hero area on device.
- Reworked the asset in-place via PowerShell + System.Drawing:
  - Loaded the 1024x682 RGB PNG.
  - Converted to `Format32bppArgb`.
  - Iterated raw bytes via `LockBits` and set alpha = 0 for any pixel where
    `R<=8 && G<=8 && B<=8` (effectively the pure-black backdrop while keeping
    every part of the scanner, document, signature mark, sparkles, scan beam
    and the floating PDF tag opaque).
  - Re-saved as a true PNG with alpha channel.
- File shrank from ~1.5 MB to ~135 KB after the alpha conversion (PNG
  compresses the giant transparent region well).
- The hero artwork now blends seamlessly with the first-start background and
  the visible black rectangle complaint is resolved.

First-start title rendering (DE fix):
- On the DE locale, the centered second line of the hero title rendered as
  `Dokumentean einem Ort` because the trailing space inside
  `empty_hero_title_line2_prefix` was being trimmed somewhere along the
  resource pipeline.
- Replaced the two-`Text`-in-`Row` layout in `FirstStartContent.kt` with a
  single `Text` using `AnnotatedString`:
  - prefix is `.trim()`ed in code and wrapped in a `SpanStyle(color =
    textPrimary)`,
  - explicit `append(" ")` adds the separator inside the annotated string,
  - the highlight is wrapped in `SpanStyle(color = primary)`.
- This removes the dependency on trailing whitespace in any
  `values-*/strings.xml`, so the fix is locale-agnostic.

First-start copy refresh (8 locales):
- Reworded `empty_desk_message` everywhere to match the calmer, three-clause
  promise on the reference screenshot. PL example: "Skanuj, organizuj i
  wyszukuj dokumenty lokalnie. Bez chmury. Pełna prywatność."
- Reworded `scan_first_document` (used as the subtitle under the primary
  "Scan document" CTA) from "Scan your first document" to "Start with your
  first scan" and equivalents in all 8 locales.
- Added a new key `empty_import_action` ("Add document from gallery" /
  "Dodaj dokument z galerii" / "Dokument aus Galerie hinzufügen" / ...) and
  pointed the first-start secondary CTA at this new string. The legacy
  `import_pdf` key keeps its original "Import PDF" copy so the
  `AddDocumentSheet` (used elsewhere) continues to read correctly.
- FR locale file already had double-encoded UTF-8 bytes from earlier edits;
  the new strings preserve the same mojibake pattern so we do not introduce a
  mixed-encoding file. Cleaning up the FR file's encoding is a separate
  follow-up.

Verification:
- `.\gradlew.bat :app:compileDebugKotlin --console=plain` -> BUILD SUCCESSFUL.
- `.\gradlew.bat :app:testDebugUnitTest --console=plain` -> 41 tests, 0
  failures, 0 errors (including the six new `CategoryFolderAliasesTest`
  cases).

Open follow-ups:
- Visual QA on device for the first-start hero against the reference
  screenshot now that the alpha channel is in place.
- Consider migrating `Icons.Filled.ArrowBack` / `KeyboardArrowRight` /
  `OpenInNew` / `DriveFileMove` / `TextSnippet` / `HelpOutline` to their
  `Icons.AutoMirrored.Filled.*` equivalents - a handful of deprecation
  warnings already showed up before today's changes and are worth a small
  separate sweep.
- Optional: normalize the encoding of `values-fr/strings.xml` (currently
  double-encoded UTF-8) in a dedicated commit so future edits do not have to
  match the mojibake pattern.

## Cleanup / refactor checklist (2026-05-13)

Source: agreed “Plan Porządkowania” + repo audit. Preferred start order:
Icons sweep → design tokens → FR encoding → `DocumentDetailScreen` split →
`PostScanReviewScreen` split → Smart UI reuse → remaining backlog.

### Done (or solid v1)

- **Direction-sensitive icons (sweep):** Replaced directional icons with
  `Icons.AutoMirrored.Filled.*` where deprecations applied: `ArrowBack`
  (`DocumentsScreen` search top bar; Detail/PostScan/Sign already used it),
  `OpenInNew`, `DriveFileMove`, `TextSnippet` (`DocumentDetailScreen`),
  `KeyboardArrowRight` (replacing `ChevronRight` / arrow-forward affordances in
  `HomeDashboardContent`, `PostScanReviewScreen`, `FolderOptionsBottomSheet`,
  default trailing chevron in   `SettingsScreen`). `HelpOutline` in detail OCR status uses
  `Icons.AutoMirrored.Filled.HelpOutline`.
- **Shared UI tokens:** `core/ui/theme/BeamUi.kt` (icon sizes 16/20/24 dp,
  padding, radii, button/input heights, sheet top radius) + initial adoption in
  `ViewSelectorPill` / `ViewSelectorRow` (`ViewSelector.kt`). Full-screen token
  pass still TODO.
- **FR locale UTF-8:** `values-fr/strings.xml` — mojibake fixed with `ftfy`,
  then ASCII `'` in `<string>` / plurals bodies replaced with typographic `’`
  (U+2019) using `scripts/fix_fr_apostrophes.py` so aapt accepts resources
  (avoids "Invalid unicode escape"). 315 string keys + plurals parity with
  `values/strings.xml`; merge + unit tests pass.
- **Paywall contextual hint:** `PaywallScreen` shows `AssistChip` via
  `mapSourceToFeatureLabelRes(source)` — not a full narrative rewrite, but
  contextual copy per `PaywallSource` exists.
- **Quick filter logic:** `QuickFilter` enum + `applyQuickFilter()` cover
  ToSign, Unfiled, Recent (7 days), ThisMonth, Receipts, Invoices using stable
  fields (`createdAtMillis`, `category`, `folderId`, `requiresSignature`,
  signed-copy flag).
- **Quick filters UI:** `ViewSelectorSheet` exposes All / Unfiled / To sign /
  Recent / This month / Receipts / Invoices with counts from `HomeViewCounts`.
  `selectedViewLabel` and filtered empty states cover all standard quick views.
- **OCR status baseline:** `OcrStatus` includes NONE, PENDING, PROCESSING, DONE,
  NO_TEXT, FAILED — foundation for recovery copy; no dedicated LOW_CONFIDENCE yet.
- **Document detail UI split:** `DocumentDetailScreen.kt` host ~284 lines; body in
  `documents/ui/detail/components/`. Top-level OCR polling helpers
  `isFinished` / `needsRecovery` in `documents/ui/OcrStatusUiExtensions.kt` (shared
  with `PostScanReviewScreen`).
- **PostScanReviewScreen split:** `PostScanReviewScreen.kt` monolithic file split
  into `documents/ui/postscan/components/` (PreviewBox, SaveActions, OcrStatusPill,
  etc.). All extracted components marked `internal`.
- **Shared CreateFolderDialog:** `CreateFolderDialog.kt` moved from `list/components`
  to shared `documents/ui/components` to break `postscan -> list` dependency.
- **Smart UI reuse package:** `documents/ui/smart/` now contains shared Smart
  UI primitives:
  - `SmartHintSurface` reused by `PostScanReviewScreen` smart hint rows.
  - `categoryFolderName` reused by PostScanReview and Document Detail so stable
    category keys map to localized folder labels in one UI-layer place.

### Partially done

- **Design consistency sweep:** `BeamUi.kt` exists and main flows use the shared
  baseline more consistently. Keep migrating older/ad-hoc dimensions
  incrementally when touching screens.
- **OCR recovery v2:** Post-scan recovery copy/actions are improved. Pipeline
  still does not distinguish trustworthy failure reasons at ML Kit level
  (`OcrManager` is largely success vs empty/null), so do not promise blur/crop
  detection without a technical audit.
- **Signature polish:** Settings now has a dedicated "My Signature" area with
  preview/replace/delete and signing copy explains original vs signed copy.
  Future polish can consider crop/editing after signature capture.
- **Paywall narrative rewrite:** Still FREE/PRO feature lists + benefits; chip is
  incremental, not a full promise-led rewrite.

### Not started (in repo)
- **Folder model:** explicit `SystemView` (or equivalent) alongside `Folder`
  without DB migration — not present; today is `FolderFilter` + `QuickFilter`.
- **Adaptive layouts:** no `WindowSizeClass` usage in `main` source set.

### Newly noted Home TODOs

- **Expose quick filters from the normal Home dashboard:** `QuickFilter` and
  `ViewSelectorSheet` exist, but the normal populated `HomeDashboardContent`
  does not currently show the view selector entry point. Add a single visible
  view selector on Home so users can reach Recent, This month, Receipts,
  Invoices, Unfiled and To sign without first entering a fallback list state.
- **Remove or rethink the search icon beside Settings on Home:** the dashboard
  already has a large search row below the top bar, so the top-row magnifier is
  duplicated UI. Prefer keeping Settings in the top row and using the search row
  as the primary search entry point.

### Planned Document Intelligence direction

BeamDocs should evolve Smart Naming into a local, rule-based Document
Intelligence pipeline. The key product principle: a suggested document name
should be the result of document understanding, not the first meaningful OCR
fragments.

MVP module shape:
- `DocumentAnalyzer`
- `DocumentTypeClassifier`
- `DocumentEntityExtractor`
- `DocumentNameGenerator`
- `ConfidenceScorer`

Input:
- OCR full text
- page count
- detected language when available
- scan/import source
- creation date
- optional folder/status/category context

Output:
- suggested display name
- stable `DocumentType`
- confidence score and breakdown
- extracted entities such as issuer, date, amount, document number and matched
  keywords
- short user-facing explanation of why the suggestion was made

Initial stable document types:
- `INVOICE`
- `RECEIPT`
- `CONTRACT`
- `INSURANCE`
- `OFFICIAL_LETTER`
- `MEDICAL`
- `BANK`
- `TAX`
- `CAR`
- `WORK`
- `OTHER`

Implementation notes:
- Keep the first version local and deterministic: keyword classification,
  regex/entity extraction, scoring and per-type name templates.
- Use stable enum keys for logic; localize labels only in UI.
- Prefer human-readable display names with spaces, matching the existing
  product decision (`AOK Beitragsbescheid 2026-05`, not
  `AOK_Beitragsbescheid_2026-05`). Filename sanitization can still happen
  below the display layer.
- Use per-type templates, for example invoice = issuer + type + date + number,
  receipt = merchant + type + date + amount, insurance = issuer + insurance type
  + date.
- If confidence is low, fall back to a conservative name such as
  `Document 2026-05-14` and tell the user the suggestion is uncertain.
- Post-scan UI should show a compact explanation, e.g.
  `Detected: AOK · insurance · May 2026`, not a technical dump.

Later iterations:
- multi-pass extraction with strict regex first, fuzzy/context extraction as a
  fallback, then context enhancement.
- language-aware templates for PL/DE/EN and other supported locales.
- structured confidence breakdown internally, mapped to simple UI states such
  as high/medium/low.
- OCR bounding-box/position weighting if the OCR pipeline starts preserving
  layout data.
- learning from user corrections after the deterministic MVP proves useful.

### Privacy/Data foundation candidates

Current repo status:
- FileProvider/share sheet basics exist via `ShareManager`: single PDF share,
  multi-PDF share and external PDF view intents use content URIs with read
  grants.
- PdfRenderer preview/thumbnail basics exist via `PdfFileManager`: first-page
  thumbnail generation, page count reading and thumbnail paths stored on
  documents. Signature flows also use PdfRenderer previews.
- WorkManager exists for OCR through `OcrWorker`, with unique OCR work per
  document and retry on worker crash.
- SAF-style file picking exists for PDF/signature/image import through
  `ActivityResultContracts.GetContent`, but there is no full local backup/export
  system.
- AndroidX Security, app-level encryption, BiometricPrompt/app lock, local
  backup ZIP and language identification are not implemented yet.

Recommended next candidates:
1. **SAF export + local backup ZIP:** export BeamDocs documents, metadata,
   folders and thumbnails/signature assets to a user-chosen local ZIP file, with
   a matching restore/import path later. This fits the local-first/no-cloud
   promise very well.
2. **AndroidX Security / local encryption plan:** investigate encrypting the
   saved signature, OCR text, metadata backup and possibly app-private PDFs.
   Treat this as a product/security design first, because encrypting existing
   PDFs and Room data needs migration, performance and recovery decisions.
3. **BiometricPrompt app lock / local safe:** optional privacy feature, likely
   Pro-friendly, that gates app entry or sensitive areas such as saved signature
   management. Keep it local and avoid making document access dependent on
   fragile account/cloud state.
4. **WorkManager expansion:** use background work for thumbnail/cache rebuilds,
   OCR retries, backup packaging and future compression/cleanup jobs. OCR
   already uses WorkManager; this would standardize other long-running tasks.
5. **FileProvider/share polish:** basics are present, but a later QA pass should
   verify chooser titles, missing-file errors, multi-share behavior, PDF MIME
   handling and target-app compatibility.
6. **Language identification for Document Intelligence:** useful once the new
   analyzer exists. It can improve templates and keyword weights, but it should
   not block the rule-based MVP.

Lower priority / later:
- full encrypted local vault for all PDFs, because it affects storage,
  performance, backup/restore and support complexity.
- per-field confidence UI for Smart Naming; keep detailed confidence internal
  unless users need it.

## Document Intelligence MVP - Phase 1 implemented

Implemented local rule-based Document Intelligence v1:
- added `documents/domain/intelligence/` with `DocumentAnalyzer`,
  `DocumentType`, `DocumentEntities`, `DocumentAnalysisResult` and
  `ConfidenceBreakdown`.
- added intelligence components: `TextCleaner`, `DocumentTypeClassifier`,
  `DocumentEntityExtractor`, `DocumentNameGenerator` and `ConfidenceScorer`.
- `OcrWorker` now uses `DocumentAnalyzer` instead of the old
  `DocumentClassifier.suggestName()` path.
- no DB migration: the worker still persists only existing `category` and
  `suggestedName` fields through `updateSmartMetadata`.
- new internal document types such as insurance/official letter remain mapped
  to existing compatible category keys for Phase 1.
- suggested names use human-readable spaces rather than underscores.
- added unit tests under `documents/domain/intelligence`.

Integration detail:
- `OcrWorker` keeps the normalized single-line OCR text for storage, but passes
  the original OCR text with line breaks into `DocumentAnalyzer` so line
  weighting and issuer extraction can use document structure.

Verification:
- targeted Document Intelligence tests passed:
  `.\gradlew.bat :app:testDebugUnitTest --tests "com.rafaelpaula.beamdocs.documents.domain.intelligence.*" --console=plain`
- `.\gradlew.bat :app:compileDebugKotlin --console=plain` passed.

## Document Intelligence Phase 2 - persisted analysis implemented

Implemented persisted analysis metadata and post-scan insight UI:
- Room DB bumped to version 8 with `MIGRATION_7_8`.
- `documents` now stores `analysisType`, `analysisIssuer`, `analysisDate` and
  `analysisConfidence`.
- `DocumentItem`, `DocumentEntity`, mappers, DAO, repository interface and
  repository implementation carry the new analysis fields.
- `OcrWorker` now persists full analysis metadata through
  `updateDocumentAnalysis`, while keeping `category` compatible with existing
  UI/folder behavior.
- `analysisType` stores stable `DocumentType.name` values such as `INVOICE` or
  `INSURANCE`, so UI can display richer labels even when the persisted category
  remains `other`.
- Added `documents/ui/intelligence/AnalysisSummaryUi` with confidence thresholds:
  below 0.4 hidden, 0.4-0.7 possible suggestion, 0.7+ detected.
- `SmartHintRow` in `PostScanReviewScreen` can now show compact summaries such
  as issuer + type + date.
- Added analysis summary/type strings across all supported locale files.

Important fix:
- `MIGRATION_7_8` must be registered in `DatabaseModule.provideAppDatabase`.
  It was added to the Room `addMigrations(...)` list after review, so existing
  v7 installs can migrate to v8.

Verification:
- `.\gradlew.bat :app:testDebugUnitTest --console=plain` passed.
- `.\gradlew.bat :app:compileDebugKotlin --console=plain` passed.

Phase 2 closure follow-up:
- Refactored `AnalysisSummaryUi` so confidence threshold/parts logic is covered
  by a pure `buildSummary(...)` function while Compose-only string lookup stays
  inside `rememberSummary`.
- Added `AnalysisSummaryUiTest` for hidden/possible/detected confidence
  thresholds and missing fields.
- Added `DocumentMappersTest` to verify `analysisType`, `analysisIssuer`,
  `analysisDate` and `analysisConfidence` round-trip through domain/entity
  mapper extensions.
- Verified again with full unit tests and Kotlin compile:
  `.\gradlew.bat :app:testDebugUnitTest --console=plain` passed.
  `.\gradlew.bat :app:compileDebugKotlin --console=plain` passed.

Real-world OCR correction after Phase 2:
- User scanned a Polish monthly housing-fee notice / apartment charges document.
- Bad behavior observed: the analyzer generated a title from a table row such
  as "Zimna woda i scieki ..." or from a body sentence such as "Nowe zaliczki
  obowiazuja ...", and the document could land in `Other`.
- Fix direction implemented:
  - added internal `DocumentType.HOUSING_FEES`, mapped to the existing receipt
    category key for compatibility.
  - added housing-fee keywords such as monthly fee statement, advances,
    rent/fees, community, renovation fund, cold/hot water and waste collection.
  - `DocumentEntityExtractor` now filters table-like rows with many numeric
    tokens, money values or unit tokens so OCR table rows are not used as issuer
    or title material.
  - issuer scoring now prefers property-management/community lines such as
    "Biuro Obslugi Nieruchomosci" and "Wspolnota".
  - added localized `analysis_type_housing_fees` strings across all supported
    locales.
  - added a regression test based on the scanned housing-fee example.
- Expected result for this class of document: suggested name should be closer to
  issuer + housing fees + date, and the post-scan summary should show a localized
  housing-fees type (PL: "oplaty mieszkaniowe") instead of a table row.
- Verification:
  `.\gradlew.bat :app:testDebugUnitTest --tests "com.rafaelpaula.beamdocs.documents.domain.intelligence.*" --tests "com.rafaelpaula.beamdocs.documents.ui.intelligence.*" --console=plain` passed.
  `.\gradlew.bat :app:compileDebugKotlin --console=plain` passed.
## New bad case workflow (Document Intelligence)

Jeśli dokument jest błędnie klasyfikowany lub ma złe sugerowane nazwy:

1.  **Fixture**: Skopiuj tekst OCR dokumentu do `app/src/test/resources/document_intelligence/[nazwa].txt`.
2.  **Test**: Dodaj nowy przypadek do `FixtureCase` w `DocumentAnalyzerTest.kt`.
3.  **Weryfikacja**: Uruchom testy i sprawdź `evidenceSummary` w logach/wynikach testu.
4.  **Poprawka**: Dodaj lub zmień `WeightedRule` w `DocumentTypeClassifier.kt`.
5.  **Regresja**: Upewnij się, że inne testy (Panda Med, BNP) nadal przechodzą.

## Document Intelligence V3/V3.1 - scoring engine and real cases

Implemented a local weighted scoring engine for Document Intelligence, replacing
simple keyword matching as the main classification mechanism.

Core changes:
- Added `EvidenceType` and `EvidenceItem`.
- `DocumentTypeClassifier.ClassificationResult` now includes `score`,
  `secondBestType`, `secondBestScore` and `evidence`.
- Classification uses weighted rules plus a minimum score threshold
  (`MIN_CLASSIFICATION_SCORE = 3.0f`).
- Ambiguous classifications are penalized when the second-best score is close to
  the best score.
- `ClassificationResult.evidenceSummary()` provides compact debug output for
  logs without dumping the full OCR text.
- `DocumentAnalyzer` logs type, score, second-best type, confidence and evidence
  summary with Timber after classification.

Important behavior:
- The system should stay local-first and deterministic. LLM fallback can be a
  future optional layer, but it is not part of the current core promise.
- Classification and folder decisions must keep using stable enum/category keys,
  not localized UI labels.
- Evidence is for debugging/tuning. User-facing UI should remain compact and
  understandable.

Real-world cases added as fixtures:
- `panda_med_visit.txt`
- `bnp_death_disposition.txt`
- `housing_fees_notice.txt`

Expected current recognition:
- Panda Med visit card:
  - type: `MEDICAL`
  - category key: `medical`
  - issuer should contain `PANDA MED`
  - suggested name should use issuer + medical type/date and should not append
    noisy document numbers.
- BNP Paribas death deposit disposition:
  - type: `BANK`
  - category key: `bank`
  - issuer should normalize to `BNP PARIBAS` for naming.
  - document title should be detected as
    `Dyspozycja wkladow na wypadek smierci` when OCR contains the matching
    phrase.
  - expected suggested name pattern:
    `BNP PARIBAS Dyspozycja wkladow na wypadek smierci 2026-05-10`.
  - folder/category recognition was already correct; the important fix was to
    include the bank document title instead of generic `Bank`, while keeping the
    final name short enough to avoid truncating the date.
- Housing fees notice:
  - type: `HOUSING_FEES`
  - expected name should prefer issuer/property-management context and date,
    not table rows such as water/waste fee line items.

Naming/extraction updates:
- `DocumentEntities` now has optional `documentTitle`.
- `DocumentEntityExtractor` can extract bank-specific titles such as the BNP
  death disposition title.
- `DocumentNameGenerator` uses `documentTitle` for bank documents when present.
- `DocumentNameGenerator` strips/sanitizes noisy Polish company suffix variants
  and normalizes BNP issuer names to `BNP PARIBAS`.
- `MEDICAL`, `BANK` and `HOUSING_FEES` names avoid appending raw
  `documentNumber`, because OCR numbers often add noise to user-visible names.
- `DocumentEntityExtractor.extractDate(...)` skips personal-data date lines such
  as birth dates when choosing the document date.
- Noise filtering normalizes text to ASCII before matching, so Polish diacritics
  and OCR variants do not bypass filters.

Tests:
- `DocumentAnalyzerTest` is fixture/table based for Panda Med, BNP and housing
  fees.
- `DocumentNameGeneratorTest` covers the BNP title naming case.
- Latest targeted verification on 2026-05-15:
  `.\gradlew.bat --no-daemon :app:testDebugUnitTest --tests "com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentAnalyzerTest" --console=plain`
  passed.
- Latest full Document Intelligence verification on 2026-05-15:
  `.\gradlew.bat --no-daemon :app:testDebugUnitTest --tests "com.rafaelpaula.beamdocs.documents.domain.intelligence.*" --console=plain`
  passed.
- Gradle/Kotlin daemon can be flaky on this machine. If the daemon connection
  fails but Gradle falls back and ends with `BUILD SUCCESSFUL`, treat the test
  as passed. Use `--no-daemon` for more stable verification.

## UI Modernization / Adaptive Layout Notes - 2026-05-17

After a Home redesign/refactor, the app crashed on startup because
`HomeDashboardContent` used negative Compose padding to make quick filters
full-width. Compose throws `IllegalArgumentException: Padding must be
non-negative`. The fix was to give `HomeQuickFilters` an explicit
`contentPadding` parameter and pass non-negative padding from the dashboard.

Current Home/List direction:
- The duplicate search icon beside Settings was removed from the Home top bar.
  The search row is the primary search entry point.
- The oversized standalone `Documents` heading was removed. The top bar now
  carries the brand, app icon and summary count.
- Recent PDFs should render as separate cards with spacing between them, not as
  one stacked surface separated only by dividers.
- Document thumbnails in recent cards were enlarged and should stay adaptive.
- Folder rows should feel like document-desk objects: icon capsule, title,
  count subtitle, and trailing chevron/menu.

First adaptive/layout foundation added:
- `BeamUi` now has `WidthClass`, `LayoutMetrics` and `layoutFor(width: Dp)`.
- Compact width keeps 16dp horizontal padding.
- Medium width uses 24dp padding and max content width 720dp.
- Expanded width uses 32dp padding and max content width 840dp.
- Home dashboard uses `BoxWithConstraints`, centers content, and applies max
  width instead of stretching content across wide screens.
- Quick filter chips were moved toward accessibility-safe sizing with a
  minimum 48dp touch target and stronger selected/unselected contrast.
- Section headers and important document/folder labels should use
  `onSurface`; use `onSurfaceVariant` only for genuinely secondary metadata.
- Avoid text alpha reductions that push contrast below WCAG AA.

Planned UI system work:
1. Extract reusable shared components under `core/ui/components`, starting with
   `BeamAdaptiveContent`, `BeamSearchBar`, `BeamFilterChip`,
   `BeamSectionHeader`, `BeamDocumentCard`, `BeamFolderRow` and
   `BeamPrimaryFab`.
2. Rewire Home/Documents to those shared components, then migrate
   PostScanReview, DocumentDetail, Settings, Paywall and signature screens.
3. Keep all touch targets at least 48dp. Important places to check: top bar
   icons, filter chips, trailing search/sort action, document/folder menus,
   `New folder`, and FAB.
4. Keep dimensions on the 4dp/8dp grid where possible. Avoid accidental local
   values like 13dp, 17dp, 21dp unless there is a deliberate component reason.
5. Test Polish and German UI for clipping, especially chips, section actions,
   settings rows and bottom sheets.

Latest UI verification for the first adaptive Home pass:
- `.\gradlew.bat --no-daemon :app:compileDebugKotlin --console=plain` passed.
- `.\gradlew.bat --no-daemon :app:installDebug --console=plain` passed.
- Device smoke test on `7280e13d` started successfully with an empty crash
  buffer.
- Screenshot artifact: `qa_home_adaptive_tokens.png`.

Phase 3 P0/P0a closure:
- Commit `dc68d43` (`Add Beam UI touch target foundation`) added
  `BeamIconButton`, expanded `BeamUi` tokens and fixed the planned P0a
  touch-target foundation in detail OCR/actions, post-scan OCR retry, settings
  icon surfaces and signature controls.
- Important review note: the P0/P0a commit alone removed legacy `BeamUi`
  aliases while some later files still referenced them. The current branch state
  is clean because the follow-up Phase 3 commit updates those call sites to the
  newer adaptive/token patterns.
- Commit `64abc4e` (`Continue Phase 3 UI refactor`) cleaned the Git working
  tree, added the shared adaptive components and Home split work, committed QA
  artifacts/screenshots and updated roadmap/memory documents.
- Current branch after cleanup: `feat/bulk-action-bar`.
- Latest verification after cleanup:
  `.\gradlew.bat :app:compileDebugKotlin --console=plain` passed.
- Earlier in the same cleanup session:
  `.\gradlew.bat :app:testDebugUnitTest --console=plain` passed before the
  final cleanup commit; rerun full unit tests after the next meaningful code
  change.

Current Phase 3 state:
- P0/P0a is done.
- Home/P1 component split is implemented and manually verified on device by the
  user after commit `7e0effb` (`Split home list components`). Treat it as the
  current baseline, not as work to redo.
- Home/P1 now uses shared/focused components such
  as `BeamAdaptiveContent`, `BeamSearchBar`, `BeamFilterChip`,
  `BeamSectionHeader`, `BeamPrimaryFab`, `BeamThumbnail`, `HomeTopBar`,
  `HomeSearchRow`, `HomeQuickFilters`, `RecentDocumentsSection`,
  `HomeDocumentRow`, `FoldersSection`, `HomeFolderRow`, `HomeEmptyState`,
  `DocumentsHeaderToolbar`, `DocumentsList` and `DocumentCard`.
- Quick filters on Home are intentional shortcuts to the filtered list view.
  Home chips stay neutral; the active filter state is shown in the list header /
  view selector after navigation to the filtered view.
- Latest P1 split verification:
  `.\gradlew.bat :app:compileDebugKotlin --console=plain` passed.
  `.\gradlew.bat :app:testDebugUnitTest --console=plain` passed.
  User manual app check passed.
- P2 search empty-state fix is implemented in `b0cb6c1`
  (`Fix search empty state rendering`) and manually verified by the user on
  device. Search with no matches should show a centered empty state instead of a
  blank screen, and clearing the search should avoid the previous visible
  flicker caused by animating every `Success` list update.
- P2 is closed in `cab2b96` (`Complete P2 search filter states`). `To sign` and
  `Unfiled` Home quick filters now flow through stable `QuickFilter` state into
  the list header, view selector and filtered empty states; `QuickFilterTest`
  also covers Receipts and Unfiled behavior. Verified on 2026-05-17 with:
  `.\gradlew.bat :app:compileDebugKotlin --console=plain`,
  `.\gradlew.bat :app:testDebugUnitTest --console=plain`, device smoke for
  Home -> Unfiled, search no-results, clear search and crash log check.
- P3/P4 direction changed after flow review: BeamDocs should feel like a fast
  scanner app. P3 now means primary Scan opens ML Kit directly and PDF import is
  secondary. P4 means PostScanReview becomes a check/decide/save screen with
  preview, share, print, discard, name/folder, one Smart suggestion card and a
  sticky Save document CTA. Normal scans should not ask about signatures;
  signing belongs after save via document menu/detail.
- P3 direct scan flow is implemented in `8e162d2` (`Start P3 direct scan flow`)
  and user-verified on device: Home FAB sends `ScanClick` directly to the
  existing ML Kit launch path, the FAB label is the scan label, and PDF import
  is exposed as a secondary Home top-bar action while remaining available in the
  empty state. `.\gradlew.bat :app:compileDebugKotlin --console=plain` passed.
- P4 first slice is implemented: PostScanReview preview is clickable, quick
  actions are visible under preview (`Preview`, `Share`, `Print`, `Discard`),
  `Discard` has confirmation and deletes the pending scan, normal review no
  longer asks about signatures, and `Save document` is the only sticky bottom
  CTA. Verification: `.\gradlew.bat :app:compileDebugKotlin --console=plain`
  passed and `.\gradlew.bat :app:testDebugUnitTest --console=plain` passed.
- P4 second slice is implemented: the former stacked Smart hints are now one
  calm `Sugestie BeamDocs` / `BeamDocs suggestions` card with recognized type,
  suggested name, proposed folder and the relevant actions. Verification:
  `.\gradlew.bat :app:compileDebugKotlin --console=plain` passed and
  `.\gradlew.bat :app:testDebugUnitTest --console=plain` passed; user manual
  device check passed.
- P4 third slice is implemented: `Podgląd` opens a full-screen in-app BeamDocs
  preview dialog that renders the first PDF page with `PdfPageRenderer` and
  keeps Share/Print actions in the top bar. Verification:
  `.\gradlew.bat :app:compileDebugKotlin --console=plain` passed and
  `.\gradlew.bat :app:testDebugUnitTest --console=plain` passed.
- Next P4 work should focus on device/visual QA and any polish from that pass
  rather than redoing P0/P0a, P1, P2 or the P3 direct scan path.

## Home Product Polish / P5-P6 - 2026-05-18

Implemented the post-audit Home polish and compact navigation pass:

- P5 Home product semantics is implemented in `351b896`
  (`Polish Home document semantics`):
  - empty-state import copy now says PDF instead of gallery across locales.
  - fallback scan names use stable `Scan yyyy-MM-dd HH-mm` names instead of
    repeated `Document`.
  - recent Home rows show OCR status in the metadata line.
  - `New folder` was weakened from a large row into a section/header action.
  - Home summary now shows document count instead of mixing custom folder count
    with the special `Unfiled` row.
  - Verification: `.\gradlew.bat :app:compileDebugKotlin --console=plain`
    passed and targeted `FileNamingUtilsTest` passed.
- P5 visual/light polish is implemented in `64452a3`
  (`Polish Home light theme visuals`):
  - light-mode `onSurfaceVariant` contrast was strengthened to `#5F6B78`.
  - local Home token cleanup normalized small spacing/radius/icon values.
  - first-run empty Home now uses `MaterialTheme.colorScheme.background`
    instead of a hardcoded dark background, so it respects Light/System/Dark.
  - Verification: `.\gradlew.bat :app:compileDebugKotlin --console=plain`
    passed.
- Search mode back handling is implemented in `fecd8e3`
  (`Handle back in document search mode`):
  - Android back gesture/back press exits search mode and clears the query
    before leaving the app.
  - Verification: `.\gradlew.bat :app:compileDebugKotlin --console=plain`
    passed after restarting the Gradle daemon.
- P6 compact Home navigation is implemented in `57ced3e`
  (`Add compact Home navigation`):
  - Home search is now a 48dp compact entry point.
  - Search + chip block uses an 8dp internal gap.
  - Large folder rows were removed from the bottom of Home.
  - The Home chip row now carries the main navigation shortcuts: `All`,
    `To sign` when relevant, `Unfiled`, custom folders and `+` for new folder.
  - Chips are visually compact 36dp pills inside a 48dp touch area, matching
    the WhatsApp-style rhythm preferred during review.
  - Verification: `.\gradlew.bat :app:compileDebugKotlin --console=plain`
    passed.
- Thumbnail self-healing is also included in `57ced3e`:
  - when documents are read from the repository, missing thumbnail files are
    regenerated from the PDF if the PDF still exists.
  - the refreshed thumbnail path is written back to Room.
  - This addresses the observed case where card thumbnails disappeared after
    reopening the app while the full PDF still opened correctly.
  - Verification: targeted `DocumentsRepositoryImplTest` passed and
    `.\gradlew.bat :app:compileDebugKotlin --console=plain` passed.

Current Home direction after P6:
- Home should feel like a compact scanner hub, not a file-manager landing page.
- Search is a mode/entry point.
- Folders are compact navigation chips, not large bottom rows.
- Recent documents are the primary content.
- The scan FAB remains the dominant action.
- Future Home work should start from this baseline instead of restoring the old
  bottom folder section.
