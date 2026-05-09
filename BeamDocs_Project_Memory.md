# BeamDocs - project memory

Last updated: 2026-05-09

## What BeamDocs Is

BeamDocs is a private, local-first Android PDF scanner for everyday documents:
invoices, receipts, contracts, tax documents, notes and other paperwork.

Core promise:
- fast scan-to-PDF flow
- private by default
- OCR and organization happen locally
- Free version stays useful
- Pro version adds speed, scale and Smart Organization

## Product Direction

BeamDocs should feel like a practical document desk, not a marketing app.
The main experience is the document list and scan flow.

Important UX principle:
- The user scans first, then quickly decides what to do with the scan.
- Long-term document management happens later in detail.

Current intended flow:

```text
Scan -> PostScanReviewScreen -> Save / Apply Smart Suggestion -> Documents list
```

The document detail screen is not the main post-scan decision screen anymore.
It should behave as a maintenance panel.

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
- preprocessing should remove paper/background while preserving ink color, including blue ink
- the UI should clearly say when a saved local signature is loaded, so users know they do not need to scan/select it every time
- users can rescan/change the saved signature
- while positioning the signature, show temporary corner guides around the signature bounds; these guides must never be written into the saved PDF
- users can drag and resize the signature, then save a signed copy
- bottom actions in signing flow should be `Cancel` / `Save signed copy`
- saving should create a new signed copy, never overwrite the original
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

Important files:
- `app/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/DocumentsScreen.kt`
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
- `app/src/main/java/com/rafaelpaula/beamdocs/scanner/ui/ScanViewModel.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/scanner/ui/ScanUiState.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/signatures/data/SignatureRepository.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/signatures/data/PdfSigningRepository.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SignDocumentScreen.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SignDocumentViewModel.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/settings/ui/SettingsScreen.kt`
- `app/src/main/res/values/strings.xml`
- `app/src/main/res/values-pl/strings.xml`
- `app/src/main/res/values-de/strings.xml`
- `app/src/main/res/values-es/strings.xml`
- `app/src/main/res/values-fr/strings.xml`
- `app/src/main/res/values-it/strings.xml`
- `app/src/main/res/values-nl/strings.xml`
- `app/src/main/res/values-pt/strings.xml`

## GitHub Sync Notes

As of 2026-05-09:
- branch: `codex/smart-organization-home-polish`
- latest pushed commit before the current local Settings/string changes: `91a1b5c Polish core document flow and website`
- local changes after that push include simplified scan labels and Settings redesign
- `gh` CLI was not available in the local terminal, so no PR was created from Codex
- local QA artifacts such as `qa-home.png`, `qa-settings.xml`, etc. are test screenshots/UI dumps and should not be committed unless explicitly requested
- `.idea/misc.xml` was left uncommitted and should be treated as unrelated local IDE state unless the user asks otherwise

## Verification Commands

Use these after meaningful code changes:

```powershell
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"; $env:ANDROID_SDK_ROOT=$env:ANDROID_HOME; .\gradlew.bat :app:compileDebugKotlin --console=plain
```

```powershell
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"; $env:ANDROID_SDK_ROOT=$env:ANDROID_HOME; .\gradlew.bat :app:testDebugUnitTest --console=plain
```

## Open Product Notes

Modernization audit follow-up queue:
- OCR recovery flow: make failed/empty OCR states more actionable with clear next steps such as retry OCR, rescan, or continue manually
- Search and organization: expand search toward OCR text, categories and suggestions; consider tags or richer retrieval later
- Signature flow modernization: consider draw signature, saved/draw/scan/photo source choices, initials/date/text annotations, and better signature edit controls
- Paywall polish: visually verify spacing and hierarchy on smaller phones after the Free/Pro comparison expansion
- Adaptive layouts: consider list/detail split layouts for tablets and foldables
- Material 3 system polish: consider dynamic color, stronger surface-container roles and motion after the current core screens settle
- Folder cleanup: consider migration/cleanup for empty duplicate folders created before the language-folder fix
- Smart UI reuse: consider moving Smart card composables into reusable shared UI to avoid duplication between detail and post-scan review
