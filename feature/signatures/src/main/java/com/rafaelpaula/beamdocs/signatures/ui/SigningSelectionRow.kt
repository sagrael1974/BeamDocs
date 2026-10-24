package com.rafaelpaula.beamdocs.signatures.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
import com.rafaelpaula.beamdocs.signatures.policy.ResizeFactor
import com.rafaelpaula.beamdocs.signatures.policy.ResizeReach

/**
 * What the selected element offers, in the row above the tool bar rather than over the
 * document: −/+ for every element (the non-drag resize of WCAG 2.2 SC 2.5.7), then
 * Change for the signature, Edit for text and dates, and Remove for all of them. The
 * row scrolls sideways at a large text scale instead of cutting a label. − or + is off
 * at the bound it would not pass, per [reach].
 */
@Composable
internal fun SigningSelectionRow(
    element: SigningElement,
    reach: ResizeReach,
    elements: SigningSessionElements,
    onChangeSignature: () -> Unit,
    modifier: Modifier = Modifier
) {
    val labels = signingElementLabels(element)
    val content = element.content
    Row(
        modifier = modifier
            .testTag(SigningSelectionRowTag)
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space4),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SelectionIconAction(BeamIcons.Minus, labels.shrink, enabled = reach.canShrink) {
            elements.actions.onResize(element.id, ResizeFactor.Shrink)
        }
        SelectionIconAction(BeamIcons.Add, labels.grow, enabled = reach.canGrow) {
            elements.actions.onResize(element.id, ResizeFactor.Grow)
        }
        when {
            content is StampContent.Signature -> SelectionTextAction(
                label = stringResource(R.string.signature_change),
                description = stringResource(R.string.signature_change_description),
                onClick = onChangeSignature
            )
            content is StampContent.Text && content.kind != TextStampKind.Check -> SelectionTextAction(
                label = stringResource(R.string.stamp_edit),
                description = stringResource(R.string.stamp_edit_description),
                onClick = { elements.textDraft.onOpen(StampTextRequest.Edit(element.id)) }
            )
        }
        SelectionTextAction(
            label = stringResource(R.string.stamp_remove),
            description = stringResource(R.string.stamp_remove_description),
            onClick = { elements.onRemove(element.id) }
        )
    }
}

@Composable
private fun SelectionIconAction(icon: ImageVector, description: String, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(BeamUi.minTouchTarget)) {
        Icon(icon, contentDescription = description, modifier = Modifier.size(BeamUi.iconSm))
    }
}

/** A worded action; TalkBack hears what it does to the element, the eye the short word. */
@Composable
private fun SelectionTextAction(label: String, description: String, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = Modifier
            .heightIn(min = BeamUi.minTouchTarget)
            .semantics { contentDescription = description }
    ) {
        Text(text = label, maxLines = 1, softWrap = false)
    }
}

internal const val SigningSelectionRowTag = "signing_selection_row"
