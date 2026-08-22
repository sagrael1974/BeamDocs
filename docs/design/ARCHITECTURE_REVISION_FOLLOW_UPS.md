# Architecture revision follow-ups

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
