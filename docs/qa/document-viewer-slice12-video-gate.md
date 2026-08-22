# Document Viewer Slice 12 Video Gate

Date: 2026-07-15

## Build Under Test

- Branch: `codex/document-viewer-flow`
- Commit before: `e9c167b741de80a424b07992d17d2766587fff42`
- Build variant: `debug`
- APK: `app/build/outputs/apk/debug/app-debug.apk`
- APK timestamp: `2026-07-15 22:29:21`
- APK size: `87,870,258` bytes

## Device

- Device: `A065`
- Serial: `7280e13d`
- Android: `16`
- Resolution: `1080x2412`
- Locale: `pl-PL`
- Font scale: `1.0`
- Theme: dark (`cmd uimode night` returned `Night mode: yes`)
- Navigation mode: not programmatically verified during this pass

## Artifacts

Video files were captured with Android `screenrecord` and pulled to `C:\tmp`.
They are intentionally not committed because they are QA artifacts and may show
document content.

- `C:\tmp\beamdocs_slice12_scenario1.mp4` - 720,827 bytes
- `C:\tmp\beamdocs_slice12_scenario2.mp4` - 1,602,531 bytes
- `C:\tmp\beamdocs_slice12_scenario3.mp4` - 1,273,495 bytes
- `C:\tmp\beamdocs_slice12_scenario4.mp4` - 899,771 bytes

## Scenarios Run

- Scenario 1: Start -> first document -> OCR Half -> OCR Expanded -> OCR Half
  -> OCR Collapsed -> Start.
- Scenario 2: Start -> second document -> quick Back -> re-enter second
  document -> Start.
- Scenario 3: Start -> Favorites -> favorite document -> Detail -> Favorites.
- Scenario 4: Start -> document with reminder -> Detail -> OCR -> Start.

## Observations

- Start header showed `Ostatnie dokumenty` without a count suffix.
- Page count was rendered next to the added date on document cards.
- Reminder was rendered in the metadata row, not on the thumbnail.
- Favorite state was rendered on the thumbnail for the favorite document, per
  the later Rafael-approved exception recorded in `AI_LESSONS.md`.
- Detail page indicator was rendered as localized `1 z N` at the top-right of
  the PDF workspace and did not occupy its own layout row.
- OCR collapsed dock sat between PDF workspace and Detail action rail.
- OCR Half opened as one persistent panel with header and scrollable text body.
- Back from open OCR collapsed the panel first; the next Back returned to Start.
- Final UI tree after scenario 4 showed Start selected with bottom navigation
  and Scan FAB visible, and no Detail/OCR subtree visible.

## Acceptance Criteria

- [x] No observed full-screen spinner before Detail content during recorded
  scenarios.
- [x] No observed reminder badge on the document thumbnail.
- [x] Page indicator observed in the top-right Detail workspace position.
- [x] OCR dock did not cover Detail actions in the inspected Detail tree.
- [x] No duplicate OCR chip was present while the OCR panel was open.
- [x] Back behavior collapsed OCR before leaving Detail.
- [x] No duplicate bottom bars observed in final UI tree.
- [x] Final return state restored Start chrome.
- [ ] Full PL/DE x light/dark x 100/150/200% font-scale matrix was not run.
- [ ] 3-button navigation was not verified.
- [ ] Cache-miss, Pending, Processing and Failed OCR states were not forced.
- [ ] Automated 0/25/50/75/100 frame extraction was not completed because
  `ffprobe`, `ffmpeg`, OpenCV, imageio and moviepy were unavailable locally.

## Commands

- `git branch --show-current` -> `codex/document-viewer-flow`
- `git rev-parse HEAD` -> `e9c167b741de80a424b07992d17d2766587fff42`
- `git log -10 --oneline` -> confirmed Slice 11 head:
  `e9c167b7 perf(document-viewer): validate viewer motion performance`
- `.\gradlew.bat :app:assembleDebug --console=plain` -> passed
- `.\gradlew.bat :app:installDebug --console=plain` -> passed
- `adb shell screenrecord ...` -> produced 4 scenario videos

## Known Limitations

This pass is a partial device video gate, not a full final sign-off for Slice 12.
The full matrix still needs manual/device coverage for German, light mode,
150%/200% font scale, 3-button navigation, cache miss and non-ready OCR states.
