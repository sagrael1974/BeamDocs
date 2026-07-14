package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * Shared confirmation dialog for irreversible local actions.
 *
 * It keeps destructive decisions visually consistent across document, folder,
 * reminder and signature flows while allowing a small optional explanatory block.
 */
@Composable
fun BeamDestructiveConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    supportingContent: (@Composable ColumnScope.() -> Unit)? = null
) {
    val palette = BeamColors.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .widthIn(max = BeamUi.dialogMaxWidth)
                .padding(horizontal = BeamUi.space24),
            shape = RoundedCornerShape(BeamRadius.xl),
            color = BeamSurface.surfaceFloating,
            contentColor = palette.text,
            tonalElevation = BeamElevation.none,
            shadowElevation = BeamElevation.modal,
            border = BorderStroke(BeamUi.borderHairline, BeamSurface.borderSubtle)
        ) {
            androidx.compose.foundation.layout.Column(
                modifier = Modifier.padding(
                    horizontal = BeamUi.space24,
                    vertical = BeamUi.space20
                )
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.heightIn(min = BeamUi.space12))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSub
                )
                supportingContent?.let { content ->
                    Spacer(Modifier.heightIn(min = BeamUi.space12))
                    content()
                }
                Spacer(Modifier.heightIn(min = BeamUi.space12))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Spacer(Modifier.weight(1f))
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = BeamUi.minTouchTarget),
                        colors = ButtonDefaults.textButtonColors(contentColor = palette.textSub)
                    ) {
                        Text(
                            text = stringResource(R.string.cancel),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(Modifier.width(BeamUi.space8))
                    TextButton(
                        onClick = onConfirm,
                        modifier = Modifier.heightIn(min = BeamUi.minTouchTarget),
                        shape = RoundedCornerShape(BeamRadius.pill),
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = palette.danger,
                            containerColor = palette.dangerCont
                        )
                    ) {
                        Text(
                            text = confirmLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
