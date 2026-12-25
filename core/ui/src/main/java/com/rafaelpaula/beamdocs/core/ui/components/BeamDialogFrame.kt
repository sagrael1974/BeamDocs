package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.layout.wholeWordRoleIndex
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamDialogTokens
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * The one dialog frame in BeamDocs: window, surface, title, message, content and
 * the button row.
 *
 * [BeamDialog], [BeamDestructiveConfirmDialog] and [BeamUnsavedChangesDialog]
 * differ only in what their buttons mean, so all render through this frame
 * instead of each repeating the layout. Before it existed the app mixed Material's default
 * `AlertDialog` - headline title, square buttons, filled or text confirm by call
 * site - with the hand-built destructive dialog. A guard test pins that nothing
 * else in production opens a `Dialog` or an `AlertDialog`.
 *
 * Dismissal stays with the window: Back and a tap outside the surface both call
 * [onDismissRequest], so a caller that must not be dismissed while it works
 * guards inside that lambda, as it did before.
 *
 * [header] is drawn above the title, start aligned. [buttonGap] is the space between the buttons.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BeamDialogFrame(
    title: String,
    message: String?,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    header: (@Composable () -> Unit)? = null,
    buttonGap: Dp = BeamUi.space8,
    buttons: @Composable FlowRowScope.() -> Unit,
    content: (@Composable ColumnScope.() -> Unit)? = null
) {
    val palette = BeamColors.current
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .widthIn(max = BeamUi.dialogMaxWidth)
                .padding(horizontal = BeamUi.space24)
                .semantics { paneTitle = title },
            shape = MaterialTheme.shapes.extraLarge,
            color = BeamDialogTokens.container,
            contentColor = palette.text,
            tonalElevation = BeamElevation.none,
            shadowElevation = BeamElevation.modal,
            // White stands out on the dimmed screen by itself; the dark step keeps its hairline.
            border = if (palette.isDark) BorderStroke(BeamUi.borderHairline, BeamSurface.borderSubtle) else null
        ) {
            Column(
                modifier = Modifier.padding(
                    start = BeamDialogTokens.paddingHorizontal,
                    top = BeamDialogTokens.paddingTop,
                    end = BeamDialogTokens.paddingHorizontal,
                    bottom = BeamDialogTokens.paddingBottom
                )
            ) {
                header?.let { draw ->
                    draw()
                    Spacer(Modifier.height(BeamDialogTokens.headerGap))
                }
                BeamDialogTitle(title)
                // The body may shrink so the buttons stay on screen in a short
                // window, the way Material's AlertDialog keeps them.
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(top = BeamDialogTokens.blockGap),
                    verticalArrangement = Arrangement.spacedBy(BeamDialogTokens.blockGap)
                ) {
                    message?.let { text -> BeamDialogMessage(text) }
                    content?.invoke(this)
                }
                Spacer(Modifier.height(BeamDialogTokens.buttonsGap))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(buttonGap, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(buttonGap),
                    content = buttons
                )
            }
        }
    }
}

/** The title steps down only when one of its words would break, as at 200% text on a narrow phone. */
@Composable
private fun BeamDialogTitle(title: String) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val roles = dialogTitleRoles(MaterialTheme.typography)
        val measurer = rememberTextMeasurer()
        val available = constraints.maxWidth
        val index = remember(title, roles, available, measurer) {
            measurer.wholeWordRoleIndex(title, roles, available)
        }
        Text(text = title, style = roles[index])
    }
}

/** Existing roles of the theme, largest first: 24, 22 and 19 sp in Redesign B. */
private fun dialogTitleRoles(typography: Typography): List<TextStyle> = listOf(
    typography.headlineMedium,
    typography.headlineSmall,
    typography.titleLarge
)

/**
 * A dialog's message text, as the frame renders its `message`. The frame's body shrinks but does
 * not scroll, so a dialog whose message must scroll together with its own content passes no
 * `message` and renders this as the first item of its scrolling content instead.
 */
@Composable
fun BeamDialogMessage(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.bodyMedium,
        color = BeamColors.current.textSub
    )
}

/**
 * What a text-style confirm button means. The frame owns how each one looks. `Destructive` is the
 * exit question's Discard; [BeamDestructiveConfirmDialog] has its own filled confirm.
 */
internal enum class BeamDialogConfirmTone { Neutral, Destructive }

@Composable
internal fun BeamDialogDismissButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    label: String = stringResource(R.string.cancel)
) {
    val palette = BeamColors.current
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.heightIn(min = BeamUi.minTouchTarget),
        colors = ButtonDefaults.textButtonColors(
            contentColor = palette.textSub,
            disabledContentColor = palette.disabledContent
        )
    ) {
        BeamDialogButtonLabel(label)
    }
}

@Composable
internal fun BeamDialogConfirmButton(
    label: String,
    onClick: () -> Unit,
    tone: BeamDialogConfirmTone,
    enabled: Boolean = true,
    busy: Boolean = false
) {
    val palette = BeamColors.current
    // A neutral confirm is plain primary text (the label role). Only a destructive one carries a
    // tinted container, so an irreversible choice never looks like an ordinary one.
    val (content, container) = when (tone) {
        BeamDialogConfirmTone.Neutral -> palette.primaryLabel to Color.Transparent
        BeamDialogConfirmTone.Destructive -> palette.danger to palette.dangerCont
    }
    // Busy is not disabled: the button cannot be pressed (and says so to accessibility, beside
    // the spinner's progress), but it keeps its colours while its work runs.
    val colors = if (busy) {
        ButtonDefaults.textButtonColors(
            contentColor = content,
            containerColor = container,
            disabledContentColor = content,
            disabledContainerColor = container
        )
    } else {
        ButtonDefaults.textButtonColors(
            contentColor = content,
            containerColor = container,
            disabledContentColor = palette.disabledContent
        )
    }
    TextButton(
        onClick = onClick,
        enabled = enabled && !busy,
        modifier = Modifier.heightIn(min = BeamUi.minTouchTarget),
        shape = RoundedCornerShape(BeamRadius.pill),
        colors = colors
    ) {
        if (busy) {
            CircularProgressIndicator(
                modifier = Modifier
                    .size(BeamUi.iconSm)
                    .testTag(BEAM_DIALOG_CONFIRM_SPINNER_TAG),
                color = content,
                strokeWidth = BeamUi.borderThin * 2
            )
            Spacer(Modifier.width(BeamUi.space8))
        }
        BeamDialogButtonLabel(label)
    }
}

@Composable
private fun BeamDialogButtonLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold
    )
}
