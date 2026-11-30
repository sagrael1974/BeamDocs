package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Redesign B radii and shapes (F3 of the Redesign B foundation). `RedesignBShapeSyncTest` holds the
 * radii equal to `docs/design.md` -> `redesignB.rounded`; `RedesignBShapeGeometryTest` holds the
 * sunny and squircle geometry equal to the design canvas.
 *
 * Since F4a the theme switch (`beamThemeValues`) reads the shapes, and a screen gets them only
 * through its `BeamScreenTheme` entry in the screen registry (`BeamScreen.kt`; Start since step 2),
 * as `MaterialTheme.shapes`. `BeamRadius` and `BeamShapes` stay the fixed values the screens read,
 * and `RedesignBAdoptionGuardTest` keeps every other
 * production file from naming a `RedesignB` symbol. Values marked `derived (F3)` in `design.md` were
 * not set on the design canvas. The 999 dp tokens mean full rounding; Compose clamps a corner radius
 * to half the shorter side.
 */
internal object RedesignBRadius {
    val compactAction: Dp = 10.dp
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val sheet: Dp = 24.dp
    val xl: Dp = 28.dp
    val pill: Dp = 999.dp
    val bottomShell: Dp = 999.dp
    val bottomShellInner: Dp = 999.dp

    // `withoutTokenToday` in design.md: no token exists in the current scale
    val documentRow: Dp = 24.dp
    val inputField: Dp = 24.dp
    val searchField: Dp = 999.dp
    val bentoTile: Dp = xl
    val previewContainer: Dp = 36.dp
}

/** Material slots like `BeamShapes`; `extraSmall` stays the Material 3 default. */
internal val RedesignBShapes: Shapes = Shapes(
    small = RoundedCornerShape(RedesignBRadius.sm),
    medium = RoundedCornerShape(RedesignBRadius.md),
    large = RoundedCornerShape(RedesignBRadius.lg),
    extraLarge = RoundedCornerShape(RedesignBRadius.xl)
)

/** Folder icon: circular corners of 29/100 of the side (not a superellipse). */
internal val RedesignBFolderIconShape: Shape = RoundedCornerShape(percent = 29)

/**
 * The 12-arm "sunny" shape of the Favorites header counter: the polar curve
 * `r = R * (0.95 + 0.05 * cos 12 theta)` in the centred square whose side is the shorter side of the
 * field, drawn as a closed polygon of 360 points. The wrapper in [createOutline] only moves along
 * [outlinePoints], which the JVM geometry test exercises.
 */
internal object RedesignBSunnyShape : Shape {
    private const val ARMS = 12
    private const val DEPTH = 0.05
    private const val SAMPLES = 360

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val points = outlinePoints(size)
        val path = Path()
        if (points.isNotEmpty()) {
            path.moveTo(points.first().x, points.first().y)
            for (index in 1 until points.size) path.lineTo(points[index].x, points[index].y)
            path.close()
        }
        return Outline.Generic(path)
    }

    /** Starts at the top arm and runs clockwise; empty when the field has no area. */
    internal fun outlinePoints(size: Size): List<Offset> {
        if (size.width <= 0f || size.height <= 0f) return emptyList()
        val radius = min(size.width, size.height) / 2.0
        val centerX = size.width / 2.0
        val centerY = size.height / 2.0
        return List(SAMPLES) { index ->
            val theta = 2.0 * PI * index / SAMPLES
            val r = radius * ((1.0 - DEPTH) + DEPTH * cos(ARMS * theta))
            Offset((centerX + r * sin(theta)).toFloat(), (centerY - r * cos(theta)).toFloat())
        }
    }
}
