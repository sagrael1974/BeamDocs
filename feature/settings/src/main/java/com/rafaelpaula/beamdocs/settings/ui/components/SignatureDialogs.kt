package com.rafaelpaula.beamdocs.settings.ui.components

import com.rafaelpaula.beamdocs.core.ui.components.BeamBottomSheet
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamDestructiveConfirmDialog
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSubpage
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.settings.ui.singleLineWidth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SignatureSourceSelectionSheet(
    isReplacing: Boolean,
    onDraw: () -> Unit,
    onScan: () -> Unit,
    onPick: () -> Unit,
    onDismiss: () -> Unit
) {
    // Opens at its full height and scrolls when large text makes it taller than the window.
    BeamBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = BeamUi.sheetHorizontalPadding, vertical = BeamUi.sheetContentSpacing),
            verticalArrangement = Arrangement.spacedBy(BeamUi.sheetContentSpacing)
        ) {
            Text(
                text = stringResource(
                    if (isReplacing) R.string.settings_signature_replace_title else R.string.settings_signature_add_title
                ),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            // Where the result goes, stated before the user picks how to create it.
            Text(
                text = stringResource(
                    if (isReplacing) R.string.settings_signature_replace_body else R.string.settings_signature_add_body
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            // Same actions, labels, icons and order as the document signing sheet.
            SignatureSourceOptions(
                options = listOf(
                    SignatureSourceOption(BeamIcons.Edit, stringResource(R.string.signature_draw), onDraw),
                    SignatureSourceOption(BeamIcons.Scan, stringResource(R.string.scan_signature), onScan),
                    SignatureSourceOption(BeamIcons.Import, stringResource(R.string.pick_signature), onPick)
                )
            )
            Spacer(Modifier.height(BeamUi.space8))
        }
    }
}

@Composable
internal fun DeleteSignatureConfirmationDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    BeamDestructiveConfirmDialog(
        title = stringResource(R.string.settings_delete_signature_confirm_title),
        message = stringResource(R.string.settings_delete_signature_confirm_body),
        confirmLabel = stringResource(R.string.delete),
        onConfirm = {
            onConfirm()
            onDismiss()
        },
        onDismiss = onDismiss
    )
}

private class SignatureSourceOption(val icon: ImageVector, val label: String, val onClick: () -> Unit)

/** Three equal tiles in one row; three full-width rows when one label does not fit its tile on one line. */
@Composable
private fun SignatureSourceOptions(options: List<SignatureSourceOption>) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val labelStyle = sourceLabelStyle()
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val labelWidths = options.map { measurer.singleLineWidth(it.label, labelStyle, density) }
        if (signatureSourceTilesFit(labelWidths, available = maxWidth)) {
            Row(horizontalArrangement = Arrangement.spacedBy(BeamUi.space10)) {
                options.forEach { option ->
                    SignatureSourceSurface(option.onClick, Modifier.weight(1f)) { SignatureSourceTile(option) }
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space10)) {
                options.forEach { option ->
                    SignatureSourceSurface(option.onClick, Modifier.fillMaxWidth()) { SignatureSourceRow(option) }
                }
            }
        }
    }
}

/** One option is one target: a button named by its label, on the page fill with a hairline outline. */
@Composable
private fun SignatureSourceSurface(onClick: () -> Unit, modifier: Modifier, content: @Composable () -> Unit) {
    val palette = BeamColors.current
    Surface(
        onClick = onClick,
        modifier = modifier.semantics { role = Role.Button },
        shape = RoundedCornerShape(BeamSubpage.sourceTileRadius),
        color = palette.bg,
        contentColor = palette.text,
        border = BorderStroke(BeamUi.borderThin, palette.outline),
        content = content
    )
}

@Composable
private fun SignatureSourceTile(option: SignatureSourceOption) {
    Column(
        modifier = Modifier
            .heightIn(min = BeamSubpage.sourceTileMinHeight)
            .padding(horizontal = SignatureTilePadding, vertical = BeamUi.space12),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(BeamUi.space8, Alignment.CenterVertically)
    ) {
        SignatureSourceDisc(option.icon)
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
        SignatureSourceDisc(option.icon)
        Text(text = option.label, style = sourceLabelStyle(), modifier = Modifier.weight(1f))
    }
}

@Composable
private fun SignatureSourceDisc(icon: ImageVector) {
    val palette = BeamColors.current
    Box(
        modifier = Modifier
            .size(BeamSubpage.sourceTileDisc)
            .background(color = palette.primaryCont, shape = CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(BeamUi.iconLg),
            tint = palette.onPrimaryCont
        )
    }
}

@Composable
private fun sourceLabelStyle(): TextStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
