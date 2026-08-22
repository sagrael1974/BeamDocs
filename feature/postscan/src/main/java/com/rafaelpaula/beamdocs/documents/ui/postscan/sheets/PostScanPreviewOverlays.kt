package com.rafaelpaula.beamdocs.documents.ui.postscan.sheets

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamBottomSheetDragHandle
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.OcrTextViewerActions
import com.rafaelpaula.beamdocs.documents.ui.contract.OcrTextViewerContent
import com.rafaelpaula.beamdocs.documents.ui.contract.OcrTextViewerSheetContent
import com.rafaelpaula.beamdocs.documents.ui.contract.sharePlainText
import com.rafaelpaula.beamdocs.documents.ui.contract.needsRecovery
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.FullDocumentPreviewDialog
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanPreviewOverlayActions

/**
 * The two overlays that show the scan itself: the full-page preview dialog and
 * the recognized-text viewer. Both are read-only views of the staged document,
 * so neither touches the review draft.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PostScanPreviewOverlays(
    document: DocumentDetailUiModel,
    title: String,
    previewBitmap: Bitmap?,
    isPreviewLoading: Boolean,
    showFullPreview: Boolean,
    showOcrTextViewer: Boolean,
    actions: PostScanPreviewOverlayActions
) {
    if (showFullPreview) {
        FullDocumentPreviewDialog(
            title = title,
            pageCount = document.pageCount,
            pageBitmap = previewBitmap,
            thumbnailUri = document.thumbnailUri,
            isLoading = isPreviewLoading,
            onDismiss = actions.onDismissFullPreview,
            onShare = actions.onShare,
            onPrint = actions.onPrint
        )
    }

    if (showOcrTextViewer) {
        val context = LocalContext.current
        val clipboardManager = LocalClipboardManager.current
        val textCopiedMessage = stringResource(R.string.ocr_text_copied)
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = actions.onDismissOcrTextViewer,
            sheetState = sheetState,
            modifier = Modifier.fillMaxHeight(0.92f),
            dragHandle = { BeamBottomSheetDragHandle() },
            shape = RoundedCornerShape(topStart = BeamUi.sheetTopRadius, topEnd = BeamUi.sheetTopRadius),
            containerColor = BeamColors.current.surfaceHigh,
            contentColor = BeamColors.current.text
        ) {
            OcrTextViewerSheetContent(
                content = OcrTextViewerContent(
                    title = stringResource(R.string.ocr_text_title),
                    text = document.extractedText,
                    ocrStatus = document.ocrStatus,
                    layoutJson = document.ocrLayoutJson
                ),
                actions = OcrTextViewerActions(
                    canShare = true,
                    canRetryOcr = document.ocrStatus.needsRecovery,
                    onCopyAll = { text ->
                        clipboardManager.setText(AnnotatedString(text))
                        Toast.makeText(context, textCopiedMessage, Toast.LENGTH_SHORT).show()
                    },
                    onShareText = { text -> sharePlainText(context, text) },
                    onRetryOcr = {
                        actions.onDismissOcrTextViewer()
                        actions.onRetryOcr()
                    }
                ),
                modifier = Modifier.fillMaxHeight()
            )
        }
    }
}
