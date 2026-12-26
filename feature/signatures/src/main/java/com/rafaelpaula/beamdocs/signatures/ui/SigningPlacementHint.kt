package com.rafaelpaula.beamdocs.signatures.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * Where the armed tool adds, with Cancel to put it away: a `surface` pill lifted off the screen like
 * Detail's OCR row, which stands in the same slot while reading, in body text rather than a footnote, so the instruction reads as the task it is
 * (plan R4). It stays until a tap places the element or the tool is put away; nothing times it
 * out and nothing remembers it was seen. It stands in the context row's slot outside the paper,
 * so it never covers the page.
 */
@Composable
internal fun SigningPlacementHint(
    text: String,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    // A pill at its normal height; fixed, so the corners of a taller hint at 200% stay clear of its text.
    val shape = RoundedCornerShape(BeamRadius.sheet)
    Row(
        modifier = modifier
            .testTag(SigningPlacementHintTag)
            .shadow(BeamUi.fabElevation, shape, clip = false)
            .background(palette.surface, shape)
            .padding(start = BeamUi.space20, end = BeamUi.space4),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            modifier = Modifier
                .weight(1f)
                // Two lines still fit the 56 dp Detail keeps for this slot at normal text size.
                .padding(vertical = BeamUi.space6),
            style = MaterialTheme.typography.bodyMedium,
            color = palette.text
        )
        TextButton(
            onClick = onCancel,
            modifier = Modifier.heightIn(min = BeamUi.minTouchTarget),
            // `primary` as text is under 4.5:1 on the dark surface; its label role is not.
            colors = ButtonDefaults.textButtonColors(contentColor = palette.primaryLabel)
        ) {
            Text(stringResource(R.string.cancel))
        }
    }
}

internal const val SigningPlacementHintTag = "signing_placement_hint"
