package com.rafaelpaula.beamdocs.navigation

import androidx.compose.runtime.Composable
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme

/**
 * PostScan's design (`postscan-b-screen`, `docs/design.md` -> Screen registry): the finished review
 * and the recovery screen of both destinations in `PostScanDestinations.kt`, and the review handoff
 * curtain in `ScanFlowCovers.kt`, render [BeamScreen.PostScan], so the curtain looks exactly like
 * the review it hands over to. Everything they host (sheets, dialogs, snackbars) inherits it.
 * `BeamScreenThemeCallSiteTest` holds that this is the only `BeamScreen.PostScan` wrapper and that
 * it is called exactly three times, each around its pinned callee.
 */
@Composable
internal fun PostScanTheme(content: @Composable () -> Unit) {
    BeamScreenTheme(BeamScreen.PostScan, content)
}
