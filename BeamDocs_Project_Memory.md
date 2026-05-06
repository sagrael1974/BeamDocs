# BeamDocs - project memory

Last updated: 2026-05-06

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
- 1 page per scan
- up to 3 folders
- manual document name
- manual folder assignment
- local PDF storage
- basic OCR/status visibility

Pro should include:
- multi-page PDFs
- unlimited folders
- Smart Organization
- smart names
- smart categories
- smart folder suggestions
- preferred folder memory
- search and advanced sorting

Paywall should clearly explain more than just "1 page vs unlimited pages".
It currently compares Free and Pro with multiple feature bullets.

## Current Important Screens

### Documents List

The list is the main home surface.

Current expectations:
- search bar at top
- folder chips below search
- "Documents" header plus filter/sort icon stays fixed while the document cards scroll
- only document cards scroll
- folder chips need enough spacing below the "Folders/Ordner" title
- document cards show name, date/time, page count, folder and OCR state

Known recent UX decision:
- default generated document names should not include date/time
- date/time is already shown as metadata below the title
- default visible name is now `Document`
- file uniqueness is handled by suffixes like `Document (1).pdf`

### PostScanReviewScreen

This is the screen after a successful scan.

It should stay lightweight:
- document preview
- OCR status
- rename field
- folder assignment
- save button
- Pro Smart Organization card

It should not contain heavy maintenance actions:
- no delete as a primary action
- no open PDF as primary action
- no share as primary action
- no full OCR text as main block

### Document Detail

Detail is now a maintenance panel.

It should include:
- document name
- preview
- date/page count
- category
- folder
- OCR text collapsed by default
- actions: open, share, rename, delete
- Smart card only as a second chance if a suggestion still exists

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

Important:
- The user may test in German, but project discussion with Codex should continue in Polish unless explicitly changed.
- Avoid tying data model behavior to translated UI strings.

## Recent Technical Changes

Recent work included:
- added `PostScanReviewScreen`
- changed scan success navigation to post-scan review
- changed normal document tap to normal detail
- removed date/time from generated default document name
- made detail more maintenance-oriented
- made OCR text expandable/collapsible
- fixed duplicated folder issue after language changes
- made documents header/filter fixed while list scrolls
- increased spacing between folder title and chips
- expanded paywall Free vs Pro comparison

Important files:
- `app/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/DocumentsScreen.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/PostScanReviewScreen.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentDetailScreen.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentDetailViewModel.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/paywall/ui/PaywallScreen.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/core/navigation/NavGraph.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/core/navigation/Routes.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/core/common/Constants.kt`
- `app/src/main/res/values/strings.xml`
- `app/src/main/res/values-pl/strings.xml`
- `app/src/main/res/values-de/strings.xml`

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
- improve hardcoded German strings still present in some list dialogs
- consider better UX for empty folders and folder deletion

