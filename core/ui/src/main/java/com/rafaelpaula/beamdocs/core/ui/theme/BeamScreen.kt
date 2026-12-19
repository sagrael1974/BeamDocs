package com.rafaelpaula.beamdocs.core.ui.theme

/**
 * The screens that can opt into a design of their own (Redesign B step 2). A screen names its value
 * once, in its single `BeamScreenTheme(BeamScreen.X)` wrapper; `BeamScreenThemeCallSiteTest` holds
 * where each wrapper sits. [Shell] is not a destination: it is the shell's bottom bar, Scan and
 * snackbar host, wrapped only by `ShellTheme` in `:app` (slice 2.3a).
 */
enum class BeamScreen { Start, Folders, Favorites, Folder, DocumentList, PostScan, Detail, Search, Settings, Reminders, FillSign, Shell }

/**
 * The screens that render Redesign B: the only place that decides it. `docs/design.md` -> Screen
 * opt-in (step 2) -> Screen registry lists the same set, and `BeamScreenRegistryTest` holds both equal.
 * A screen slice adds its screen here and to that table together.
 */
internal val RedesignBScreens: Set<BeamScreen> = setOf(
    BeamScreen.Start, BeamScreen.Folders, BeamScreen.DocumentList, BeamScreen.Reminders, BeamScreen.PostScan,
    BeamScreen.Detail, BeamScreen.Search, BeamScreen.Settings, BeamScreen.Shell
)

/** The design [screen] renders: Redesign B for a registered screen, Quiet Professional otherwise. */
internal fun beamDesignFor(screen: BeamScreen): BeamDesign =
    if (screen in RedesignBScreens) BeamDesign.RedesignB else BeamDesign.QuietProfessional
