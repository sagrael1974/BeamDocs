package com.rafaelpaula.beamdocs.navigation

import androidx.compose.runtime.Composable
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme

/**
 * Settings' design (`opcje-b-optin`, `docs/design.md` -> Screen registry): the four Opcje routes of
 * `ShellDestinations.kt` (the tab root, backup, signature and privacy) render [BeamScreen.Settings],
 * and so does the draw-signature dialog the signature destination hosts. Everything they host
 * (sheets, dialogs, snackbars) inherits it. `settings/freeProInfo`, the welcome and the paywall are
 * not wrapped. `BeamScreenThemeCallSiteTest` holds that this is the only `BeamScreen.Settings`
 * wrapper and that it is called exactly four times, each around its pinned route composable.
 */
@Composable
internal fun SettingsTheme(content: @Composable () -> Unit) {
    BeamScreenTheme(BeamScreen.Settings, content)
}
