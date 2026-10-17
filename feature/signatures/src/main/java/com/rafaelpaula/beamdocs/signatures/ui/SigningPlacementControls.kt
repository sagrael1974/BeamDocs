package com.rafaelpaula.beamdocs.signatures.ui

import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons

import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.signatures.policy.SignatureScalePolicy
import com.rafaelpaula.beamdocs.core.ui.components.BeamPageOverlaySurface

/**
 * The selected signature's handle: −/+ resize (WCAG 2.2 SC 2.5.7 non-drag
 * alternative for resizing) and a labelled Change that reopens the source sheet.
 * Change carries a word, not an icon: an icon alone on the page read as a "signed"
 * badge. Move-by-tap for sighted-motor users is intentionally dropped here per
 * product decision; TalkBack still exposes move actions on the overlay, and moving
 * is done by dragging the signature body.
 *
 * These are **not** zoom controls — page zoom is off in signing mode — so they
 * belong to the object, not to the screen. Positioning is the call site's job.
 *
 * The visible pill is [SignatureHandlePillMinHeight] tall, while every control keeps
 * a 48 dp touch target: the pill is drawn behind the row, inset by
 * [SignatureHandleTouchInset] at the top and bottom, so the targets reach past its
 * edges. That inset is part of the handle's own size, so a caller's gap to the
 * signature keeps the targets off the signature frame. A label taller than the pill
 * at a large font scale grows the pill with it.
 */
@Composable
internal fun SignatureHandleBar(
    onResize: (Float) -> Unit,
    onChangeSignature: () -> Unit,
    modifier: Modifier = Modifier
) {
    SigningHandleBar(
        onResize = onResize,
        growLabel = stringResource(R.string.signature_grow),
        shrinkLabel = stringResource(R.string.signature_shrink),
        textActions = listOf(
            SigningHandleAction(
                label = stringResource(R.string.signature_change),
                description = stringResource(R.string.signature_change_description),
                onClick = onChangeSignature
            )
        ),
        modifier = modifier
    )
}

/** A worded control on the handle, such as Change, Edit or Remove. */
internal class SigningHandleAction(
    val label: String,
    val description: String,
    val onClick: () -> Unit
)

/**
 * The selected element's handle: the same pill as the signature's, with −/+ and the
 * worded [textActions] that element offers - Change for the signature, Edit and
 * Remove for text and dates, Remove for a check mark.
 */
@Composable
internal fun SigningHandleBar(
    onResize: (Float) -> Unit,
    growLabel: String,
    shrinkLabel: String,
    textActions: List<SigningHandleAction>,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        BeamPageOverlaySurface(
            modifier = Modifier
                .matchParentSize()
                .padding(
                    start = SignatureHandleIconStartInset,
                    top = SignatureHandleTouchInset,
                    bottom = SignatureHandleTouchInset
                )
                .testTag(SignatureHandlePillTag),
            contentPadding = PaddingValues()
        ) {}
        // Outside the surface, so the row takes the paper-locked content colour
        // explicitly: the page bitmap stays white in dark mode.
        CompositionLocalProvider(LocalContentColor provides BeamColors.onPaper.text) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // − and + lean towards each other inside their own 48 dp targets, so
                // they read as one pair while Change keeps its distance.
                SignatureHandleIconButton(
                    icon = BeamIcons.Minus,
                    actionLabel = shrinkLabel,
                    bandAlignment = Alignment.CenterEnd
                ) { onResize(-SignatureScalePolicy.RESIZE_STEP_PERCENT) }
                SignatureHandleIconButton(
                    icon = BeamIcons.Add,
                    actionLabel = growLabel,
                    bandAlignment = Alignment.CenterStart
                ) { onResize(SignatureScalePolicy.RESIZE_STEP_PERCENT) }
                textActions.forEach { action ->
                    SignatureHandleTarget(
                        actionLabel = action.description,
                        onClick = action.onClick,
                        bandAlignment = Alignment.Center,
                        bandPadding = BeamUi.space8
                    ) {
                        Text(
                            text = action.label,
                            style = BeamType.chipLabel,
                            maxLines = 1,
                            modifier = Modifier.clearAndSetSemantics { }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SignatureHandleIconButton(
    icon: ImageVector,
    actionLabel: String,
    bandAlignment: Alignment,
    onClick: () -> Unit
) {
    SignatureHandleTarget(
        actionLabel = actionLabel,
        onClick = onClick,
        bandAlignment = bandAlignment,
        bandPadding = SignatureHandleIconBandPadding
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(BeamUi.iconSm)
        )
    }
}

/**
 * A 48 dp touch target whose press ripple stays inside the pill's band, so the
 * feedback matches what the user sees rather than the larger invisible target.
 * [bandAlignment] places the visible band inside the target.
 */
@Composable
private fun SignatureHandleTarget(
    actionLabel: String,
    onClick: () -> Unit,
    bandAlignment: Alignment,
    bandPadding: Dp,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .widthIn(min = BeamUi.minTouchTarget)
            .heightIn(min = BeamUi.minTouchTarget)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .semantics { contentDescription = actionLabel },
        contentAlignment = bandAlignment
    ) {
        Box(
            modifier = Modifier
                .padding(vertical = SignatureHandleTouchInset)
                .heightIn(min = SignatureHandlePillMinHeight)
                .clip(RoundedCornerShape(BeamRadius.pill))
                .indication(interactionSource, ripple())
                .padding(horizontal = bandPadding, vertical = BeamUi.space4),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    }
}

/** Invisible touch area above and below the visible pill. */
private val SignatureHandleTouchInset = BeamUi.space10

/** The visible pill: the 48 dp target less its touch inset on both sides. */
private val SignatureHandlePillMinHeight = BeamUi.minTouchTarget - SignatureHandleTouchInset * 2

private val SignatureHandleIconBandPadding = BeamUi.space6

/**
 * − sits at the end of its target, so the pill starts where its band does; the
 * target's free start is invisible touch area, like the inset above and below.
 */
private val SignatureHandleIconStartInset =
    BeamUi.minTouchTarget - (BeamUi.iconSm + SignatureHandleIconBandPadding * 2)

internal const val SignatureHandlePillTag = "signature_handle_pill"
