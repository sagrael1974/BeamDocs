package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamDialogTokens
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateAlpha

/**
 * Shared confirmation dialog for irreversible local actions.
 *
 * It keeps destructive decisions visually consistent across document, folder,
 * reminder, signature and scan-discard flows while allowing a small optional
 * explanatory block. The frame is [BeamDialogFrame]'s; the trash tile, the outlined
 * Cancel and the filled confirm are decided here. [confirmEnabled] keeps a confirm
 * that is already running from being pressed twice.
 *
 * The message is not the frame's, whose body does not scroll: at large text it scrolls
 * together with [supportingContent], so none of it is cut.
 */
@Composable
fun BeamDestructiveConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    confirmEnabled: Boolean = true,
    supportingContent: (@Composable ColumnScope.() -> Unit)? = null
) {
    BeamDialogFrame(
        title = title,
        message = null,
        onDismissRequest = onDismiss,
        modifier = modifier,
        header = { DestructiveTile() },
        fit = BeamDialogFrameFit(buttonGap = BeamDialogTokens.destructiveButtonGap),
        buttons = {
            DestructiveCancelButton(onClick = onDismiss)
            DestructiveConfirmButton(label = confirmLabel, onClick = onConfirm, enabled = confirmEnabled)
        }
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(BeamDialogTokens.blockGap)
        ) {
            BeamDialogMessage(message)
            supportingContent?.invoke(this)
        }
    }
}

/** Decoration: the title names the action, so the tile has no label of its own. */
@Composable
private fun DestructiveTile() {
    val palette = BeamColors.current
    Box(
        modifier = Modifier
            .size(BeamDialogTokens.destructiveTile)
            .background(palette.errorCont, RoundedCornerShape(BeamDialogTokens.destructiveTileRadius)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = BeamIcons.Delete,
            contentDescription = null,
            modifier = Modifier.size(BeamDialogTokens.destructiveTileIcon),
            tint = palette.error
        )
    }
}

@Composable
private fun DestructiveCancelButton(onClick: () -> Unit) {
    val palette = BeamColors.current
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.heightIn(min = BeamDialogTokens.destructiveButtonMinHeight),
        shape = RoundedCornerShape(BeamRadius.pill),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.text),
        border = BorderStroke(BeamDialogTokens.destructiveCancelBorder, BeamDialogTokens.destructiveCancelOutline),
        contentPadding = PaddingValues(
            horizontal = BeamDialogTokens.destructiveCancelPadding,
            vertical = BeamDialogTokens.destructiveButtonPaddingVertical
        )
    ) {
        DestructiveButtonLabel(stringResource(R.string.cancel))
    }
}

@Composable
private fun DestructiveConfirmButton(label: String, onClick: () -> Unit, enabled: Boolean) {
    val palette = BeamColors.current
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.heightIn(min = BeamDialogTokens.destructiveButtonMinHeight),
        shape = RoundedCornerShape(BeamRadius.pill),
        colors = ButtonDefaults.buttonColors(
            containerColor = palette.error,
            contentColor = palette.onError,
            disabledContainerColor = palette.text.copy(alpha = BeamStateAlpha.DisabledContainer),
            disabledContentColor = palette.disabledContent
        ),
        contentPadding = PaddingValues(
            horizontal = BeamDialogTokens.destructiveConfirmPadding,
            vertical = BeamDialogTokens.destructiveButtonPaddingVertical
        )
    ) {
        DestructiveButtonLabel(label)
    }
}

@Composable
private fun DestructiveButtonLabel(text: String) {
    Text(text = text, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
}
