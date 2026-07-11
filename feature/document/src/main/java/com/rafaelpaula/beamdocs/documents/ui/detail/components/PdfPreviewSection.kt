package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.shouldShowDocumentOcrBadge
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.OcrStatusPill

@Composable
internal fun PdfPreviewSection(
    document: DocumentDetailUiModel,
    onOpenPdf: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space8)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
                .clip(RoundedCornerShape(BeamRadius.lg))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .clickable(onClick = onOpenPdf),
            contentAlignment = Alignment.Center
        ) {
            if (document.thumbnailUri != null) {
                AsyncImage(
                    model = document.thumbnailUri,
                    contentDescription = stringResource(R.string.cd_document_thumbnail),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = BeamIcons.PdfDocument,
                    contentDescription = null,
                    modifier = Modifier.size(BeamUi.thumbnailMedium),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                )
            }
        }
        Text(
            text = stringResource(R.string.post_scan_preview_hint),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = BeamUi.space4)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space12),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (document.ocrStatus.shouldShowDocumentOcrBadge) {
                OcrStatusPill(status = document.ocrStatus)
            }
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = "${document.formattedDate} · ${
                    pluralStringResource(
                        R.plurals.page_count,
                        document.pageCount,
                        document.pageCount
                    )
                }",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
