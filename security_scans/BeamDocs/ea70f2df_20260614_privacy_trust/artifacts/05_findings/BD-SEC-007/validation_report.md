# BD-SEC-007 Validation

Finding: top-level document metadata can be captured in recents/background snapshots.

Rubric:
- [x] Sensitive source: document titles, thumbnails, folder/reminder metadata on top-level tabs.
- [x] Broken control: secure window policy excludes top-level routes.
- [x] Sink: Android background/recents snapshots.
- [x] Impact: metadata exposure despite App Lock expectations.
- [x] Counterevidence checked: Detail/PostScan/Sign/Backup/Signature routes are protected.

Evidence: `BeamSecurityPolicy.kt:24-30` lists secure routes and excludes `documents`, `folders`, `documents/reminders`; `NavGraph.kt:194-198` records background state on stop rather than preemptively hiding top-level UI.

Disposition: reportable. Confidence: medium.
