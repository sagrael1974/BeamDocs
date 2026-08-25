package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamBottomSheetDragHandle
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DetailDocumentInfoSheet(
    document: DocumentDetailUiModel,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BeamBottomSheetDragHandle() },
        shape = RoundedCornerShape(topStart = BeamUi.sheetTopRadius, topEnd = BeamUi.sheetTopRadius),
        containerColor = BeamColors.current.surfaceHigh,
        contentColor = BeamColors.current.text
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BeamUi.compactPadding, vertical = BeamUi.space8)
                .padding(bottom = BeamUi.bottomSheetBottomPadding),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            Text(
                text = stringResource(R.string.post_scan_action_document_info),
                style = MaterialTheme.typography.titleMedium,
                color = BeamColors.current.text,
                fontWeight = FontWeight.SemiBold
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(BeamRadius.md),
                color = BeamColors.current.surfaceMuted,
                contentColor = BeamColors.current.text
            ) {
                Column(
                    modifier = Modifier.padding(BeamUi.space12),
                    verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
                ) {
                    FullWidthDetailInfoRow(
                        label = stringResource(R.string.review_document_name_label),
                        value = document.fileName
                    )
                    DetailInfoRow(
                        label = stringResource(R.string.detail_created_at),
                        value = document.formattedDate
                    )
                    DetailInfoRow(
                        label = stringResource(R.string.detail_file_type),
                        value = stringResource(R.string.detail_file_type_pdf)
                    )
                    document.formattedFileSize?.let { fileSize ->
                        DetailInfoRow(
                            label = stringResource(R.string.detail_file_size),
                            value = fileSize
                        )
                    }
                    DetailInfoRow(
                        label = stringResource(R.string.sort_page_count),
                        value = pluralStringResource(
                            R.plurals.page_count,
                            document.pageCount,
                            document.pageCount
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun FullWidthDetailInfoRow(
    label: String,
    value: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space4)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = BeamColors.current.textMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = BeamColors.current.text,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun DetailInfoRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(0.42f),
            style = MaterialTheme.typography.labelMedium,
            color = BeamColors.current.textMuted,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            modifier = Modifier.weight(0.58f),
            style = MaterialTheme.typography.bodyMedium,
            color = BeamColors.current.text,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
