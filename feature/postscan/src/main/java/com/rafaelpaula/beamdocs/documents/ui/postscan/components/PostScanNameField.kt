package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamReviewMetrics
import com.rafaelpaula.beamdocs.core.ui.theme.BeamReviewShapes
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.contract.postScanPalette

/**
 * The one document-name field of the post-scan review, used by the screen and by
 * the suggestion sheet so the two cannot drift into different kinds of input.
 *
 * One card (`postscan-b-screen`, board row 5, B2): the label "Nazwa" sits inside it in
 * `fieldLabel` / `primary-label`, the value in `titleLarge`. At rest the card carries a 2 dp
 * `focused-border` outline; focused, a 3 dp outline plus an outer ring in the same colour at 40 %,
 * so rest and focus differ in width and outline, not in colour alone. The whole card is the text
 * field's touch target, except the trailing [NameClearSlot] while it holds Clear (or, in the curtain,
 * always). Keyboard Done only leaves the field: in the sheet it must never apply the suggestion,
 * because three actions with different consequences sit below it.
 *
 * Clear (`postscan-name-clear`) only calls [onValueChange] with an empty name, then focuses the
 * field and opens the keyboard: it saves, applies and decides nothing. [interactive] `false` is the
 * handoff curtain's still copy: the glyph is drawn, but the slot has no action and eats the tap.
 */
@Composable
internal fun PostScanNameField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    blankIsError: Boolean = true,
    supportingText: String? = null,
    interactive: Boolean = true
) {
    val palette = postScanPalette()
    val focusManager = LocalFocusManager.current
    val label = stringResource(R.string.post_scan_name_label)
    val shape = BeamReviewShapes.card
    val radius = BeamReviewShapes.cardRadius
    var focused by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val valueStyle = BeamType.sectionHeader
    Column(modifier = modifier.fillMaxWidth()) {
        // The card's own bounds (the text field's semantics node is its inner text), for tests.
        Box(Modifier.testTag(PostScanReviewTestTags.NameCard)) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = false,
            maxLines = 2,
            textStyle = valueStyle.copy(color = if (enabled) palette.text else palette.textMuted),
            cursorBrush = SolidColor(palette.primary),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            modifier = Modifier
                .testTag(PostScanReviewTestTags.NameField)
                .focusRequester(focusRequester)
                .fillMaxWidth()
                .heightIn(min = BeamUi.minTouchTarget)
                .focusRing(visible = focused, color = palette.focusedBorder, radius = radius)
                .background(palette.surface, shape)
                .border(
                    width = if (focused) BeamReviewMetrics.fieldBorderFocused else BeamReviewMetrics.fieldBorderRest,
                    color = palette.focusedBorder,
                    shape = shape
                )
                .onFocusChanged { focused = it.isFocused }
                .semantics { contentDescription = label },
            decorationBox = { innerTextField ->
                // Padded inside the field, so a tap on the padding still focuses it. The end keeps the
                // slot's room whether Clear shows or not, so the name never rewraps.
                Column(
                    Modifier.padding(
                        start = BeamUi.space16, end = NameClearSlotReserve, top = BeamUi.space12, bottom = BeamUi.space12
                    )
                ) {
                    // Read once, as the field's description; drawn here so the card is the field.
                    Text(
                        text = label,
                        style = BeamType.fieldLabel,
                        color = BeamColors.current.primaryLabel,
                        modifier = Modifier.clearAndSetSemantics { testTag = PostScanReviewTestTags.NameLabel }
                    )
                    Box {
                        if (value.isBlank() && blankIsError) {
                            Text(
                                text = stringResource(R.string.rename_empty_error),
                                style = valueStyle,
                                color = palette.danger,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        innerTextField()
                    }
                }
            }
        )
        NameClearSlot(
            glyphShown = value.isNotEmpty(),
            canClear = interactive && enabled && value.isNotEmpty(),
            interactive = interactive,
            onClear = {
                onValueChange("")
                focusRequester.requestFocus()
                // Already focused with the keyboard put away: focusing again would not bring it back.
                keyboard?.show()
            },
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = BeamUi.space4)
        )
        }
        if (supportingText != null) {
            Text(
                text = supportingText,
                style = BeamType.cardMeta,
                color = palette.textMuted,
                modifier = Modifier.padding(top = BeamUi.space4)
            )
        }
    }
}

/** The text's end padding: the slot plus the card's own end padding beside it. */
private val NameClearSlotReserve = BeamUi.minTouchTarget + BeamUi.space4

/**
 * The name card's trailing slot, always [BeamUi.minTouchTarget] square inside the card. Interactive,
 * it holds Clear (`text-sub` glyph, its own Button node with its own label) while [canClear]; on the
 * way out the glyph fades with no action, so a tap during the fade clears nothing. Not interactive,
 * it draws the glyph when [glyphShown] and eats every tap, so nothing reaches the text field below.
 */
@Composable
private fun NameClearSlot(
    glyphShown: Boolean,
    canClear: Boolean,
    interactive: Boolean,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tint = postScanPalette().textSub
    val inert = if (interactive) Modifier else Modifier.pointerInput(Unit) {
        awaitEachGesture { awaitFirstDown(requireUnconsumed = false).consume() }
    }
    Box(modifier = modifier.size(BeamUi.minTouchTarget).then(inert), contentAlignment = Alignment.Center) {
        if (!interactive) {
            if (glyphShown) ClearGlyph(tint)
        } else {
            AnimatedVisibility(
                visible = canClear,
                enter = fadeIn(animationSpec = BeamMotion.fast()),
                exit = fadeOut(animationSpec = BeamMotion.fast())
            ) {
                val label = stringResource(R.string.post_scan_name_clear)
                val action = if (canClear) {
                    Modifier
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onClear)
                        .semantics { contentDescription = label }
                } else {
                    Modifier
                }
                Box(Modifier.fillMaxSize().then(action), contentAlignment = Alignment.Center) { ClearGlyph(tint) }
            }
        }
    }
}

@Composable
private fun ClearGlyph(tint: Color) {
    Icon(imageVector = BeamIcons.Close, contentDescription = null, tint = tint, modifier = Modifier.size(BeamUi.iconMd))
}

/**
 * The outer focus ring: drawn outside the card's bounds, so focusing never moves the card or the
 * cards below it.
 */
private fun Modifier.focusRing(visible: Boolean, color: Color, radius: Dp): Modifier = drawBehind {
    if (!visible) return@drawBehind
    val ring = BeamReviewMetrics.fieldFocusRing.toPx()
    val half = ring / 2f
    drawRoundRect(
        color = color.copy(alpha = BeamReviewMetrics.FOCUS_RING_ALPHA),
        topLeft = Offset(-half, -half),
        size = Size(size.width + ring, size.height + ring),
        cornerRadius = CornerRadius(radius.toPx() + half),
        style = Stroke(width = ring)
    )
}
