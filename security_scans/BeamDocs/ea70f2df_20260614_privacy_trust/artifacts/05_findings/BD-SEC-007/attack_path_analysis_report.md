# BD-SEC-007 Attack Path

Attack path:
1. User backgrounds BeamDocs while a top-level tab with document metadata is visible.
2. The route is not covered by `FLAG_SECURE`.
3. Android may capture the task snapshot before the app is locked on next foreground.
4. Recents can expose titles, thumbnails, folder names or due-date metadata to someone with physical access.

Counterevidence: sensitive task routes are protected and App Lock blocks interaction on return. The remaining issue is snapshot confidentiality of top-level metadata.

Severity: low / P3. Final decision: reportable.
