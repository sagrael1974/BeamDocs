package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayoutCodec
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextBlock
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextEntitySpan
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.OcrTextEntityReader
import com.rafaelpaula.beamdocs.documents.domain.ocr.formatting.CanonicalOcrTextLayoutMapper
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.OcrStatusPill
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OcrTextViewerDialog(
    title: String,
    text: String,
    layoutJson: String? = null,
    ocrStatus: OcrStatus? = null,
    smartSummary: String? = null,
    suggestedName: String? = null,
    folderName: String? = null,
    privacyNote: String? = null,
    canRetryOcr: Boolean = false,
    onDismiss: () -> Unit,
    onCopyAll: (String) -> Unit,
    onShareText: ((String) -> Unit)? = null,
    onRetryOcr: (() -> Unit)? = null
) {
    val palette = postScanPalette()
    val layoutData = rememberOcrLayoutData(text, layoutJson)
    val substatus = ocrViewerSubstatus(ocrStatus, layoutData.wordCountText)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = palette.bg
        ) {
            Scaffold(
                containerColor = palette.bg,
                topBar = {
                    TopAppBar(
                        title = {
                            Column {
                                Text(
                                    text = title,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = substatus,
                                    maxLines = 1,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted
                                )
                            }
                        },
                        navigationIcon = {
                            IconButton(onClick = onDismiss) {
                                Icon(
                                    imageVector = BeamIcons.Back,
                                    contentDescription = stringResource(R.string.cd_back_button)
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = palette.bg,
                            navigationIconContentColor = palette.text,
                            titleContentColor = palette.text,
                            actionIconContentColor = palette.text
                        )
                    )
                }
            ) { padding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .background(palette.bg)
                        .padding(horizontal = BeamUi.space16, vertical = BeamUi.space12),
                    verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
                ) {
                    if (ocrStatus != null) {
                        OcrStatusPill(status = ocrStatus)
                    }
                    OcrTextActionColumn(
                        plainText = layoutData.plainText,
                        canShare = onShareText != null,
                        canRetryOcr = canRetryOcr && onRetryOcr != null,
                        onCopyAll = onCopyAll,
                        onShareText = { value -> onShareText?.invoke(value) },
                        onRetryOcr = { onRetryOcr?.invoke() }
                    )
                    OcrRecognizedTextSurface(
                        layoutData = layoutData,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        textColor = palette.textSub,
                        highlightColor = palette.primary.copy(alpha = 0.24f)
                    )
                    OcrSmartSummary(
                        smartSummary = smartSummary,
                        suggestedName = suggestedName,
                        folderName = folderName,
                        privacyNote = privacyNote,
                        textColor = palette.text,
                        subTextColor = palette.textSub,
                        mutedTextColor = palette.textMuted
                    )
                }
            }
        }
    }
}

@Composable
fun OcrTextViewerSheetContent(
    modifier: Modifier = Modifier,
    title: String,
    text: String?,
    ocrStatus: OcrStatus,
    layoutJson: String? = null,
    smartSummary: String? = null,
    suggestedName: String? = null,
    folderName: String? = null,
    privacyNote: String? = null,
    canRetryOcr: Boolean,
    onCopyAll: (String) -> Unit,
    onShareText: (String) -> Unit,
    onRetryOcr: () -> Unit
) {
    val palette = postScanPalette()
    val safeText = text.orEmpty()
    val layoutData = rememberOcrLayoutData(safeText, layoutJson)
    val substatus = ocrViewerSubstatus(ocrStatus, layoutData.wordCountText)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = BeamUi.space20)
            .padding(bottom = BeamUi.space24),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = substatus,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    maxLines = 1
                )
            }
            OcrStatusPill(status = ocrStatus)
        }

        OcrTextActionColumn(
            plainText = layoutData.plainText,
            canShare = true,
            canRetryOcr = canRetryOcr,
            onCopyAll = onCopyAll,
            onShareText = onShareText,
            onRetryOcr = onRetryOcr
        )

        OcrRecognizedTextSurface(
            layoutData = layoutData,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = true),
            textColor = palette.textSub,
            highlightColor = palette.primary.copy(alpha = 0.24f)
        )

        OcrSmartSummary(
            smartSummary = smartSummary,
            suggestedName = suggestedName,
            folderName = folderName,
            privacyNote = privacyNote,
            textColor = palette.text,
            subTextColor = palette.textSub,
            mutedTextColor = palette.textMuted
        )
    }
}

@Composable
private fun OcrTextActionColumn(
    plainText: String,
    canShare: Boolean,
    canRetryOcr: Boolean,
    onCopyAll: (String) -> Unit,
    onShareText: (String) -> Unit,
    onRetryOcr: () -> Unit
) {
    val hasText = plainText.isNotBlank()
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
    ) {
        TextButton(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = BeamUi.minTouchTarget),
            onClick = { onCopyAll(plainText) },
            enabled = hasText
        ) {
            Icon(
                BeamIcons.Copy,
                contentDescription = null,
                modifier = Modifier.size(BeamUi.iconSm)
            )
            Spacer(Modifier.width(BeamUi.space8))
            Text(
                text = stringResource(R.string.ocr_text_copy_all),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (canShare) {
            TextButton(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = BeamUi.minTouchTarget),
                onClick = { onShareText(plainText) },
                enabled = hasText
            ) {
                Icon(
                    BeamIcons.Share,
                    contentDescription = null,
                    modifier = Modifier.size(BeamUi.iconSm)
                )
                Spacer(Modifier.width(BeamUi.space8))
                Text(
                    text = stringResource(R.string.share),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (canRetryOcr) {
            TextButton(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = BeamUi.minTouchTarget),
                onClick = onRetryOcr
            ) {
                Text(
                    text = stringResource(R.string.ocr_retry),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun OcrRecognizedTextSurface(
    layoutData: OcrLayoutData,
    modifier: Modifier,
    textColor: Color,
    highlightColor: Color
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(BeamRadius.lg),
        tonalElevation = BeamUi.space4
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(BeamUi.space16),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
        ) {
            if (layoutData.readableBlocks.isEmpty()) {
                Text(
                    text = stringResource(R.string.ocr_text_empty_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = textColor
                )
            } else {
                SelectionContainer {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
                    ) {
                        layoutData.readableBlocks.forEach { block ->
                            OcrTextBlockView(
                                block = block,
                                entitySpans = layoutData.entitySpans,
                                textColor = textColor,
                                highlightColor = highlightColor
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OcrSmartSummary(
    smartSummary: String?,
    suggestedName: String?,
    folderName: String?,
    privacyNote: String?,
    textColor: Color,
    subTextColor: Color,
    mutedTextColor: Color
) {
    if (
        smartSummary.isNullOrBlank() &&
        suggestedName.isNullOrBlank() &&
        folderName.isNullOrBlank() &&
        privacyNote.isNullOrBlank()
    ) {
        return
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
    ) {
        Text(
            text = stringResource(R.string.smart_suggestion_title),
            style = MaterialTheme.typography.titleSmall,
            color = textColor
        )
        smartSummary?.takeIf { it.isNotBlank() }?.let {
            Text(text = it, style = MaterialTheme.typography.bodyMedium, color = subTextColor)
        }
        suggestedName?.takeIf { it.isNotBlank() }?.let {
            Text(
                text = "${stringResource(R.string.smart_suggested_name)}: $it",
                style = MaterialTheme.typography.bodyMedium,
                color = subTextColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        folderName?.takeIf { it.isNotBlank() }?.let {
            Text(
                text = "${stringResource(R.string.smart_folder)}: $it",
                style = MaterialTheme.typography.bodyMedium,
                color = subTextColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        privacyNote?.takeIf { it.isNotBlank() }?.let {
            Text(text = it, style = MaterialTheme.typography.bodySmall, color = mutedTextColor)
        }
    }
}

@Composable
private fun OcrTextBlockView(
    block: OcrTextBlock,
    entitySpans: List<OcrTextEntitySpan>,
    textColor: Color,
    highlightColor: Color
) {
    Text(
        text = remember(block, entitySpans, highlightColor) {
            buildHighlightedBlockText(
                block = block,
                entitySpans = entitySpans,
                highlightStyle = SpanStyle(
                    background = highlightColor,
                    fontWeight = FontWeight.Medium
                )
            )
        },
        modifier = Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.bodyMedium.copy(
            lineHeight = MaterialTheme.typography.bodyMedium.fontSize * 1.45f,
            fontFamily = FontFamily.Default
        ),
        color = textColor
    )
}

@Composable
private fun rememberOcrLayoutData(
    text: String,
    layoutJson: String?
): OcrLayoutData {
    val entityReader = remember { OcrTextEntityReader.default() }
    val fallbackReadResult = remember(text, entityReader) { entityReader.read(text) }
    val layout = remember(layoutJson, fallbackReadResult.layout) {
        layoutJson
            ?.let { json -> runCatching { CanonicalOcrLayoutCodec.decode(json) }.getOrNull() }
            ?.let { canonical -> CanonicalOcrTextLayoutMapper.toLayout(canonical) }
            ?.takeIf { it.blocks.isNotEmpty() && it.plainText.isNotBlank() }
            ?: fallbackReadResult.layout
    }
    val entitySpans = remember(layout.plainText, entityReader) {
        entityReader.read(layout.plainText).entities
    }
    val readableBlocks = remember(layout) {
        layout.blocks.filter { block -> block.lines.any { it.text.isNotBlank() } }
    }
    val wordCount = remember(layout.plainText) {
        layout.plainText
            .trim()
            .takeIf { it.isNotBlank() }
            ?.split(Regex("\\s+"))
            ?.size
            ?: 0
    }
    val wordCountText = pluralStringResource(R.plurals.ocr_word_count, wordCount, wordCount)
    return OcrLayoutData(
        plainText = layout.plainText,
        readableBlocks = readableBlocks,
        entitySpans = entitySpans,
        wordCountText = wordCountText
    )
}

@Composable
private fun ocrViewerSubstatus(
    ocrStatus: OcrStatus?,
    wordCountText: String
): String {
    val statusText = when (ocrStatus) {
        OcrStatus.DONE -> stringResource(R.string.detail_meta_text_detected)
        OcrStatus.PENDING,
        OcrStatus.PROCESSING -> stringResource(R.string.detail_meta_ocr_running)
        OcrStatus.FAILED -> stringResource(R.string.detail_meta_ocr_failed)
        OcrStatus.NO_TEXT,
        OcrStatus.NONE -> stringResource(R.string.detail_meta_no_text)
        null -> null
    }
    return if (ocrStatus == OcrStatus.DONE && statusText != null) {
        statusText + " \u00B7 " + wordCountText
    } else {
        statusText ?: wordCountText
    }
}

private data class OcrLayoutData(
    val plainText: String,
    val readableBlocks: List<OcrTextBlock>,
    val entitySpans: List<OcrTextEntitySpan>,
    val wordCountText: String
)

fun buildHighlightedBlockText(
    block: OcrTextBlock,
    entitySpans: List<OcrTextEntitySpan>,
    highlightStyle: SpanStyle
): AnnotatedString {
    val blockText = block.lines.joinToString("\n") { it.text }
    return buildAnnotatedString {
        append(blockText)
        entitySpans
            .filter { it.startOffset >= block.startOffset && it.endOffset <= block.endOffset }
            .forEach { span ->
                val localStart = span.startOffset - block.startOffset
                val localEnd = span.endOffset - block.startOffset
                if (localStart >= 0 && localStart < localEnd && localEnd <= blockText.length) {
                    addStyle(highlightStyle, localStart, localEnd)
                }
            }
    }
}
