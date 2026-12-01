package com.rafaelpaula.beamdocs.navigation

import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.layout.LocalShellListEndPadding
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSelectionChrome
import java.util.Locale

/** Width (null: the window's), system font scale and language the shell scene renders with. */
internal data class ShellConfig(val width: Dp? = null, val fontScale: Float = 1f, val locale: Locale? = null)

/** Mutable inputs of the shell scene, set before or during a test. */
internal class ShellScene {
    var themeMode: ThemeMode = ThemeMode.LIGHT
    val config: MutableState<ShellConfig> = mutableStateOf(ShellConfig())
    val selection: MutableState<DocumentSelectionChrome?> = mutableStateOf(null)
    val normalShellVisible: MutableState<Boolean> = mutableStateOf(true)
    val scanShown: MutableState<Boolean> = mutableStateOf(true)
    val selected: MutableState<BottomDestination> = mutableStateOf(BottomDestination.Start)
    val shellPresent: MutableState<Boolean> = mutableStateOf(true)

    /** The destination under the shell renders Start's Redesign B (else Quiet Professional, like Folders). */
    var contentInB: Boolean = false
    val anchor = BottomShellSnackbarAnchor()
    val snackbar = SnackbarHostState()
    var onScan: () -> Unit = {}
    var onTab: () -> Unit = {}
    var listState: @Composable () -> LazyListState = { rememberLazyListState() }
    var background: Color = Color.Unspecified
    var navigationBarPx: Int = 0

    /** The list end the shell provided ([LocalShellListEndPadding]) on the last composition. */
    var listEndPadding: Dp = Dp.Unspecified
}

internal const val ShellRowCount = 40
internal const val ShellListTag = "list_over_shell"
internal val ShellRowColor = Color(0xFF7A1FA2)

internal fun shellRowTag(index: Int) = "row_$index"

/** [base] with the [config]'s font scale and language, as the system would give them. */
internal fun configuredContext(base: Context, config: ShellConfig): Context {
    val configuration = Configuration(base.resources.configuration)
    configuration.fontScale = config.fontScale
    config.locale?.let { configuration.setLocale(it) }
    return base.createConfigurationContext(configuration)
}

/**
 * The shell's real parts in the production arrangement: the slot as the Scaffold's bottom bar, the
 * destination above it with the shell's list end, Scan placed by [shellScanPlacement] and the shell
 * snackbar host, each shell part in [ShellTheme] as `AppShellSurface`/`AppShellChrome` wrap them.
 */
@Composable
internal fun ShellOverList(scene: ShellScene) {
    val base = LocalContext.current
    val config = scene.config.value
    val context = remember(base, config) { configuredContext(base, config) }
    CompositionLocalProvider(
        LocalContext provides context,
        LocalConfiguration provides context.resources.configuration,
        LocalDensity provides Density(context)
    ) {
        ScannerAppTheme(themeMode = scene.themeMode) {
            val background = MaterialTheme.colorScheme.background
            val navigationBarPx = WindowInsets.navigationBars.getBottom(LocalDensity.current)
            SideEffect {
                scene.background = background
                scene.navigationBarPx = navigationBarPx
            }
            val width = config.width
            if (width == null) {
                Box(Modifier.fillMaxSize()) { ShellParts(scene, background) }
            } else {
                // A width wider than the window still lays out at that width, from the start edge.
                Box(Modifier.fillMaxSize().wrapContentWidth(Alignment.Start, unbounded = true)) {
                    Box(Modifier.width(width).fillMaxHeight()) { ShellParts(scene, background) }
                }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.ShellParts(scene: ShellScene, background: Color) {
    val actions = BottomNavActions(
        onDestinationClick = { scene.onTab() },
        onScanClick = { scene.onScan() },
        onImportPdfClick = {}
    )
    Scaffold(
        bottomBar = {
            if (scene.shellPresent.value) {
                BottomShellSlot(
                    selectedDestination = scene.selected.value,
                    selectionChrome = scene.selection.value,
                    normalShellVisible = scene.normalShellVisible.value,
                    enabled = true,
                    onDestinationClick = actions.onDestinationClick,
                    snackbarAnchor = scene.anchor
                )
            }
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = background
    ) { shellPadding ->
        CompositionLocalProvider(LocalShellListEndPadding provides shellListEndPadding(scene.anchor, useRail = false)) {
            val listEnd = LocalShellListEndPadding.current
            SideEffect { scene.listEndPadding = listEnd }
            TopLevelDestination(shellPadding) {
                if (scene.contentInB) {
                    BeamScreenTheme(BeamScreen.Start) { ShellListRows(scene.listState()) }
                } else {
                    ShellListRows(scene.listState())
                }
            }
        }
    }
    if (scene.shellPresent.value) {
        val placement = Modifier
            .align(Alignment.BottomEnd)
            .shellScanPlacement(scene.anchor)
        ShellTheme {
            ShellScanFloatingAction(
                visible = scene.scanShown.value && scene.normalShellVisible.value && scene.selection.value == null,
                enabled = true,
                actions = actions,
                snackbarAnchor = scene.anchor,
                modifier = placement
            )
        }
    }
    ShellSnackbarHost(hostState = scene.snackbar, anchor = scene.anchor)
}

@Composable
private fun ShellListRows(listState: LazyListState) {
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag(ShellListTag),
        contentPadding = PaddingValues(bottom = LocalShellListEndPadding.current)
    ) {
        items(ShellRowCount) { index ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(BeamUi.documentCardOuterMinHeight)
                    .background(ShellRowColor)
                    .testTag(shellRowTag(index))
            )
        }
    }
}

/** The text layout the node rendered with. */
internal fun SemanticsNode.textLayout(): TextLayoutResult {
    val results = mutableListOf<TextLayoutResult>()
    config[SemanticsActions.GetTextLayoutResult].action!!.invoke(results)
    return results.single()
}
