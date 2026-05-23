package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.smart.categoryFolderName
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent

@Composable
internal fun DetailContent(
    document: DocumentDetailUiModel,
    isPro: Boolean,
    folders: List<FolderItem>,
    onOpenPdf: () -> Unit,
    onShare: () -> Unit,
    onSign: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit,
    onRetryOcr: () -> Unit,
    onApplySmartSuggestion: (String, String?, String?) -> Unit,
    onIgnoreSmartSuggestion: () -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    var showSmartEditDialog by remember { mutableStateOf(false) }
    var showOcrText by remember(document.id) { mutableStateOf(false) }
    val proposedFolderName = document.preferredFolderName
        ?: document.category?.let { categoryFolderName(it) }

    BeamAdaptiveContent { metrics ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    horizontal = metrics.screenPaddingHorizontal,
                    vertical = BeamUi.space16
                ),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space24)
        ) {
        DetailHeader(document = document)

        PdfPreviewSection(
            document = document,
            onOpenPdf = onOpenPdf
        )

        DocumentActionsSection(
            onOpenPdf = onOpenPdf,
            onShare = onShare,
            onRename = onRename,
            onMove = onMove
        )

        if (document.requiresSignature && !document.isSignedCopy) {
            DetailPrimaryAction(
                document = document,
                onOpenPdf = onOpenPdf,
                onSign = onSign
            )
        }

        DetailSectionLabel(text = stringResource(R.string.detail_section_info))
        DocumentInfoSection(document)

        DetailSectionLabel(text = stringResource(R.string.detail_section_text))
        DetailOcrStatusSection(
            status = document.ocrStatus,
            onRetryOcr = onRetryOcr
        )
        DetailOcrTextSection(
            extractedText = document.extractedText,
            expanded = showOcrText,
            onToggleExpanded = { showOcrText = !showOcrText },
            onCopyText = { text ->
                clipboardManager.setText(AnnotatedString(text))
            }
        )

        if (isPro && !document.suggestedName.isNullOrBlank() && document.suggestedName != document.displayName) {
            DetailSmartSuggestionCard(
                document = document,
                proposedFolderName = proposedFolderName,
                onApply = {
                    val name = document.suggestedName ?: return@DetailSmartSuggestionCard
                    onApplySmartSuggestion(name, document.category, proposedFolderName)
                },
                onEdit = { showSmartEditDialog = true },
                onIgnore = onIgnoreSmartSuggestion
            )
        } else if (!isPro && document.categoryLabel != null && document.ocrStatus == OcrStatus.DONE) {
            DetailSmartHintCard(categoryLabel = stringResource(document.categoryLabel))
        }

        DetailDangerZone(onDelete = onDelete)
        }
    }

    if (showSmartEditDialog && !document.suggestedName.isNullOrBlank()) {
        SmartSuggestionEditDialog(
            document = document,
            folders = folders,
            proposedFolderName = proposedFolderName,
            onApply = { name, category, folderName ->
                onApplySmartSuggestion(name, category, folderName)
                showSmartEditDialog = false
            },
            onDismiss = { showSmartEditDialog = false }
        )
    }
}
