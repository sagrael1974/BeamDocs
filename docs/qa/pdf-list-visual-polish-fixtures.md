# PDF list visual-polish fixtures

The canonical Stage 0 synthetic document matrix lives in
[`PDF_LIST_VISUAL_POLISH_PLAN.md`](../codex/PDF_LIST_VISUAL_POLISH_PLAN.md).
Use its stable IDs (`today-short`, `today-long`, `yesterday`, `month-boundary`,
`year-boundary`, `future`) when adding list/card fixtures or synthetic device
data. Values must stay fictitious and must not contain document titles, OCR,
paths, signatures or other data copied from a device.

## Document-list polish and naming baseline

Slice 0 of `DOCUMENT_LIST_POLISH_AND_NAMING_PLAN.md` reuses the stable IDs and
adds the following presentation-only conditions. They are not Room rows or
document files; use deterministic fake thumbnail providers where a renderer is
needed.

| Fixture | Stable ID | Required condition |
| --- | --- | --- |
| short title | `today-short` | Short neutral title, normal thumbnail. |
| long title | `today-long` | Long neutral title and folder; wraps without personal data. |
| signed copy | `future` | Signed-copy status; logical title has no extension/suffix. |
| reminder | `yesterday` | One future due-date status. |
| favorite | `month-boundary` | Favorite marker. |
| missing thumbnail | `year-boundary` | No thumbnail available; fallback is visible. |

Run the same six conditions in light and dark themes. Keep any captured image
outside Git and record only device metadata and pass/fail observations in the
active plan or QA report.
