package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.group
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

internal enum class EmptyStateIllustrationKind {
    Scan, Folder
}

/** Decorative illustrations; the adjacent title and description carry the meaning. */
@Composable
internal fun EmptyStateIllustration(
    kind: EmptyStateIllustrationKind,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val colors = EmptyStateIllustrationColors(
        front = MaterialTheme.colorScheme.surfaceBright,
        back = palette.surfaceRaised,
        outline = palette.iconSecondary,
        lines = palette.outlineStrong,
        highlight = palette.primaryLabel
    )
    val image = remember(kind, colors) {
        when (kind) {
            EmptyStateIllustrationKind.Scan -> scanIllustration(colors)
            EmptyStateIllustrationKind.Folder -> folderIllustration(colors)
        }
    }
    Image(
        imageVector = image,
        contentDescription = null,
        modifier = modifier.size(BeamUi.emptyStateIllustrationSize)
    )
}

/** Theme roles of the drawing: [front] is the nearest sheet or the folder, [back] what lies behind it. */
private data class EmptyStateIllustrationColors(
    val front: Color,
    val back: Color,
    val outline: Color,
    val lines: Color,
    val highlight: Color
)

/** Two sheets, the front one inside a scanner's corners. */
private fun scanIllustration(colors: EmptyStateIllustrationColors): ImageVector =
    illustration("EmptyStateScan") {
        val sheet = "M6 0H50L64 14V78Q64 84 58 84H6Q0 84 0 78V6Q0 0 6 0Z"
        val corner = "M50 0V9Q50 14 55 14H64Z"
        group(translationX = 2f) {
            group(rotate = -8f, pivotX = 68f, pivotY = 74f) {
                group(translationX = 36f, translationY = 32f) {
                    shape(sheet, colors.back, colors.outline, SCAN_OUTLINE)
                    shape(corner, colors.front, colors.outline, SCAN_OUTLINE)
                }
            }
            group(rotate = 1.5f, pivotX = 86f, pivotY = 82f) {
                group(translationX = 54f, translationY = 40f) {
                    shape(sheet, colors.front, colors.outline, SCAN_OUTLINE)
                    shape(corner, colors.back, colors.outline, SCAN_OUTLINE)
                    line("M12 36H48M12 46H42M12 56H32", colors.lines, 3f)
                    line("M-7 6V-2Q-7 -7 -2 -7H6", colors.highlight, 3f)
                    line("M71 78V86Q71 91 66 91H58", colors.highlight, 3f)
                }
            }
        }
    }

/** An open folder with one sheet. */
private fun folderIllustration(colors: EmptyStateIllustrationColors): ImageVector =
    illustration("EmptyStateFolder") {
        group(translationX = 80f, translationY = 80f) {
            group(scaleX = 0.92f, scaleY = 0.92f) {
                group(translationX = -80f, translationY = -82.5f) {
                    shape(
                        "M36 38H45Q49 38 51.2 41.3L55 47Q56.8 52 61 52H124Q130 52 130 58V118Q130 124 124 124H36" +
                            "Q30 124 30 118V44Q30 38 36 38Z",
                        colors.back, colors.outline, FOLDER_OUTLINE
                    )
                    group(rotate = 3f, pivotX = 90f, pivotY = 72f) {
                        group(translationX = 62f, translationY = 32f) {
                            shape(
                                "M6 0H44L56 12V74Q56 80 50 80H6Q0 80 0 74V6Q0 0 6 0Z",
                                colors.front, colors.outline, FOLDER_OUTLINE
                            )
                            shape("M44 0V8Q44 12 48 12H56Z", colors.back, colors.outline, FOLDER_OUTLINE)
                            line("M12 18H40M12 27H32", colors.lines, 3.26f)
                        }
                    }
                    shape(
                        "M32 66H128Q134 66 133.6 72L131.4 118.4Q131 124 125 124H35Q29 124 28.6 118.4L26.4 72" +
                            "Q26 66 32 66Z",
                        colors.front, colors.outline, FOLDER_OUTLINE
                    )
                    line("M40 66H62", colors.highlight, 3.8f)
                }
            }
        }
    }

private fun illustration(name: String, draw: ImageVector.Builder.() -> Unit): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = BeamUi.emptyStateIllustrationSize,
        defaultHeight = BeamUi.emptyStateIllustrationSize,
        viewportWidth = 160f,
        viewportHeight = 160f
    ).apply(draw).build()

private fun ImageVector.Builder.shape(path: String, fill: Color, outline: Color, width: Float) {
    addPath(
        pathData = addPathNodes(path),
        fill = SolidColor(fill),
        stroke = SolidColor(outline),
        strokeLineWidth = width,
        strokeLineJoin = StrokeJoin.Round
    )
}

private fun ImageVector.Builder.line(path: String, color: Color, width: Float) {
    addPath(
        pathData = addPathNodes(path),
        stroke = SolidColor(color),
        strokeLineWidth = width,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round
    )
}

/** From the illustration's box to the title. */
internal val EmptyStateIllustrationGap = BeamUi.space8

private const val SCAN_OUTLINE = 2.5f
private const val FOLDER_OUTLINE = 2.72f
