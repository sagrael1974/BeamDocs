# BeamDocs - project memory

Last updated: 2026-05-07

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
- scans should save technically as `Document.pdf`/unique suffix, then navigate directly to `PostScanReviewScreen`
- the user edits the document name/folder in the post-scan review screen only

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

Important files:
- `app/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/DocumentsScreen.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/PostScanReviewScreen.kt`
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
- `app/src/main/res/values/strings.xml`
- `app/src/main/res/values-pl/strings.xml`
- `app/src/main/res/values-de/strings.xml`
- `app/src/main/res/values-es/strings.xml`
- `app/src/main/res/values-fr/strings.xml`
- `app/src/main/res/values-it/strings.xml`
- `app/src/main/res/values-nl/strings.xml`
- `app/src/main/res/values-pt/strings.xml`

## GitHub Sync Notes

As of 2026-05-07:
- branch: `codex/smart-organization-home-polish`
- pushed commit: `7b53fef Add local PDF signature flow`
- later local changes after that push include translation completion, underscore display/name changes, scan rename-popup removal, and detail top-bar cleanup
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

Future work ideas:
- visually verify post-scan review on device/emulator
- refine paywall spacing on smaller phones
- consider a migration/cleanup for empty duplicate folders created before the language-folder fix
- consider moving Smart card composables into reusable shared UI to avoid duplication between detail and post-scan review
- consider better UX for empty folders and folder deletion
