package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailUiModel

@Composable
internal fun DetailPrimaryAction(
    document: DocumentDetailUiModel,
    onOpenPdf: () -> Unit,
    onSign: () -> Unit
) {
    val shouldSign = document.requiresSignature && !document.isSignedCopy
    Button(
        onClick = if (shouldSign) onSign else onOpenPdf,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = BeamUi.buttonHeight),
        shape = RoundedCornerShape(BeamRadius.md),
        contentPadding = PaddingValues(vertical = BeamUi.space12)
    ) {
        Icon(
            imageVector = if (shouldSign) Icons.Default.Draw else Icons.AutoMirrored.Filled.OpenInNew,
            contentDescription = null,
            modifier = Modifier.size(BeamUi.iconMd)
        )
        Spacer(Modifier.width(BeamUi.space8))
        Text(
            text = stringResource(if (shouldSign) R.string.sign_document_action else R.string.open_pdf),
            maxLines = 2
        )
    }
}
