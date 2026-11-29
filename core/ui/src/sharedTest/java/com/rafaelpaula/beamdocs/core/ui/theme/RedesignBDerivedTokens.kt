package com.rafaelpaula.beamdocs.core.ui.theme

/**
 * The values of `docs/design.md` -> `redesignB` that carry a `# derived (F1|F2|F3)` mark: they were
 * not set on the design canvas, and Rafael confirms them on the F4b token sheet. Test code only:
 * `RedesignBDerivedTokensSyncTest` holds this list equal to the marked lines of the document, and the
 * token sheet draws every entry once, so a mark added to or dropped from the document fails a test
 * instead of silently leaving the sheet. A path is the YAML key path below `redesignB` without the
 * `foundation` group: `colors.<mode>.<role>`, `folders.<mode>.<folder>`,
 * `typography.<style>.lineHeight` and `rounded.<token>`.
 */
internal object RedesignBDerivedTokens {
    enum class Origin { F1, F2, F3 }

    data class Entry(val path: String, val origin: Origin)

    val entries: List<Entry> = listOf(
        // colors.light
        Entry("colors.light.surface-dim", Origin.F1),
        Entry("colors.light.surface-highest", Origin.F1),
        Entry("colors.light.text-muted", Origin.F1),
        Entry("colors.light.text-disabled", Origin.F1),
        Entry("colors.light.outline-strong", Origin.F1),
        Entry("colors.light.primary-label", Origin.F1),
        Entry("colors.light.secondary", Origin.F1),
        Entry("colors.light.on-secondary", Origin.F1),
        Entry("colors.light.success", Origin.F1),
        Entry("colors.light.on-success", Origin.F1),
        Entry("colors.light.success-container", Origin.F1),
        Entry("colors.light.on-success-container", Origin.F1),
        Entry("colors.light.warning", Origin.F1),
        Entry("colors.light.badge-deadline-content", Origin.F1),
        Entry("colors.light.inverse-primary", Origin.F1),
        Entry("colors.light.snackbar-message", Origin.F1),
        Entry("colors.light.snackbar-dismiss", Origin.F1),
        Entry("colors.light.last-scan-tile-container", Origin.F1),
        Entry("colors.light.last-scan-tile-content", Origin.F1),
        Entry("colors.light.favorites-counter-container", Origin.F1),
        Entry("colors.light.favorites-counter-content", Origin.F1),
        // colors.dark
        Entry("colors.dark.surface-lowest", Origin.F1),
        Entry("colors.dark.surface-bright", Origin.F1),
        Entry("colors.dark.surface-dim", Origin.F1),
        Entry("colors.dark.surface-alt", Origin.F1),
        Entry("colors.dark.surface-highest", Origin.F1),
        Entry("colors.dark.text-muted", Origin.F1),
        Entry("colors.dark.text-disabled", Origin.F1),
        Entry("colors.dark.primary-pressed", Origin.F1),
        Entry("colors.dark.focused-border", Origin.F1),
        Entry("colors.dark.secondary", Origin.F1),
        Entry("colors.dark.on-secondary", Origin.F1),
        Entry("colors.dark.success", Origin.F1),
        Entry("colors.dark.on-success", Origin.F1),
        Entry("colors.dark.success-container", Origin.F1),
        Entry("colors.dark.on-success-container", Origin.F1),
        Entry("colors.dark.warning", Origin.F1),
        Entry("colors.dark.overdue-pill-container", Origin.F1),
        Entry("colors.dark.overdue-pill-content", Origin.F1),
        Entry("colors.dark.overdue-card-outline", Origin.F1),
        Entry("colors.dark.on-error", Origin.F1),
        Entry("colors.dark.inverse-primary", Origin.F1),
        Entry("colors.dark.snackbar-message", Origin.F1),
        Entry("colors.dark.snackbar-action", Origin.F1),
        Entry("colors.dark.snackbar-dismiss", Origin.F1),
        // folders.dark
        Entry("folders.dark.bez-folderu", Origin.F1),
        // typography
        Entry("typography.display-medium.lineHeight", Origin.F2),
        Entry("typography.display-small.lineHeight", Origin.F2),
        Entry("typography.headline-medium.lineHeight", Origin.F2),
        Entry("typography.title-small.lineHeight", Origin.F2),
        Entry("typography.body-large.lineHeight", Origin.F2),
        Entry("typography.body-small.lineHeight", Origin.F2),
        // rounded
        Entry("rounded.sm", Origin.F3),
        Entry("rounded.md", Origin.F3)
    )

    /** The entries a sheet in the given mode shows: that mode's colours and folders, plus every style and radius. */
    fun forMode(dark: Boolean): List<Entry> {
        val mode = if (dark) "dark" else "light"
        return entries.filter { it.path.startsWith("colors.$mode.") || it.path.startsWith("folders.$mode.") || it.origin != Origin.F1 }
    }
}
