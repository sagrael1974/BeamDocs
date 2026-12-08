package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The sizes of the Dokumenty root controls (S3-B2a): the round header buttons, the pill switch, the
 * outlined chips and the count line. Minimums are heights a control may grow past, never fixed
 * heights. Roles come from `BeamColors.current`; nothing here is a colour except the selected
 * pill's shadow, which no role covers (board `0 1 3 rgba(11,22,64,0.12)`).
 */
object BeamRootControls {
    /** Text on the page (title, count line) starts this far inside the controls' start edge. */
    val pageTextInset = 4.dp

    /** One-line header: space between the title and the round buttons, and between the buttons. */
    val headerGap = 8.dp

    /** Reflowed header: space between the title line and the buttons under it. */
    val headerReflowGap = 4.dp

    val roundButtonSize = 48.dp
    val roundButtonIcon = 22.dp

    val switchTrackMinHeight = 56.dp
    val switchTrackRadius = 28.dp
    val switchPadding = 4.dp
    val switchGap = 4.dp
    val segmentMinHeight = 48.dp
    val segmentRadius = 24.dp
    val segmentSelectedShadowColor = Color(0x1F0B1640)

    /** Label and count sit this far apart (on a line, or stacked when they do not fit). */
    val optionCountGap = 6.dp

    val chipTarget = 48.dp
    val chipMinHeight = 40.dp
    val chipRadius = 20.dp
    val chipPadding = 14.dp
    val chipStarPaddingStart = 10.dp
    val chipStar = 18.dp
    val chipSpacing = 8.dp

    val countLineTop = 14.dp
    val countLineBottom = 8.dp

    /** Option label of a segment or chip: `labelLarge` re-sized to 14 sp, 700 selected, 600 idle. */
    val optionLabelSelected: TextStyle
        @Composable @ReadOnlyComposable
        get() = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, fontWeight = FontWeight(700))

    val optionLabelIdle: TextStyle
        @Composable @ReadOnlyComposable
        get() = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, fontWeight = FontWeight(600))

    val optionCount: TextStyle
        @Composable @ReadOnlyComposable
        get() = MaterialTheme.typography.labelLarge.copy(
            fontSize = 13.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight(700)
        )

    /** "64 dokumenty" under the chips: 14 sp, 600. */
    val countLine: TextStyle
        @Composable @ReadOnlyComposable
        get() = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, fontWeight = FontWeight(600))
}
