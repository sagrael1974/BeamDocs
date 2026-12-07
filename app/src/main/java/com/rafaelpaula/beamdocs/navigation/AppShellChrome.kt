package com.rafaelpaula.beamdocs.navigation

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.core.ui.components.BeamSnackbarHost
import com.rafaelpaula.beamdocs.core.ui.components.stableNavigationBarsBottom
import com.rafaelpaula.beamdocs.core.ui.components.stableNavigationBarsPadding
import com.rafaelpaula.beamdocs.core.ui.layout.isWideCompactHeightWindow
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.rememberBeamReducedMotionEnabled

/**
 * Whether the shell's tabs stand in a navigation rail rather than along the bottom: the same
 * wide-window-of-compact-height rule that puts Detail's dock beside its page.
 */
@Composable
internal fun rememberShellUsesRail(): Boolean {
    val configuration = LocalConfiguration.current
    return isWideCompactHeightWindow(
        width = configuration.screenWidthDp.dp,
        height = configuration.screenHeightDp.dp
    )
}

/**
 * The shell's one snackbar host, in the shell's Redesign B ([ShellTheme]) on every route it renders
 * on. It sits above Scan while Scan is shown floating above the pill, otherwise above the
 * bottom-shell layer that is on screen - the pill (with Scan beside it), the shorter selection bar,
 * or during a swap the higher of the two - and above the navigation bar or the keyboard when no
 * layer is, never above the empty stable reserve. Beside a navigation rail it spans only the content.
 */
@Composable
internal fun BoxScope.ShellSnackbarHost(
    hostState: SnackbarHostState,
    anchor: BottomShellSnackbarAnchor,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val navigationBar = stableNavigationBarsBottom()
    val keyboard = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
    val shellClearance = with(density) {
        if (anchor.scanActionPx > 0 && anchor.barLayout?.scanBeside != true) {
            // Scan floats shellFabAboveBar above the pill.
            (anchor.navigationHeightPx + anchor.scanActionPx).toDp() + BeamUi.shellFabAboveBar
        } else {
            anchor.clearancePx.toDp()
        }
    }
    val rail = with(density) { anchor.railWidthPx.toDp() }
    val placement = modifier
        .align(Alignment.BottomCenter)
        .padding(start = rail, bottom = maxOf(keyboard, navigationBar + shellClearance))
    ShellTheme { BeamSnackbarHost(hostState = hostState, modifier = placement) }
}

/**
 * Scan wherever the tabs are live and the destination lists documents, in the shell's Redesign B,
 * placed by [shellScanPlacement]. The rail draws its own Scan.
 */
@Composable
internal fun BoxScope.AppShellScanAction(
    state: AppShellSurfaceState,
    launchers: ScanFlowLaunchers,
    snackbarAnchor: BottomShellSnackbarAnchor,
    modifier: Modifier = Modifier
) {
    val placement = modifier
        .align(Alignment.BottomEnd)
        .shellScanPlacement(snackbarAnchor)
    ShellTheme {
        ShellScanFloatingAction(
            visible = shellScanVisible(state, shown = state.layout.bottomShellSlotShown),
            enabled = shellScanEnabled(state),
            actions = shellScanActions(launchers),
            importMenuDismissKey = state.currentRoute to state.documentAcquisitionInProgress,
            snackbarAnchor = snackbarAnchor,
            followsDetail = shellDetailMotion(state),
            touchable = state.layout.bottomShellSlotEnabled,
            modifier = placement
        )
    }
}

/**
 * Scan's place at the bottom end of the shell, from the slot's one measurement ([ShellBarLayout]):
 * beside the pill, in the room the tabs' layer holds for it ([BeamUi.shellEdgeMargin] from the end,
 * [BeamUi.shellBottomMargin] above the navigation-bar inset); otherwise [BeamUi.shellFabAboveBar]
 * above the pill and [BeamUi.shellFabEndMargin] from the end. Read during placement, so a new
 * measurement moves Scan in the same frame.
 */
internal fun Modifier.shellScanPlacement(anchor: BottomShellSnackbarAnchor): Modifier = this
    .stableNavigationBarsPadding()
    .offset {
        val beside = anchor.barLayout?.scanBeside == true
        val end = if (beside) BeamUi.shellEdgeMargin else BeamUi.shellFabEndMargin
        val bottom = if (beside) {
            BeamUi.shellBottomMargin.roundToPx()
        } else {
            anchor.navigationHeightPx + BeamUi.shellFabAboveBar.roundToPx()
        }
        IntOffset(-end.roundToPx(), -bottom)
    }

/** The end padding the bottom shell gives top-level lists; beside the rail, the default. */
internal fun shellListEndPadding(anchor: BottomShellSnackbarAnchor, useRail: Boolean): Dp {
    val measured = anchor.barLayout?.listEndPaddingDp
    return if (useRail || measured == null) BeamUi.topLevelBottomShellListPadding else Dp(measured)
}

@Composable
internal fun AppShellBottomBar(
    state: AppShellSurfaceState,
    navController: NavHostController,
    snackbarAnchor: BottomShellSnackbarAnchor
) {
    val layout = state.layout
    BottomShellSlot(
        selectedDestination = layout.bottomShellState.selectedDestination,
        selectionChrome = state.shell.selectionChrome,
        normalShellVisible = layout.bottomShellState.visible,
        enabled = layout.bottomShellSlotEnabled,
        onDestinationClick = { route -> navigateToShellDestination(route, state, navController) },
        snackbarAnchor = snackbarAnchor,
        followsDetail = shellDetailMotion(state),
        modifier = Modifier
            .then(
                if (layout.bottomShellSlotEnabled) Modifier else Modifier.clearAndSetSemantics { }
            )
    )
}

/** The rail twin of [AppShellBottomBar] and [AppShellScanAction]: the same state, one surface. */
@Composable
internal fun AppShellRail(
    state: AppShellSurfaceState,
    navController: NavHostController,
    launchers: ScanFlowLaunchers
) {
    val layout = state.layout
    ShellNavigationRail(
        selectedDestination = layout.bottomShellState.selectedDestination,
        selectionChrome = state.shell.selectionChrome,
        normalShellVisible = layout.bottomShellState.visible,
        enabled = layout.bottomShellSlotEnabled,
        scan = RailScanState(
            visible = shellScanVisible(state, shown = layout.bottomShellSlotEnabled),
            enabled = shellScanEnabled(state),
            actions = shellScanActions(launchers),
            importMenuDismissKey = state.currentRoute to state.documentAcquisitionInProgress
        ),
        onDestinationClick = { route -> navigateToShellDestination(route, state, navController) },
        modifier = Modifier
            .then(
                if (layout.bottomShellSlotEnabled) Modifier else Modifier.clearAndSetSemantics { }
            )
    )
}

/**
 * The shell with a navigation rail at the start edge: the content fills the frame and gets the
 * rail's measured width, insets included, as its start padding, like the bottom slot's height in
 * a Scaffold; the rail is drawn above it. Without [rail] the content gets no padding. The rail
 * width also goes to [snackbarAnchor], and is cleared when the rail leaves.
 */
@Composable
internal fun ShellRailFrame(
    rail: (@Composable () -> Unit)?,
    snackbarAnchor: BottomShellSnackbarAnchor,
    modifier: Modifier = Modifier,
    content: @Composable (PaddingValues) -> Unit
) {
    DisposableEffect(snackbarAnchor) { onDispose { snackbarAnchor.railWidthPx = 0 } }
    SubcomposeLayout(modifier = modifier.fillMaxSize()) { constraints ->
        val railPlaceables = if (rail == null) {
            emptyList()
        } else {
            val railConstraints = constraints.copy(minWidth = 0, minHeight = constraints.maxHeight)
            subcompose(ShellFrameSlot.Rail, rail).map { it.measure(railConstraints) }
        }
        val railWidth = railPlaceables.maxOfOrNull { it.width } ?: 0
        val padding = PaddingValues(start = railWidth.toDp())
        val contentPlaceables = subcompose(ShellFrameSlot.Content) { content(padding) }
            .map { it.measure(constraints) }
        layout(constraints.maxWidth, constraints.maxHeight) {
            contentPlaceables.forEach { it.placeRelative(0, 0) }
            railPlaceables.forEach { it.placeRelative(0, 0) }
            if (snackbarAnchor.railWidthPx != railWidth) snackbarAnchor.railWidthPx = railWidth
        }
    }
}

private enum class ShellFrameSlot {
    Rail,
    Content
}

/**
 * The floating Scan is drawn with the tabs, so it returns with them over a leaving Detail; the
 * rail keeps Scan to the live slot, as its tabs do.
 */
private fun shellScanVisible(state: AppShellSurfaceState, shown: Boolean): Boolean =
    shown && shouldShowEmbeddedScanAction(
        shellState = state.layout.bottomShellState,
        homeEmptyWelcomeVisible = state.shell.homeEmptyWelcomeVisible
    )

private fun shellScanEnabled(state: AppShellSurfaceState): Boolean =
    shouldEnableEmbeddedScanAction(
        shellState = state.layout.bottomShellState,
        documentAcquisitionInProgress = state.documentAcquisitionInProgress
    )

/** The tabs and Scan move with the list while Detail opens over it or leaves it. */
@Composable
private fun shellDetailMotion(state: AppShellSurfaceState): DocumentDetailMotion? {
    val density = LocalDensity.current
    val reducedMotion = rememberBeamReducedMotionEnabled()
    return if (state.layout.shellFollowsDetail) DocumentDetailMotion.of(reducedMotion, density) else null
}

private fun shellScanActions(launchers: ScanFlowLaunchers): BottomNavActions =
    BottomNavActions(
        onDestinationClick = {},
        onScanClick = launchers.startScan,
        onImportPdfClick = launchers.startImport
    )

/**
 * The one tab switch: a tap on the bottom row or the rail, and the Start tile `Terminy` through
 * [AppNavHostCallbacks.onTopLevelDestinationSelected]. Reselecting Folders resets it; anything else
 * navigates to the tab, saving the tab left and restoring the tab's own saved stack, with Start
 * kept at the bottom of the back stack.
 */
internal fun navigateToShellDestination(
    route: String,
    state: AppShellSurfaceState,
    navController: NavController
) {
    switchShellTab(
        route = route,
        currentRoute = state.currentRoute,
        onFoldersReselected = { state.shell.foldersTabReselectionVersion += 1 },
        navController = navController
    )
}

/** The decision and the navigation of [navigateToShellDestination], apart from the shell's state. */
internal fun switchShellTab(
    route: String,
    currentRoute: String?,
    onFoldersReselected: () -> Unit,
    navController: NavController
) {
    if (route == Routes.FOLDERS && currentRoute == Routes.FOLDERS) {
        onFoldersReselected()
    } else {
        navController.navigate(route) {
            popUpTo(Routes.DOCUMENTS) {
                inclusive = false
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }
}
