package com.rafaelpaula.beamdocs.navigation

import androidx.compose.runtime.Composable
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme

/**
 * The shell's design (step 2 slice 2.3a, `docs/design.md` -> Screen opt-in (step 2), invariant 4):
 * the bottom bar's band and tabs, the floating Scan with its import menu and the shell snackbar host
 * render [BeamScreen.Shell], one design on every tab, and since slice 2.3b the bottom selection bar
 * with its More sheet; since slice 2.3c the four plain scan-flow covers through `ScanCoverSurface`
 * in `ScanFlowCovers.kt`, never the review handoff curtain, which keeps PostScan's design; since
 * Options in B, C1 the App Lock gate, inside `AppLockGate`, and nothing under the gate. It wraps
 * those parts only - never the Scaffold, the `NavHost`, a destination, the navigation rail or the
 * rail's selection actions - so every screen keeps its own design under it.
 * `BeamScreenThemeCallSiteTest` holds that this is the only
 * `BeamScreen.Shell` wrapper and where it is called.
 */
@Composable
internal fun ShellTheme(content: @Composable () -> Unit) {
    BeamScreenTheme(BeamScreen.Shell, content)
}
