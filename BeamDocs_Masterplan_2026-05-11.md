# BeamDocs Masterplan

Updated: 2026-05-11

## 1. Product North Star

BeamDocs is a private Android document desk: scan, review, organize, find, and sign everyday PDFs locally.

It should not become a smaller Adobe Scan, a broad PDF suite, or a noisy office app. The core promise is:

- no account required for the core local workflow
- no forced cloud
- documents stay on device by default
- OCR, organization, and signing are local-first
- fast scan-to-PDF flow
- calm productivity UI for everyday documents

The product should feel practical and trustworthy: a quiet document workspace, not a marketing surface.

## 2. Core Experience

Primary user journey:

```text
Home -> Scan / Import -> Review -> Save -> Home -> Detail / Viewer / Sign
```

The main screens should have clear roles:

- **Home**: the central document desk. Search, views, quick filters, document cards, bulk actions, scan/import entry.
- **Post-scan review**: the main decision screen after scanning or importing. Rename, choose folder, confirm signature need, apply/undo smart suggestions.
- **Document detail**: a maintenance panel. Metadata, folder/category, OCR status/text, rename/move/delete, next best action.
- **PDF viewer/editor**: the place for reading, signing, copying text, printing, annotations, fill fields, and future PDF tools.
- **Settings**: trust, language/theme, saved signature, storage/privacy, purchase restore.

Do not overload Home or Detail with advanced PDF tools. Keep advanced tools inside viewer/editor flows.

## 3. Product Principles

- Scan first, decide immediately after scan.
- Keep Free useful, but make Pro clearly save time.
- Use stable model keys for behavior; never use localized labels for data logic.
- Advanced tools are optional flows, not visible clutter.
- Save destructive or modifying PDF actions as new files when needed.
- Never overwrite the original when signing or annotating.
- Prefer bottom sheets for mobile lists, choices, filters, and move flows.
- German UI is an important QA target because labels are longer.

## 4. Free vs Pro

Free should include:

- 20 scanned pages per month
- up to 3 custom folders
- manual document name
- manual folder assignment
- PDF import as local document
- marking documents as requiring signature
- local PDF storage
- basic OCR/status visibility
- basic title/folder/category search where available

Pro should include:

- unlimited scanned pages
- multi-page PDFs
- unlimited folders
- Smart Organization
- smart names
- smart category detection
- smart folder suggestions
- preferred folder memory
- OCR full-text search and snippets
- advanced sorting/filters
- local PDF signing
- saved local signature
- future PDF tools where appropriate

Pro positioning:

- less typing
- faster finding
- local trust
- saved time
- no subscription if pricing remains one-time purchase

## 5. Home Screen Masterplan

Home is the most important everyday surface. It should be dense but calm, not decorative.

Recommended structure:

```text
Top app bar: BeamDocs + Pro badge + Settings
Search bar: visible, prominent, animated on focus
Views row: All, Unfiled, To sign, user folders / more
Quick filters row: To sign, Unfiled, Recent, This month, Receipts, Invoices
Documents header: title + visible sort state + sort/filter button
Document list: compact document cards
Primary FAB: Add document -> Scan / Scan to sign / Import PDF
```

### 5.1 Search

Search is core value because OCR search is a Pro selling point. Do not hide it entirely behind a search icon.

Recommended design:

- keep a visible full-width search bar
- add subtle animated focus treatment
- show clear `X` when query exists
- change search icon color on focus
- later use Material 3 DockedSearchBar
- on focus, optionally show suggestions and quick filters

Avoid:

- search hidden behind only a small icon as the default state
- full-screen search unless document volume later requires it

### 5.2 Views vs Folders

Separate concepts clearly:

- **System views**: All, To sign, Unfiled
- **Folders**: user-created organization buckets
- **Categories/tags**: invoice, receipt, contract, tax, note, other

Home should label the row as `Views / Widoki / Ansichten`, not `Folders`, because it includes system views.

Short term:

- show All, Unfiled, To sign, and a small set of folders
- add `All folders` or `More` when folder count grows

Long term:

- real folder browser
- pinned/recent folders
- safe cleanup of empty duplicate legacy folders

### 5.3 Quick Filters

Add fast filters:

- To sign
- Unfiled
- Recent
- This month
- Receipts
- Invoices
- later: Contracts, Taxes

Rules:

- filter logic must use stable keys/statuses
- never depend on localized UI text
- filters should combine predictably with search
- reset affordance should be visible when filtered empty

### 5.4 Document Cards

Document cards should show:

- thumbnail
- display name
- date/time
- page count
- one organization label, preferably folder first, then category fallback
- signature status if relevant
- compact OCR status if pending/failed/no text

Avoid duplicated competing chips. Do not show folder + category + status + OCR all at equal visual weight unless needed.

### 5.5 Empty States

Need separate empty states:

- no documents yet
- no search results
- no documents in current view/filter
- Pro OCR search hint for Free users when OCR text would have matched

Always provide an obvious next action:

- scan first document
- clear search
- view all/reset filters
- upgrade for OCR search where relevant

## 6. Multi-Select and Bulk Actions

Current direction should be:

```text
multi-select -> bottom action bar -> Move -> folder bottom sheet -> immediate action -> snackbar
```

This is better than a small centered dialog because it matches mobile document workflows and gives folder lists more room.

### 6.1 Selection Mode

When one or more documents are selected:

- top bar shows selected count and clear/back action
- bottom sticky action bar appears
- main FAB hides
- document cards show selected state

Bottom action bar:

- Move
- Share
- Delete
- optional: Mark to sign

Move should be primary/most visible.

### 6.2 Move Bottom Sheet

Folder sheet should include:

- New folder...
- No folder / Main location
- recent/pinned folders
- all folders

Rows should be large, icon-led, and easy to tap. Choosing a folder executes immediately.

Do not include `To sign / Do podpisu / Zu unterschreiben` as a folder. It is a status/system view. If needed, expose it as `Mark to sign`.

After action:

- show snackbar: `Moved to [folder]`
- include undo later if practical

Delete:

- always confirm or use undo-protected delete
- keep destructive action visually separated

## 7. PostScanReviewScreen 2.0

This is the most important decision screen after scan/import.

Goal: reduce decision density and help the user save quickly.

It should include:

- preview
- OCR status and recovery actions
- editable document title
- folder picker
- optional requires-signature toggle
- save button
- smart suggestions as secondary assistance

For imported PDFs:

- use copy like `Review PDF`, not `Review scan`

For Scan to Sign:

- prefill signature-required state
- de-emphasize the toggle because intent is already known

Smart suggestions:

- prefill name/folder when confidence is good
- replace heavy `Apply / Ignore` with `Automatically suggested - Undo` where possible
- smart names should stay short: entity + type + date
- avoid raw OCR-like fragments

OCR recovery:

- handle `NO_TEXT`, failed, pending, processing clearly
- offer retry OCR, rescan, continue manually
- explain likely causes: blurry page, no readable text, crop issue

After saving:

- show lightweight post-save action sheet
- options: Open, Sign now if required
- do not immediately dump the user into detail unless needed

## 8. Document Detail 2.0

Detail is a maintenance panel, not the main post-scan decision screen and not the full PDF editor.

It should include:

- document name as content heading
- large preview
- date/page count
- folder
- category
- compact OCR state
- expandable OCR text
- copy OCR text action
- context-aware primary action
- quieter secondary actions
- delete separated and protected

Primary action rules:

- if document requires signature: `Sign document`
- if signed copy: `Open signed PDF`
- otherwise: `Open PDF`

Signed status:

- show as badge/banner, not CTA-like button
- signed copies should not show `Sign document`

Smart micro-actions:

- apply suggested name
- move to suggested folder
- confirm category

Avoid:

- repeating document name in top app bar
- full OCR text block shown by default
- heavy Smart card if micro-actions are enough

## 9. PDF Viewer / Editor Direction

Create a clear distinction between Detail and Viewer.

Viewer/editor should eventually own:

- opening PDF
- reading pages
- OCR text/copy text
- signing
- printing
- annotations
- text boxes
- fill fields
- export formats

Suggested phases:

1. Basic viewer foundation
   - open local PDF
   - page preview
   - actions: sign, share, print, copy OCR text

2. Text tools
   - copy OCR text
   - copy selectable text if available
   - OCR text panel

3. Annotation tools
   - highlight
   - rectangle
   - sticky note
   - text box

4. Form/fill tools
   - place text fields manually
   - optional OCR field detection

Rule:

- signed/annotated/edited PDFs save as new copies
- originals remain untouched

## 10. Signature Flow

Signature is Pro-only, but Free users can see the entry point and get contextual paywall.

Flow:

```text
Mark to sign / Scan to sign -> Sign screen -> choose saved/scan/gallery -> place -> save signed copy
```

Current and future requirements:

- saved local signature stored privately
- input from scanner or gallery/photo
- saved signature clearly visible as loaded
- rescan/change saved signature
- preserve ink color, including blue ink
- remove paper/background
- drag and resize signature
- temporary guides/handles must never be written into PDF
- bottom actions: Cancel / Save signed copy
- signed copy never overwrites original
- original's `requires signature` status clears after signed copy is saved

Future polish:

- better source picker: saved / scan / gallery
- signature management in Settings
- improved handles
- optional date stamp
- group original and signed copy later to reduce list clutter

## 11. Smart Organization

Smart Organization must use stable keys.

Known category keys:

- invoice
- receipt
- contract
- tax
- note
- other

Rules:

- folder preferences use category key + folder ID
- never use translated folder/category labels for behavior
- language change must not create duplicate category folders
- known aliases across languages should map to existing user folders where possible

Smart should help without taking over:

- suggest name
- suggest folder
- suggest category
- remember preferred folder choices
- allow undo

## 12. Search and Retrieval

Search should support:

- display name
- suggested name
- folder name
- localized category label
- OCR text for Pro
- diacritic-tolerant matching

Future:

- recent queries
- search suggestions
- OCR snippets
- saved filters
- tags

Free:

- basic title/folder/category search
- Pro hint when OCR-only result would be discoverable

Pro:

- full OCR search
- snippets
- advanced filters/sort

## 13. Paywall Masterplan

Reframe Pro around time savings and trust.

Core Pro messages:

- scan without monthly limits
- multi-page PDFs
- less typing with Smart Names
- faster finding with OCR search
- automatic folder/category suggestions
- local PDF signing
- saved local signature
- unlimited folders
- no forced cloud

Contextual paywalls:

- Signature: `Ready to sign? Unlock local PDF signing.`
- Smart/OCR: `Less typing. Faster finding.`
- Scan limit: `Keep scanning without monthly limits.`
- Folder limit: `Organize more with unlimited folders.`

Avoid reducing Pro to only `1 page vs unlimited pages`.

## 14. Settings and Trust Layer

Settings should be quiet, modern, and practical.

Sections:

- Appearance: theme, language
- Privacy and data
- Signature
- Storage
- Premium
- Diagnostics/about

Privacy/Data section:

- local storage explanation
- manage saved signature
- export local backup
- restore/import backup
- storage usage
- optional app lock/biometrics later

Use bottom sheets for long selectors, especially language.

## 15. Scan Quality Pipeline

This is a major competitiveness lever.

Priorities:

- better crop/perspective/deskew
- better contrast/cleanup
- rotate when needed
- OCR on cleaned final image, not raw camera frame
- blur/glare warnings
- retake a single page
- better default document filter
- OCR quality tests in poor lighting

User-facing feedback:

- page too blurry
- crop may be wrong
- no readable text found
- try rescan

## 16. Later Office / Templates Direction

This is promising but should stay later.

Potential module:

- formal letters
- templates: office request, application, explanation, appeal
- local institution profiles
- reusable addresses
- voice dictation into template
- preview/export as PDF

Rules:

- local-first
- optional
- not part of Home clutter
- launch only after core document desk is strong

## 17. Recommended Roadmap

### Phase 1: Home and Core Workflow Polish

- bulk selection bottom action bar
- move bottom sheet
- Home quick filters
- animated visible search polish
- better empty states
- cleaner document cards

### Phase 2: Review and Detail Polish

- PostScanReviewScreen 2.0
- imported PDF copy
- Smart suggestion prefill + undo
- Detail 2.0 completion
- OCR copy action
- signed status badge/banner

### Phase 3: Signature Polish

- signature source picker
- saved signature management
- better drag/resize handles
- optional date stamp
- clearer original/signed relationship

### Phase 4: Search, Smart, and Paywall

- richer OCR snippets
- recent searches
- search suggestions
- contextual paywalls
- stronger Pro messaging
- smart micro-actions

### Phase 5: Viewer Foundation

- dedicated PDF viewer/editor boundary
- copy text
- print support
- viewer action model

### Phase 6: PDF Tools

- annotations
- text boxes
- fill fields
- export JPG/PNG/text
- OCR field detection

### Phase 7: Office Workspace

- templates
- local institution profiles
- voice dictation
- formal letter generation

## 18. Immediate Next Tasks

Best next implementation order:

1. Replace multi-select move dialog with bottom action bar and folder bottom sheet.
2. Add Home quick filters: To sign, Unfiled, Recent, This month, Receipts, Invoices.
3. Polish visible search bar with focus animation, clear button, and suggestions area.
4. Finish PostScanReviewScreen 2.0.
5. Finish Document Detail 2.0 with OCR copy and signed status badge.
6. Rewrite paywall around time savings and local trust.

## 19. Engineering Notes

- Keep changes small and focused.
- Match existing Compose/Material 3 patterns.
- Prefer bottom sheets over AlertDialogs for lists.
- Keep localization complete across EN, PL, DE, ES, FR, IT, NL, PT.
- Do not hardcode German/Polish labels into logic.
- Use stable IDs and keys for categories, folders, filters, and statuses.
- After Android changes, run:

```powershell
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"; $env:ANDROID_SDK_ROOT=$env:ANDROID_HOME; .\gradlew.bat :app:compileDebugKotlin --console=plain
```

When logic or tests change, also run:

```powershell
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"; $env:ANDROID_SDK_ROOT=$env:ANDROID_HOME; .\gradlew.bat :app:testDebugUnitTest --console=plain
```

## 20. Final Direction

BeamDocs should become a fast private document workspace for Android.

The product should win by being:

- faster than manual PDF management
- calmer than bloated scanner apps
- more private than cloud-first tools
- practical for receipts, invoices, contracts, tax papers, notes, and documents requiring signatures

Build the document desk first. Then add viewer/editor tools. Only after that expand into office templates and advanced document creation.
