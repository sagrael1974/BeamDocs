package com.rafaelpaula.beamdocs.settings.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.layout.singleLineWidth
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSubpage
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.SurfaceLight
import com.rafaelpaula.beamdocs.settings.ui.GroupedRowLeadingIcon
import com.rafaelpaula.beamdocs.settings.ui.longestWordWidth
import com.rafaelpaula.beamdocs.settings.ui.settingsTonalButtonColors
import com.rafaelpaula.beamdocs.settings.ui.wrappedLineCount
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem

/** The signature card's content (Options in B, P3); the group card around it already pads space6 above and below. */
@Composable
internal fun MySignatureSection(
    savedSignature: SignatureItem?,
    signatureBitmap: android.graphics.Bitmap?,
    onAddClick: () -> Unit,
    onReplaceClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    if (savedSignature == null) {
        EmptySignature(onAddClick)
        return
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = BeamUi.space16, vertical = BeamUi.space16 - BeamUi.space6),
        verticalArrangement = Arrangement.spacedBy(BeamSubpage.signatureContentGap)
    ) {
        SignaturePreview(signatureBitmap, onReplaceClick)
        SignatureStatus()
        SignatureActions(onReplaceClick = onReplaceClick, onDeleteClick = onDeleteClick)
    }
}

/** What a signature is for and "add": at the end of the row while the text keeps to two lines, else under the text at full width. */
@Composable
private fun EmptySignature(onAddClick: () -> Unit) {
    val description = stringResource(R.string.settings_my_signature_desc)
    val addLabel = stringResource(R.string.settings_add_signature)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = BeamUi.space20, vertical = BeamUi.space20 - BeamUi.space6)
    ) {
        val descriptionStyle = MaterialTheme.typography.bodyMedium
        val beside = signatureAddFitsBeside(
            longestWord = measurer.longestWordWidth(description, descriptionStyle, density),
            addLabel = measurer.singleLineWidth(addLabel, MaterialTheme.typography.labelLarge, density),
            available = maxWidth,
            descriptionLines = { width -> measurer.wrappedLineCount(description, descriptionStyle, width, density) }
        )
        Column(verticalArrangement = Arrangement.spacedBy(BeamSubpage.signatureContentGap)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(BeamSubpage.signatureContentGap)
            ) {
                GroupedRowLeadingIcon(icon = BeamIcons.Edit)
                Text(
                    text = description,
                    style = descriptionStyle,
                    // A description is never cut: it wraps and the card grows (UI System, Settings).
                    color = BeamColors.current.textSub,
                    modifier = Modifier.weight(1f)
                )
                if (beside) AddSignatureButton(addLabel, onAddClick)
            }
            if (!beside) AddSignatureButton(addLabel, onAddClick, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun AddSignatureButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = BeamUi.buttonHeight),
        contentPadding = SignatureButtonPaddingValues
    ) {
        Text(text = label, textAlign = TextAlign.Center)
    }
}

/** The stored signature on light paper in both modes, because its ink is dark. A tap asks to replace it. */
@Composable
private fun SignaturePreview(signatureBitmap: android.graphics.Bitmap?, onReplaceClick: () -> Unit) {
    val shape = RoundedCornerShape(BeamRadius.xl)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = BeamSubpage.signaturePreviewMinHeight)
            .clip(shape)
            .clickable { onReplaceClick() },
        shape = shape,
        color = SurfaceLight,
        border = BorderStroke(BeamUi.borderThin, BeamColors.current.outline)
    ) {
        Box(contentAlignment = Alignment.Center) {
            // Decrypted in the ViewModel and passed in as a bitmap — never a path
            // through Coil, which would leave a plaintext copy in the disk cache.
            if (signatureBitmap != null) {
                Image(
                    bitmap = signatureBitmap.asImageBitmap(),
                    contentDescription = stringResource(R.string.cd_signature_preview),
                    modifier = Modifier.padding(BeamUi.signaturePreviewPadding),
                    contentScale = ContentScale.Fit
                )
            }
        }
    }
}

@Composable
private fun SignatureStatus() {
    val palette = BeamColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = BeamSubpage.signatureStatusInset),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
    ) {
        Box(
            modifier = Modifier
                .size(BeamSubpage.signatureStatusDisc)
                .background(color = palette.primaryCont, shape = CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = BeamIcons.Check,
                contentDescription = null,
                tint = palette.onPrimaryCont,
                modifier = Modifier.size(BeamUi.iconLg)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.settings_signature_saved_local),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = palette.text
            )
            Text(
                text = stringResource(R.string.premium_status_saved_locally),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = palette.textSub
            )
        }
    }
}

/** "Replace" and "delete" at their own widths where both labels fit on one line, else full width, stacked. */
@Composable
private fun SignatureActions(onReplaceClick: () -> Unit, onDeleteClick: () -> Unit) {
    val replaceLabel = stringResource(R.string.settings_replace_signature)
    val deleteLabel = stringResource(R.string.settings_delete_signature)
    val labelStyle = MaterialTheme.typography.labelLarge
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val sideBySide = signatureActionsFitSideBySide(
            replaceLabel = measurer.singleLineWidth(replaceLabel, labelStyle, density),
            deleteLabel = measurer.singleLineWidth(deleteLabel, labelStyle, density),
            available = maxWidth
        )
        if (sideBySide) {
            Row(horizontalArrangement = Arrangement.spacedBy(BeamUi.space10)) {
                ReplaceSignatureButton(replaceLabel, onReplaceClick)
                DeleteSignatureButton(deleteLabel, onDeleteClick)
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space10)) {
                ReplaceSignatureButton(replaceLabel, onReplaceClick, Modifier.fillMaxWidth())
                DeleteSignatureButton(deleteLabel, onDeleteClick, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun ReplaceSignatureButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = BeamUi.buttonHeight),
        colors = settingsTonalButtonColors(),
        contentPadding = SignatureButtonPaddingValues
    ) {
        SignatureActionContent(BeamIcons.Edit, label)
    }
}

/** Outlined in the error role: it only opens the confirmation, which owns the deletion. */
@Composable
private fun DeleteSignatureButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val danger = BeamColors.current.danger
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = BeamUi.buttonHeight),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = danger),
        border = BorderStroke(BeamSubpage.dangerOutline, danger),
        contentPadding = SignatureButtonPaddingValues
    ) {
        SignatureActionContent(BeamIcons.Delete, label)
    }
}

@Composable
private fun SignatureActionContent(icon: ImageVector, label: String) {
    Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(BeamUi.iconMd))
    Spacer(Modifier.width(BeamUi.space8))
    Text(text = label, textAlign = TextAlign.Center)
}

private val SignatureButtonPaddingValues = PaddingValues(horizontal = SignatureButtonPadding, vertical = BeamUi.space8)
