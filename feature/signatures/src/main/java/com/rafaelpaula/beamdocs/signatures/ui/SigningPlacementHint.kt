package com.rafaelpaula.beamdocs.signatures.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * Where the armed tool adds, with Cancel to put it away: a pill on the tool bar's raised
 * surface, in body text rather than a footnote, so the instruction reads as the task it is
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
    Row(
        modifier = modifier
            .testTag(SigningPlacementHintTag)
            .background(BeamColors.current.surfaceRaised, RoundedCornerShape(BeamRadius.pill))
            .padding(start = BeamUi.space16, end = BeamUi.space4),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            modifier = Modifier
                .weight(1f)
                // Two lines still fit the 56 dp Detail keeps for this slot at normal text size.
                .padding(vertical = BeamUi.space6),
            style = MaterialTheme.typography.bodyMedium,
            color = BeamColors.current.text
        )
        TextButton(
            onClick = onCancel,
            modifier = Modifier.heightIn(min = BeamUi.minTouchTarget)
        ) {
            Text(stringResource(R.string.cancel))
        }
    }
}

internal const val SigningPlacementHintTag = "signing_placement_hint"
