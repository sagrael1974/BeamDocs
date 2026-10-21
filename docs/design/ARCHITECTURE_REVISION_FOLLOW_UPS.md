# Architecture revision follow-ups

**Status (docs audit 2026-10-21):** backlog named on 2026-09-03. Check each item
against the code before starting it.

These are named backlog items, deliberately outside the completed architecture
revision plan.

1. **Derived OCR cache retention** — decide whether the write-only
   `document_ocr_derived_caches` table should be retained, regenerated or
   removed. Preserve encrypted-artifact cleanup on any removal path.
2. **Smart-name privacy note** — decide with Rafael whether
   `smart_name_privacy_note` belongs in PostScan or should be removed with its
   localized keys.
3. **SAF token/URI boundary** — move the remaining feature-settings conversion
   of a persisted SAF token into the backup/platform boundary without exposing
   a raw URI to feature state or JVM-facing APIs.
4. **Constructor dependency count** — seven classes sit at the 8/8 injected
   parameter limit, `DocumentsViewModel` among them. This is a standing rule
   rather than a task: split one **only** when a concrete slice needs an eighth
   dependency, never pre-emptively. A class on the `PrivacyLoggingStaticTest`
   path list must be edited there in the same commit, or the leak patterns stop
   watching it.
