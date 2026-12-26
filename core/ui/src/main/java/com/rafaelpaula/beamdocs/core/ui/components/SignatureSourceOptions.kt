package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.layout.singleLineWidth
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSubpage
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/** One way to get a signature. [emphasized] marks the one the sheet suggests; it is look only. */
class SignatureSourceOption(
    val icon: ImageVector,
    val label: String,
    val onClick: () -> Unit,
    val emphasized: Boolean = false
)

/**
 * The signature sources of both sheets, Settings' and the editor's: equal tiles, three in one row or
 * four in two rows of two; full-width rows when one label does not fit its tile on one line.
 */
@Composable
fun SignatureSourceOptions(options: List<SignatureSourceOption>) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val labelStyle = sourceLabelStyle()
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val columns = signatureSourceColumns(options.size)
        val labelWidths = options.map { measurer.singleLineWidth(it.label, labelStyle, density) }
        if (signatureSourceTilesFit(labelWidths, columns, available = maxWidth)) {
            Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space10)) {
                options.chunked(columns).forEach { rowOptions ->
                    Row(horizontalArrangement = Arrangement.spacedBy(BeamUi.space10)) {
                        rowOptions.forEach { option ->
                            SignatureSourceSurface(option, Modifier.weight(1f)) { SignatureSourceTile(option) }
                        }
                    }
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space10)) {
                options.forEach { option ->
                    SignatureSourceSurface(option, Modifier.fillMaxWidth()) { SignatureSourceRow(option) }
                }
            }
        }
    }
}

/**
 * One option is one target: a button named by its label, on the page fill with a hairline outline. The
 * emphasized one is filled with `primary-container` and needs no outline.
 */
@Composable
private fun SignatureSourceSurface(option: SignatureSourceOption, modifier: Modifier, content: @Composable () -> Unit) {
    val palette = BeamColors.current
    Surface(
        onClick = option.onClick,
        modifier = modifier.semantics { role = Role.Button },
        shape = RoundedCornerShape(BeamSubpage.sourceTileRadius),
        color = if (option.emphasized) palette.primaryCont else palette.bg,
        contentColor = if (option.emphasized) palette.onPrimaryCont else palette.text,
        border = if (option.emphasized) null else BorderStroke(BeamUi.borderThin, palette.outline),
        content = content
    )
}

@Composable
private fun SignatureSourceTile(option: SignatureSourceOption) {
    Column(
        modifier = Modifier
            .heightIn(min = BeamSubpage.sourceTileMinHeight)
            .padding(horizontal = SourceTilePadding, vertical = BeamUi.space12),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(BeamUi.space8, Alignment.CenterVertically)
    ) {
        SignatureSourceDisc(option)
        Text(text = option.label, style = sourceLabelStyle(), textAlign = TextAlign.Center)
    }
}

@Composable
private fun SignatureSourceRow(option: SignatureSourceOption) {
    Row(
        modifier = Modifier.padding(horizontal = BeamUi.space16, vertical = BeamUi.space12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
    ) {
        SignatureSourceDisc(option)
        Text(text = option.label, style = sourceLabelStyle(), modifier = Modifier.weight(1f))
    }
}

/** The emphasized tile is itself `primary-container`, so its disc is the solid `primary`. */
@Composable
private fun SignatureSourceDisc(option: SignatureSourceOption) {
    val palette = BeamColors.current
    Box(
        modifier = Modifier
            .size(BeamSubpage.sourceTileDisc)
            .background(color = if (option.emphasized) palette.primary else palette.primaryCont, shape = CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = option.icon,
            contentDescription = null,
            modifier = Modifier.size(BeamUi.iconLg),
            tint = if (option.emphasized) palette.onPrimary else palette.onPrimaryCont
        )
    }
}

@Composable
private fun sourceLabelStyle(): TextStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)

/** Four options stand two by two; any other count shares one row. */
internal fun signatureSourceColumns(optionCount: Int): Int = if (optionCount == FOUR_OPTIONS) 2 else optionCount

/** Whether each of [labels] fits on one line inside its tile when [columns] equal tiles share [available]. */
internal fun signatureSourceTilesFit(labels: List<Dp>, columns: Int, available: Dp): Boolean {
    val tile = (available - BeamUi.space10 * (columns - 1)) / columns
    return labels.all { it + SourceTilePadding * 2 + PixelRounding <= tile }
}

private const val FOUR_OPTIONS = 4

/** Between a tile's label and its edge. */
private val SourceTilePadding: Dp = BeamUi.space8

/** Each padding and gap is rounded to whole pixels when it is laid out; together less than this. */
private val PixelRounding: Dp = Dp(1f)
