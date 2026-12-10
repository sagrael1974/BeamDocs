package com.rafaelpaula.beamdocs.navigation

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import java.util.Locale
import kotlin.math.abs

internal enum class GlyphSurface { Bar, Rail }

/** A plain black glyph on white at [size]: the reference a selected or unselected tab is measured against. */
internal class GlyphReference(val vector: ImageVector, val size: Dp)

/** Inputs of the glyph scene; the bar side is the real shell scene, the rail side the real rail. */
internal class GlyphHost(val surface: GlyphSurface, val dark: Boolean, val fontScale: Float) {
    val shell = ShellScene()
    val selected: MutableState<BottomDestination> = mutableStateOf(BottomDestination.Start)
    val reference: MutableState<GlyphReference?> = mutableStateOf(null)
    private val railAnchor = BottomShellSnackbarAnchor()

    init {
        shell.themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT
        shell.config.value = ShellConfig(null, fontScale, PolishLocale)
    }

    fun select(destination: BottomDestination) {
        selected.value = destination
        shell.selected.value = destination
    }

    @Composable
    fun Content() {
        val ref = reference.value
        when {
            ref != null -> Box(Modifier.testTag(GlyphReferenceTag).size(ref.size).background(Color.White), Alignment.Center) {
                Icon(ref.vector, contentDescription = null, tint = Color.Black, modifier = Modifier.size(ref.size))
            }
            surface == GlyphSurface.Bar -> ShellOverList(shell)
            else -> RailScene()
        }
    }

    @Composable
    private fun RailScene() {
        val base = LocalContext.current
        val config = ShellConfig(null, fontScale, PolishLocale)
        val context = remember(base) { configuredContext(base, config) }
        CompositionLocalProvider(
            LocalContext provides context,
            LocalConfiguration provides context.resources.configuration,
            LocalDensity provides Density(context)
        ) {
            ScannerAppTheme(themeMode = shell.themeMode) {
                Box(Modifier.fillMaxWidth().height(LandscapeHeight).background(MaterialTheme.colorScheme.background)) {
                    ShellRailFrame(
                        rail = {
                            ShellNavigationRail(
                                selectedDestination = selected.value,
                                selectionChrome = null,
                                normalShellVisible = true,
                                enabled = true,
                                scan = RailScanState(
                                    visible = true,
                                    enabled = true,
                                    actions = BottomNavActions(onDestinationClick = {}, onScanClick = {}, onImportPdfClick = {}),
                                    importMenuDismissKey = Unit
                                ),
                                onDestinationClick = {}
                            )
                        },
                        snackbarAnchor = railAnchor
                    ) { railPadding -> Box(Modifier.fillMaxSize().padding(railPadding)) }
                }
            }
        }
    }
}

internal const val GlyphReferenceTag = "glyph_reference"
private val LandscapeHeight = 411.dp
internal val PolishLocale: Locale = Locale.forLanguageTag("pl")

/** Ink of a glyph in a bitmap region: summed colour distance from the background, in units of the strongest pixel. */
internal class GlyphInk(val coverage: Double, val boxHeightPx: Int, val centreOffsetPx: Double)

/**
 * The glyph's ink in a [side] px square centred on ([centreX], [centreY]); the background is the
 * square's corner. The coverage is independent of the tint, so a light glyph on a dark pill compares
 * with the black reference.
 */
internal fun measureInk(bitmap: Bitmap, centreX: Float, centreY: Float, side: Int): GlyphInk {
    val left = (centreX - side / 2f).toInt().coerceIn(0, bitmap.width - side)
    val top = (centreY - side / 2f).toInt().coerceIn(0, bitmap.height - side)
    val pixels = IntArray(side * side)
    bitmap.getPixels(pixels, 0, side, left, top, side, side)
    val background = pixels[0]
    val distance = IntArray(pixels.size) { colourDistance(pixels[it], background) }
    val strongest = distance.max().coerceAtLeast(1)
    var coverage = 0.0
    var minRow = side
    var maxRow = -1
    for (row in 0 until side) for (col in 0 until side) {
        val value = distance[row * side + col]
        coverage += value.toDouble() / strongest
        if (value * 2 >= strongest) {
            if (row < minRow) minRow = row
            if (row > maxRow) maxRow = row
        }
    }
    val height = if (maxRow < 0) 0 else maxRow - minRow + 1
    val offset = if (maxRow < 0) 0.0 else (minRow + maxRow + 1) / 2.0 - side / 2.0
    return GlyphInk(coverage, height, offset)
}

private fun colourDistance(a: Int, b: Int): Int =
    abs((a shr 16 and 0xFF) - (b shr 16 and 0xFF)) + abs((a shr 8 and 0xFF) - (b shr 8 and 0xFF)) + abs((a and 0xFF) - (b and 0xFF))
