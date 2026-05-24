# BeamDocs App Flow

This file is the canonical workflow map for BeamDocs navigation and background
processes. Keep product decisions in `BeamDocs_Project_Memory.md` and execution
order in `BeamDocs_Roadmap.md`.

## Core Loop

```text
Home -> Scan / Import -> PostScanReview -> Save -> Home
Home -> Document Detail -> Open / Share / Sign / Organize
Settings -> Appearance / Language / Privacy / Signature / Pro
```

BeamDocs should feel like a fast local document desk. The primary Home action is
normal scanning. PDF import is secondary. Signing is an explicit document action,
not a question asked during every normal scan.

## Navigation Map

```mermaid
graph TD
    Home["Home / Documents"]
    Scanner["ML Kit Document Scanner"]
    Import["PDF Import Picker"]
    SaveDoc["Save PDF locally + Room metadata"]
    Ocr["WorkManager OCR"]
    Review["PostScanReview"]
    Detail["Document Detail"]
    Sign["Sign Document"]
    SignedCopy["Save signed copy"]
    Settings["Settings"]
    Privacy["Privacy"]
    Paywall["Paywall"]

    Home -->|"Primary Scan"| Scanner
    Home -->|"Import PDF"| Import
    Home -->|"Open document"| Detail
    Home -->|"Settings"| Settings
    Home -->|"Pro-gated action"| Paywall

    Scanner -->|"Cancelled"| Home
    Scanner -->|"Success"| SaveDoc
    Import -->|"PDF selected"| SaveDoc
    SaveDoc --> Ocr
    SaveDoc --> Review
    Ocr -->|"status + text + smart metadata"| Review
    Ocr -->|"status + text + smart metadata"| Detail

    Review -->|"Preview / Share / Print"| Review
    Review -->|"Discard pending scan"| Home
    Review -->|"Save document"| Home
    Review -->|"Premium automation blocked"| Paywall

    Detail -->|"Open PDF"| Detail
    Detail -->|"Share"| Detail
    Detail -->|"Rename / Move / Delete"| Detail
    Detail -->|"Sign document"| Sign
    Detail -->|"Premium action blocked"| Paywall

    Sign -->|"Save signed copy"| SignedCopy
    SignedCopy --> Detail
    Sign -->|"Cancel / Back"| Detail

    Settings --> Privacy
    Settings -->|"Manage saved signature"| Settings
    Settings -->|"Upgrade / restore Pro"| Paywall
    Privacy --> Settings
```

## Screen Roles

### Home / Documents

Home is the document hub:

- scan quickly
- import PDF as a secondary top-navigation action
- search documents
- show quick filters and document views
- show recent documents and folders
- keep the bottom dock focused on the single primary Scan document CTA
- keep folder creation and signing contextual, not as competing Home dock actions
- enter selection mode for bulk actions

Selection mode:

- top bar shows selected count and clear action
- bottom bulk action bar offers Move, Share, Mark to sign, Delete
- Delete stays protected by confirmation or undo behavior
- Free users hit the PDF-signature paywall before signature-only bulk actions

### Scan / Import

Scan uses Google ML Kit Document Scanner through `ScannerClient`.

Flow:

```text
check quota -> open ML Kit -> receive PDF -> save local file -> create document row -> enqueue OCR -> PostScanReview
```

Free users are limited by monthly scanned pages. Pro users get higher per-session
limits and no monthly page limit.

PDF import uses Android file picker and then follows the same save/review path.
On Home, import should stay discoverable from the top navigation and empty-state
secondary CTA rather than competing with the primary bottom Scan action.

### PostScanReview

PostScanReview is a check-decide-save screen:

- inspect the scan or imported PDF
- preview, share, print, or discard before intentional save
- edit document name
- choose or create folder
- see OCR status and recovery actions
- see calm Smart suggestions when available
- save intentionally

OCR runs in the background and must not block the user from saving or discarding.
The 2026-05-24 v3 pass made this screen more preview-led: larger document
preview, compact status/actions and a single pill-shaped sticky save CTA.

### Document Detail

Detail is a maintenance panel, not the main post-scan decision screen:

- preview document
- show name, metadata, folder, category and OCR status
- expose copy OCR text when useful
- offer context-aware primary action
- keep rename, move and share secondary
- keep delete visually separated and protected

The 2026-05-24 v3 pass made Detail more visual and action-led: larger preview,
primary Open PDF / Sign overlay, compact secondary actions, combined OCR card
and separated destructive delete row.

Primary action rules:

- requires signature -> Sign document
- signed copy -> Open signed PDF
- normal document -> Open PDF

### Sign Document

Signing is Pro-only.

Flow:

```text
choose saved signature / scan / gallery -> place signature -> save signed copy -> open signed document detail
```

Rules:

- never overwrite the original PDF
- saved signature is local and private
- temporary handles/guides are UI only and must never be written into the PDF
- signing UI must explain that BeamDocs creates a signed copy and leaves the original unchanged

### Settings

Settings owns global choices:

- theme
- language
- privacy and data explanations
- saved signature management
- analytics opt-out
- Pro status / restore / upgrade entry

Use bottom sheets for long selectors, especially language.

### Paywall

Show Paywall before blocked Pro actions whenever possible:

- scan limit
- PDF signatures
- unlimited folders
- Smart/OCR premium automation
- advanced sort/search value

Paywall should explain outcomes: less typing, faster finding, local signing,
unlimited scanning, Smart Organization, and local-first trust.

## Background Processes

```mermaid
sequenceDiagram
    autonumber
    participant User
    participant Scanner as ML Kit / Import
    participant ScanVM as ScanViewModel
    participant Files as PdfFileManager
    participant DB as Room
    participant Worker as OcrWorker
    participant OCR as ML Kit Text Recognition
    participant Smart as Document Intelligence
    participant UI as Review / Detail

    User->>Scanner: scan or choose PDF
    Scanner->>ScanVM: return PDF Uri
    ScanVM->>Files: copy into app storage
    Files-->>ScanVM: local PDF path + thumbnail
    ScanVM->>DB: create document with OCR pending
    ScanVM->>Worker: enqueue OCR work
    ScanVM->>UI: navigate to PostScanReview
    Worker->>DB: set OCR processing
    Worker->>OCR: extract text locally
    Worker->>Smart: classify, suggest name/folder/category
    Worker->>DB: save OCR text, status and smart metadata
    DB-->>UI: update visible state
```

## Stable Keys

Behavior must use stable IDs and keys:

- `folderId` for folders
- category keys such as `invoice`, `receipt`, `contract`, `tax`, `note`, `other`
- `QuickFilter` values for views and filters
- `PaywallSource` constants for paywall entry context

Do not base model behavior on localized labels.
