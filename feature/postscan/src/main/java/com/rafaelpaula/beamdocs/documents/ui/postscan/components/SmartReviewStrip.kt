package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamReviewShapes
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.contract.postScanPalette

/**
 * What the Smart card under the values shows: the pending proposal, never a
 * value Save writes. Both fields come from the already-filtered suggestion, so a
 * value the visibility or privacy policy withheld is simply absent here.
 */
internal data class PostScanSmartReviewCard(
    val suggestedName: String?,
    val suggestedFolderName: String?
) {
    /**
     * False while analysis runs or the name was kept private: the card then keeps
     * its generic message instead of drawing empty proposal fields.
     */
    val hasValues: Boolean get() = suggestedName != null || suggestedFolderName != null
}

/**
 * The optional Smart proposal, below the values it would change.
 *
 * The whole card is the one target: a single accessibility node with the Button
 * role whose description carries the full values, and a `Review` label that is
 * drawn, not a second button. At large font scale the label drops under the
 * values instead of squeezing them, and it is never ellipsized.
 */
@Composable
internal fun SmartReviewStrip(
    card: PostScanSmartReviewCard,
    onOpenSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = postScanPalette()
    val shape = BeamReviewShapes.card
    val actionLabel = stringResource(R.string.smart_row_action_review)
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val stackAction = BeamUi.adaptivePolicyFor(
            width = maxWidth,
            fontScale = LocalDensity.current.fontScale
        ).useStackedActionCta

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag(PostScanReviewTestTags.SmartCard)
                .clip(shape)
                .clickable(
                    onClickLabel = actionLabel,
                    role = Role.Button,
                    onClick = onOpenSheet
                ),
            color = palette.surface,
            shape = shape,
            border = BorderStroke(BeamUi.borderThin, palette.borderSoft)
        ) {
            Column(
                modifier = Modifier.padding(
                    horizontal = BeamUi.space12,
                    vertical = BeamUi.space6
                ),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = if (stackAction) 0.dp else BeamUi.minTouchTarget),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
                ) {
                    SmartReviewIcon()
                    SmartReviewValues(card = card, modifier = Modifier.weight(1f))
                    if (!stackAction) SmartReviewActionLabel(text = actionLabel)
                }
                if (stackAction) {
                    SmartReviewActionLabel(
                        text = actionLabel,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun SmartReviewIcon() {
    val palette = postScanPalette()
    Surface(
        color = palette.smartCont,
        shape = RoundedCornerShape(BeamRadius.sm),
        modifier = Modifier.size(BeamUi.smartIconContainer)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = BeamIcons.Sparkle,
                contentDescription = null,
                tint = palette.smart,
                modifier = Modifier.size(BeamUi.iconSm)
            )
        }
    }
}

/** The proposed values, or the generic message while there are none to show. */
@Composable
private fun SmartReviewValues(
    card: PostScanSmartReviewCard,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
    ) {
        if (!card.hasValues) {
            SmartReviewField(
                label = stringResource(R.string.smart_postscan_title),
                value = stringResource(R.string.smart_postscan_banner_body)
            )
            return@Column
        }
        card.suggestedName?.let {
            SmartReviewField(label = stringResource(R.string.smart_row_suggested_name), value = it)
        }
        card.suggestedFolderName?.let {
            SmartReviewField(label = stringResource(R.string.smart_row_suggested_folder), value = it)
        }
    }
}

@Composable
private fun SmartReviewField(label: String, value: String) {
    val palette = postScanPalette()
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.smart,
            fontWeight = FontWeight.SemiBold
        )
        // Shortened on screen only: the node's description and the sheet keep
        // the whole value.
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.text,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Drawn like a text button, but the card is the button: its semantics are
 * cleared so TalkBack hears the label once, as the card's click label.
 */
@Composable
private fun SmartReviewActionLabel(
    text: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .heightIn(min = BeamUi.minTouchTarget)
            .padding(horizontal = BeamUi.space8)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = postScanPalette().smart,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
    }
}
