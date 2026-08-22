# BeamDocs AI Lessons

Reusable lessons from Rafael's corrections and agent mistakes. Keep this file
short, practical and specific so future agents can apply it before changing
code.

## How To Use This File

- Read this file before starting BeamDocs work.
- When Rafael corrects an agent, add one concise rule here before continuing.
- When an agent catches its own repeated mistake, add one concise rule here
  before continuing.
- Prefer specific, reusable rules over vague reminders.
- Keep lessons scoped to BeamDocs unless the rule is clearly useful across all
  Rafael projects.

## Lessons

- For Compose screen changes, use `android-ui-ux-pro` whenever the work needs
  UX, accessibility, adaptive-layout, or production-readiness judgment.

- When Rafael asks to check, review or assess a UI idea, do not modify code
  until he explicitly asks to add, change or implement it.
- Selected bottom navigation tabs need structural affordance, such as the
  bottom-nav selected container, not only selected icon/text color.
- Foldery helper hints after real folder content should stay secondary or be
  omitted; do not make creating more folders look like the next primary task.
- Form validation errors in sheets should appear only after user intent, such
  as submit or blur; do not show empty-field errors on first render.
- Empty folder detail states should not repeat the folder name from the app bar
  or show sort/search-result chrome; use folder/document semantics and a useful
  navigation CTA.
- Treat an approved implementation plan as a checklist, not guidance: do every
  step and every verification item in scope, and explicitly report any item
  that cannot be completed instead of skipping or silently substituting it.
- When Rafael asks to review whether a whole plan was implemented, review every
  slice and acceptance criterion from the plan, not only the latest handoff or
  most recent commit.
- When a plan's main deliverables are new files, do not finish with them only
  untracked; either stage scoped deliverables when requested or explicitly call
  out that `git diff` will not show them.
- When a token-driven HTML mirror has a theme toggle, update every CSS alias
  consumed by the page, not only the canonical token variables.
- A failing verification gate is part of the active task: diagnose and repair the scoped cause before reporting completion; do not merely label it unrelated or defer it without Rafael's explicit approval.
- If targeted tests fail because their harness drifted from current contracts, fix the harness in the same verification pass instead of treating it as out-of-scope.
- Before changing BeamDocs code or UI, read the relevant source-of-truth docs
  from `AGENTS.md` and follow existing architecture, privacy and UI-system
  patterns.
- For debugging, inspect logs, failing commands and local context first; do not
  make random trial-and-error changes.
- For mobile UI, prioritize premium spacing, hierarchy, accessibility and touch
  ergonomics over flashy visual ideas.
- Overlay icons on thumbnails or document previews need a contrast-safe
  backdrop and must use semantic BeamDocs tokens, not ad hoc or nearby colors.
- Saved-document cards need explicit visual separation from the app canvas in
  both themes. In dark mode, use the established tonal surface contrast rather
  than a default decorative frame; retain semantic borders for selected and
  accessibility-focused states.
- Document thumbnails inside saved-document cards need their own visible
  radius. Use the dedicated subtle border in light mode; in dark mode, rely on
  the established tonal contrast and keep the default thumbnail frameless.
- Trailing actions on document cards must share one alignment grid; favorite,
  menu and similar 48dp targets should not mix top and center anchoring.
- When two trailing document-card actions sit side by side, render them in one
  shared row with one vertical alignment instead of separate overlay children.
- If trailing document-card actions still look misaligned, move them into the
  card's main content row instead of trying more overlay offsets.
- For visually sensitive trailing menu icons, use an explicit 48dp action slot
  with centered icon content instead of relying on default `IconButton` optics.
- Do not increase saved-document card height to fix trailing menu alignment;
  keep the card compact and align the action slot relative to the content row.
- Empty, helper and low-content states near document lists must not mimic
  document-card silhouettes; differentiate them with inset, shape, border or
  surface treatment.
- When preserving an existing visual value that has no exact design-system
  match, add a named semantic token instead of leaving a local hardcoded value.
- Document metadata rows must give pills, inline icon+text indicators and
  icon-only states the same height contract; do not fix optical misalignment
  with offsets.
- Short mobile action labels must be localization-safe. Prefer compact verbs
  such as `Przypomnij` over long literal labels like `Dodaj przypomnienie`.
- Navigation code must not assume the Home/Documents back stack entry exists
  after process restore or direct top-level entry; guard `getBackStackEntry`.
- Selection chrome belongs to the route owner, not to a shell-wide Boolean:
  publish the owner-scoped contract through `SideEffect` and let cleanup clear
  only matching owners, so a disposed route cannot hide a newer route's chrome.
- Saved-document cards must not use `primary`/teal for passive status or folder
  metadata icons; use neutral metadata tokens for folders and semantic
  time/status tokens for reminders.
- Thumbnail status markers must name one clear semantic state before choosing
  icon/color; saved reminders use the deadline/reminder visual language, not a
  generic clock or decorative accent color.
- When a saved-document title may contain a Smart Naming document date, label
  any separate scan/import date explicitly so the UI does not create a false
  date conflict.
- In saved-document metadata rows, do not use similar neighboring icons for
  different concepts; folder/category can use a folder pill, while page count
  should remain a distinct textual metadata value.
- Do not fix uneven saved-document card heights by reserving extra title
  lines; keep the shared PDF card compact unless a slice explicitly defines a
  taller variant.
- Do not reintroduce `Do podpisu`/to-sign shortcuts into Foldery or Action
  Center; signing is no longer a Foldery action-center function.
- Favorite stars need their own muted cool olive-gold semantic token; do not
  reuse orange or primary mint for favorite state.
- Saved-document PDF thumbnails should visually balance the three-line card text
  block without increasing card height; use the shared document-card thumbnail
  token around 76dp with compact 8dp vertical padding, not legacy 56-64dp
  sizing with roomy padding.
- When changing card dimensions, update any derived min/max height math in the
  same pass and guard `coerceIn` calls so layout ranges cannot become empty.
- On the Foldery screen, document-filter chips must make their scope clear; do
  not let labels like `Wszystkie` or `Ostatnie` read as folder filters.
- On the Foldery redesign, the filter/sort control belongs next to the search
  field; do not add or leave a second filter/sort chip in the `Wszystkie
  foldery` section header.
- On the Foldery smart rail, never let the last navigation chip clip at the
  screen edge without an affordance; fit the three primary chips or show a clear
  scroll/fade/peek signal.
- Do not put the 48dp minimum touch target directly on the visible Foldery
  AssistChip container; keep the chip visually slim and let the touch area live
  outside the visible shape.
- The three Foldery smart-rail labels must remain fully readable; use a clear
  scroll affordance or wrapping before ellipsis for `Dokumenty`, `Ostatnie` and
  `Nieprzypisane`.
- On Foldery, secondary navigation/selection controls such as smart-rail chips
  and sort controls should share one outline-pill visual family; reserve filled
  treatment for real primary CTAs.
- On saved-document cards, do not prevent metadata wrapping by forcing folder
  names into aggressive truncation; first reduce passive status indicators such
  as the favorite star so they do not steal row width.
- Document action menus should use one shell-level scrim across top-level
  screens; do not implement one-off list-local scrims that exclude bottom nav
  or only work on Start.
- `BeamTopLevelSearchButton` only uses its title-alignment offset on headers
  with a subtitle; single-line headers such as Foldery must opt out with
  `alignWithTitle = false` so the search target stays vertically centered.
- When the global Scan FAB is visible on document top-level screens, keep the
  same visual size; hide it on first-start empty Home, Foldery and Settings.
- Coachmark copy should explain the exact gesture or action in plain product
  language; avoid vague or cute phrasing such as "also here".
- In OCR text panels, do not repeat a successful `Tekst wykryty` status in the
  header; `Rozpoznany tekst` plus the word count is enough for OCR DONE.
- OCR text panels should keep recognized text as the main object and move
  share/copy/retry into a compact bottom toolbar.
- Hide the OCR preview chip while the OCR panel is open; once the panel is
  visible, the chip is redundant and competes with the document preview.
- OCR panel share/copy/retry actions should sit as a low, compact bottom rail
  aligned with BeamDocs navigation ergonomics, not as a tall card floating high
  above the bottom edge.
- Do not show the Smart Organization summary card inside the OCR text panel;
  use that vertical space for the recognized text container.
- In Detail, the OCR result should read as a light document section, not a
  heavy modal bottom sheet; avoid nested panel/card/chrome layers.
- When tuning Detail OCR proportions, adjust both the OCR section fraction and
  the preview's minimum height; otherwise the preview can stay too tall.
- OCR panel action rails need clear separation from the text surface and should
  use the same height rhythm as BeamDocs bottom navigation: about 20-24dp above
  actions, a bottom-nav shell-height action area, and centered 50dp action
  targets.
- If an OCR action rail looks too high, check the Detail panel's parent bottom
  padding/anchor before changing only the button height; a padded parent keeps
  the rail visually stuck in the same place.
- Retrying OCR from the Detail OCR panel must keep the user in the OCR panel;
  preserve the previous text visually during `PENDING`/`PROCESSING` and show a
  subtle in-panel loading state instead of navigating back to Detail.
- Even when Detail OCR is rendered as a lightweight section instead of a modal
  sheet, it still needs a drag-down dismiss gesture so users can close it like a
  bottom panel without hunting for a close button.
- Detail OCR needs a subtle top-edge drag affordance and must remain composed
  during close animation; otherwise the panel disappears abruptly instead of
  sliding down and restoring the preview smoothly.
- Detail OCR entry must read as an explicit action, not a passive status chip;
  use clear copy such as "Show recognized text" with word count and an affordance.
- Static folder/type/OCR metadata does not fit the main Detail screen for now;
  do not re-add a metadata card or strip there without a new approved layout.
- If Rafael explicitly asks for favorite status on saved-document thumbnails,
  render it as a tiny filled gold star directly on the PDF thumbnail, without
  a circle, background surface or separate badge.
- Saved-document favorite status is intentionally allowed on the thumbnail
  when that later product decision supersedes an older slice plan.
- A collapsed OCR dock in Detail must be physically bounded to the dock slot;
  do not reserve an empty spacer while a full-height OCR panel remains visible
  as a bottom overlay.
- OCR panel anchors describe the panel's top edge; a bounded collapsed dock
  must be laid out from the top before applying that offset, not bottom-aligned.
- Long-lived Compose effects that synchronize draggable anchors back to route
  state must read the latest position/callback via `rememberUpdatedState`;
  otherwise returning to `Collapsed` can be ignored as a stale initial value.
- Saved-document tap-to-Detail/viewer paths must not resolve readable
  thumbnails on the critical path; keep PDF warmup/detail record loading
  preview-first and defer thumbnail materialization to list/post-scan surfaces.
- PDF renderer/session close work must not run on the navigation/main path;
  dispatch close operations through the repository IO dispatcher before popping
  back to Home or switching documents.
- Saved-document Detail must enter like a lightweight shell, not like a PDF
  loading gate: avoid artificial route-entry fades/delays and start PDF warmup
  on press before the click navigation when practical.
- Document Detail preview placeholders must stay visually quiet during entry
  and exit; do not show a large centered PDF icon that can flash before the
  real page bitmap appears.
- A visually quiet Document Detail placeholder also means no standalone gray
  page surface before the PDF bitmap; keep the preview slot neutral until a
  thumbnail, error or rendered page is actually available.
- Detail bottom docks that should match bottom navigation width must live in
  the same full-width shell slot; do not nest them inside Detail content
  horizontal padding and then add another shell inset.
- Document Detail opening placeholders must use the same page geometry,
  aspect ratio and inner padding as the final PDF workspace; do not cap the
  opening thumbnail to a smaller decorative max width.
- Do not run PDF validation or page-format inspection for hidden or currently
  unavailable Detail actions during route entry; defer that secure-readable
  work to the explicit action that needs it.
- When Document Detail enters without an active shared-element animation, do
  not retain or fade the previous list bottom shell/FAB; it can read as a late
  bottom-nav load over the Detail dock.
- Detail opening state must render a real bottom dock placeholder with the
  final dock geometry; an empty spacer makes the bottom rail appear as the last
  component even when layout space is reserved.
- Obsidian/Mint/Indigo fixes must preserve color semantics before surface drama:
  PRO/OCR/Smart use Indigo accents on neutral surfaces, primary CTAs stay Mint,
  passive folders stay neutral, and due-date attention uses Amber.
- In light mode, ordinary Home/Favorites/Settings/Foldery cards should default
  to white surfaces with the subtle `outlineVariant` border; reserve
  `outlineStrong` for focused controls, active inputs and important states.
- `Nieprzypisane` is a normal fresh-document state, not automatically a
  warning; use Amber only when an unfiled document has aged into an attention
  state or when a due-date/reminder is near or overdue.
- Detail bottom-rail actions are peers. A saved reminder should use a compact
  Amber/reminder indicator, not a large Mint selected container that reads as a
  primary CTA or active mode.
- Sort/filter sheets must keep control semantics stable: single-choice sorting
  uses radios in every state, while multi-select filters use checkboxes.
- Empty states should expose one primary next action; hide duplicate utility-bar
  actions that do the same thing until real content exists.
- Bottom navigation style must be explicit: do not infer a floating rounded
  shell when Rafael expects a normal full-width bottom bar anchored to the
  bottom inset.
- Settings grouped rows should separate with tiny tonal spacing between row
  tiles, not with visible divider lines inside one continuous card.
- Search icon actions that reveal an inline search field need an explicit
  expanded/open state; do not make field visibility depend only on text-field
  focus.
- Top-level inline search screens that render their own brand/header must keep
  the Scaffold top bar suppressed while the inline query is active, not only in
  the default dashboard or empty state.
- Shell-owned empty-state flags from one top-level route must be route-gated or
  cleared when leaving that route; otherwise hidden Scan/FAB state can leak into
  other top-level destinations.
- Do not use one low page-count limit for every PDF operation: lightweight
  import/viewer acceptance can allow more pages than OCR, scanning or signing
  rasterization.
- A per-operation page cap that *rejects* accepted documents surfaces to the
  user as a bogus terminal FAILED with a retry that can never succeed. Prefer
  head-capping OCR (recognize the first `MAX_OCR_PAGES` pages, report the rest
  as not covered) over rejecting, and never mark a document FAILED when some
  pages produced usable text — a mid-OCR page error should degrade to a normal
  DONE result carrying the text that succeeded.
- Avoid pasted typographic separators in Settings copy when ASCII works; a
  middle dot can surface as `Â·`/mojibake on device.

- Do not count Kotlin declarations with regex or hand-rolled bracket depth. The
  architecture gate's parameter counter over-counted on a trailing comma and
  under-counted whenever a function-type `->` was read as a closing generic
  bracket. Parse with PSI instead. Two gotchas: `kotlin-compiler-embeddable`
  relocates IntelliJ classes to `org.jetbrains.kotlin.com.intellij.*`, and
  `KtPsiFactory` rejects `\r`, so normalize line endings before creating a file.
