# BeamDocs Architecture

BeamDocs is an Android-only, local-first document app built with Kotlin,
Jetpack Compose and a modular Gradle structure. This file is the high-level map.
Detailed implementation rules live in `BeamDocs_Development_Rules.md`.

## Product Boundary

BeamDocs owns local scanning, import, OCR, organization, signatures, backup and
restore for user documents. It must not introduce cloud document processing,
required accounts, tracking SDKs or broad storage permissions without an
explicit product decision.

## Module Families

- `:app` - composition root: application class, activity, root navigation,
  app-level Hilt aggregation, WorkManager wiring and shell orchestration.
- `:core:*` - reusable platform, privacy, storage, scanner, security, settings,
  navigation-contract and UI foundations.
- `:domain:*` - JVM-safe product contracts and pure domain logic.
- `:data:*` - Room, DataStore, WorkManager, SAF, OCR, backup and signature
  implementations behind domain/core contracts.
- `:feature:*` - Compose routes, screens, ViewModels and feature-local UI.
- `:ui:document-contract` - shared document presentation contracts used by
  multiple document-facing features.
- `:ui:pdf-viewer` - the shared PDF page surface (`PdfWorkspaceContent` and
  `PdfViewerUiState`) that document detail and the full-screen viewer both
  render. Session lifetime, rendering and file access stay in `:core:storage`
  and the host feature; this module only draws the state it is handed.
- `:ui:signing-contract` - the in-place signing surface a host screen sees
  (`InPlaceSigningUi` / `InPlaceSigningSession`). `:feature:document` hosts
  signing through it, `:feature:signatures` implements it and `:app` binds the
  two, so neither feature depends on the other.
- `:test-utils:*` - shared test helpers only. Production modules must not
  depend on them.

## Dependency Direction

The intended direction is:

```text
app -> feature/data/core/domain/ui-contract
feature -> domain/core/ui-contract
data -> domain/core
domain -> domain/core-common-style JVM-safe contracts only
core -> lower-level core or external platform libraries as owned by that module
ui-contract -> domain/core UI-facing contracts, not app/data/feature impls
```

Forbidden production edges include:

- domain -> app/data/feature/ui
- data -> app/feature
- feature -> app/data/feature
- core -> app/data/feature/ui-contract
- ui contract -> app/data/feature implementations

`ModuleDependencyDirectionTest` is the mechanical gate for these rules.

## Key Boundaries

- Presentation must not access Room, raw file APIs, Keystore, BillingClient,
  ML Kit, WorkManager or `ContentResolver` directly.
- ViewModels reduce state and call use cases/repositories. They must not persist
  raw URI/path/password/OCR values in navigation args, `SavedStateHandle` or
  debuggable UI state.
- Domain code should use stable IDs, typed errors, policies and repository
  contracts. Domain modules stay JVM-only.
- Data/platform code owns Android APIs, Room, DataStore, SAF, FileProvider,
  storage, OCR adapters, WorkManager, billing, crypto and backup internals.
- Core UI owns shared tokens/components and must not gain feature business
  logic.
- One feature never calls another directly. When a feature must host UI owned by
  another (document detail hosting in-place signing), the shared surface goes
  into a `:ui:*-contract` module and `:app` binds the implementation into the
  composition.

## Permanent Gates

- `ModuleDependencyDirectionTest` - dependency direction, package ownership,
  release entitlement bypasses and ViewModel platform-boundary checks.
- `PrivacyLoggingStaticTest` - direct Timber and privacy-sensitive logging
  patterns.
- Privacy/config tests - manifest, FileProvider, secure storage and billing
  release boundaries.
- Targeted domain/data tests - OCR, Smart Recognition, backup/restore, storage,
  signatures and UI model contracts.

## Change Strategy

Prefer small, compiling slices. Do not combine data model changes, backup
format changes, storage encryption, App Lock, billing, navigation or visual
redesign in one change unless Rafael explicitly scopes that integration.
