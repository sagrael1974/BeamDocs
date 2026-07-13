# BeamDocs Screen Flow Findings

Status: Slice 5 emulator capture plus atlas cleanup. Core flow manifest is expanded for
`Start -> Scan/Import -> PostScanReview -> Save -> Detail`; Slice 2 adds the
Document Management grid; Slice 3 adds the Detail Actions flow lane; Slice 4
adds the Settings / Trust / Pro grid; Slice 5 adds a selective priority State
Matrix for dark mode plus German 150%/200% large-font risk checks. Cleanup
reuses existing canonical screenshots for duplicate Core Flow states instead of
leaving false missing cards.

## P0

- None found in captured app-owned Slice 1 state.

## P1

- `matrix_settings_de_light_150`, `matrix_foldery_de_light_150`,
  `matrix_settings_de_dark_200`, `matrix_start_populated_de_dark_200` and
  `matrix_detail_de_dark_200`: German large-font matrix capture triggered
  Android "System UI isn't responding" / "BeamDocs isn't responding" dialogs
  while switching or navigating through 150%/200% stress states. This needs a
  focused large-font performance/stability pass before treating DE 150-200%
  matrix coverage as clean. These entries are tagged `recapture` in the atlas.

## P2

- `core_scan_launch_pl_light`: scan handoff stopped in Google Play services on
  a "Downloading updates to Google Play services..." screen. This blocks
  PostScanReview capture on the current emulator until ML Kit / Play services
  modules are ready.
- `core_fab_import_capsule_pl_light`, `core_post_scan_review_ready_pl_light`,
  `core_post_scan_details_sheet_pl_light`, `core_folder_picker_pl_light`,
  `core_discard_confirmation_pl_light` and `core_save_return_start_pl_light`:
  these remain true missing PNGs because they require a stable completed
  scan/import review fixture.
- `doc_folder_drilldown_all_pl_light`: captured the `Dokumenty` smart-rail
  drill-down as a surrogate because the emulator has no custom folder. A seeded
  custom-folder state is still needed for true folder-specific drill-down QA.
- `doc_reminder_marker_pl_light`: reminder marker remains pending because no
  saved due-date fixture was available and this slice avoided creating extra
  document-management state.
- `detail_signature_setup_pl_light`, `detail_signature_placement_pl_light` and
  `detail_signed_copy_result_pl_light`: signing setup, placement and signed-copy
  result remain pending because the current emulator run is Free-tier and the
  sign entry correctly opens the Pro paywall.
- `settings_paywall_scan_limit_pl_light`: captured from the Settings Pro card,
  not from a real exhausted scan-limit event. A true scan-limit paywall still
  needs a quota fixture if that exact source copy matters.
- Slice 5 matrix is intentionally selective. PostScanReview and true Pro
  signature placement remain pending for matrix coverage because the emulator
  still lacks a stable completed scan/import review fixture and no test
  signature fixture was created.

## Good Enough

- `core_start_empty_pl_light`: captured in Polish, light theme, free tier on
  Pixel 9 emulator.
- `core_start_populated_pl_light` and `core_fab_visible_pl_light`: covered by
  reusing `doc_start_populated_recent_pl_light`, because that canonical
  populated Start screenshot already shows the Scan FAB with non-sensitive test
  data.
- `core_import_pdf_entry_pl_light`: captured as Android DocumentsUI boundary
  after tapping `Importuj PDF`.
- `core_scan_launch_pl_light`: captured as closest stable system boundary after
  tapping `Skanuj dokument`.
- `core_detail_preview_pl_light`, `core_detail_ocr_text_pl_light` and
  `core_detail_overflow_pl_light`: covered by reusing the corresponding
  Detail Actions captures.
- `doc_start_populated_recent_pl_light`: captured Start with one non-sensitive
  emulator test document, showing the shared saved-document card contract.
- `doc_search_open_pl_light` and `doc_search_empty_result_pl_light`: captured
  the document search shell and empty-result reset CTA.
- `doc_card_menu_pl_light` and `doc_multi_select_pl_light`: captured
  per-document actions and long-press selection behavior.
- `doc_foldery_root_pl_light`, `doc_foldery_search_pl_light`,
  `doc_folder_drilldown_all_pl_light` and `doc_unassigned_list_pl_light`:
  captured Foldery root/search and list drill-down states.
- `doc_favorites_empty_pl_light`, `doc_favorites_populated_pl_light` and
  `doc_favorite_state_menu_pl_light`: captured Ulubione before/after marking
  the test document as favorite and the state-specific removal action.
- `detail_default_pl_light` and `detail_pdf_workspace_pl_light`: captured the
  preview-first Detail workspace, page indicator, floating Text action and
  three primary action tiles.
- `detail_ocr_viewer_pl_light`: captured OCR/Text entry from Detail using the
  emulator test document only.
- `detail_share_entry_pl_light`: captured the closest stable share boundary
  after tapping `Udostępnij`.
- `detail_reminder_sheet_pl_light`: captured Detail reminder entry without
  saving a due date.
- `detail_overflow_sheet_pl_light`, `detail_move_folder_sheet_pl_light`,
  `detail_document_info_sheet_pl_light` and
  `detail_delete_confirmation_pl_light`: captured secondary actions and the
  destructive confirmation boundary without committing changes.
- `detail_sign_entry_pl_light`: captured Free-tier signing paywall boundary
  from Detail.
- `settings_main_pl_light`: captured Settings main as a calm configuration
  surface with Pro, appearance, language, document, signature and backup
  entries.
- `settings_appearance_selector_pl_light` and
  `settings_language_selector_pl_light`: captured selectors without changing
  theme or locale.
- `settings_signature_settings_pl_light`: captured saved-signature settings
  without creating or importing a signature.
- `settings_privacy_app_lock_pl_light` and
  `settings_document_protection_pl_light`: captured privacy/trust surfaces,
  including the local-processing trust copy and debug-only QA controls.
- `settings_backup_data_pl_light`, `settings_manual_backup_entry_pl_light` and
  `settings_restore_entry_pl_light`: captured backup/restore surfaces without
  selecting a folder, creating a backup or launching restore.
- `settings_paywall_scan_limit_pl_light` and
  `settings_paywall_signing_pl_light`: captured Pro/paywall entries from
  Settings and Signature settings.
- `settings_pro_active_state_pl_light`: captured with the debug-only Pro QA
  toggle temporarily enabled, then turned off again.
- `matrix_settings_pl_dark`, `matrix_start_populated_pl_dark`,
  `matrix_foldery_pl_dark`, `matrix_detail_pl_dark` and
  `matrix_paywall_pl_dark`: captured Polish dark 100% variants for dark-depth
  comparison.
- `matrix_start_populated_de_light_150`: captured a clean German 150% Settings
  screen after switching language/font scale; the filename reflects the
  attempted Start target, while the manifest records the actual screen.
- `matrix_settings_de_light_150`, `matrix_foldery_de_light_150`,
  `matrix_settings_de_dark_200`, `matrix_start_populated_de_dark_200` and
  `matrix_detail_de_dark_200`: retained as ANR boundary evidence, not clean
  app-owned matrix captures.

## Capture Notes

- Reference device: Pixel 9 Android emulator, serial `emulator-5554`.
- Physical capture size: 1080x2424 px, density 420 dpi, about 411dp logical
  width. This is wider than the original 360dp target, so future 360dp captures
  should be marked as a separate baseline.
- BeamDocs language was switched from `System (default)` to `Polski` before the
  app-owned Start capture.
- Empty Home intentionally owns the primary actions (`Skanuj dokument`,
  `Importuj PDF`), so the global FAB and import capsule need a populated
  library state.
- Pending Slice 1 frames now require a stable scan/import review fixture:
  FAB import capsule, PostScanReview ready, details sheet, folder picker,
  discard confirmation and save return. Populated Start, FAB visible, Detail
  preview, Detail OCR/Text and Detail overflow are intentionally covered by
  reused canonical captures elsewhere in the atlas.
- Slice 2 used the existing emulator test document `Scan 2026-07-12 08-42`;
  this is a generic generated title and no OCR text, file path, SAF URI or
  personal document content was recorded.
- Slice 2 changed emulator state by marking that test document as favorite so
  Ulubione populated and favorite-state menu could be captured.
- Slice 3 did not confirm delete, did not move the document, did not save a
  reminder and did not create a signature. The only persistent emulator state
  from prior atlas work remains the favorite flag on the generic test document.
- Slice 4 did not change theme, language, backup folder, restore source,
  screenshot-protection state or saved signature. It temporarily enabled the
  debug-only Pro QA toggle only for `settings_pro_active_state_pl_light`, then
  confirmed it was off again by UI tree.
- Slice 4 used screenshot QA allowance for Signature settings, Backup/Data and
  Restore screens protected by secure-window behavior. Rafael later changed the
  toggle manually so the Signature settings capture could be corrected from a
  black secure-window PNG to a visible QA screenshot.
- Slice 4 manual backup and share-like backup picker states are system
  boundaries. Do not choose a real personal folder or file when expanding the
  atlas unless it is a controlled QA fixture.
- Slice 5 temporarily changed app theme, app language and Android font scale
  for matrix captures. The emulator was restored to Polish, light theme and
  100% font scale after capture; the persistent test document/favorite state
  was otherwise left unchanged.
- Slice 5 did not create new documents, reminders, folders, backups, restores,
  signatures or purchases. German 150%/200% captures used the existing generic
  test document only.
- Share is captured as a boundary state. Do not select a real share target when
  building the atlas unless the target is a controlled QA fixture.
- Pro signing screens require a test entitlement or fixture and must not use a
  personal signature image.
- Do not record raw document titles, OCR text, SAF URIs, file paths or other
  sensitive content in findings. Use manifest IDs and screenshot filenames.
