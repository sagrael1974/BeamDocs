package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextBlock
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextEntitySpan
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.OcrTextEntityReader
import com.rafaelpaula.beamdocs.documents.domain.ocr.formatting.CanonicalOcrTextLayoutMapper
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OcrTextViewerDialog(
    title: String,
    text: String,
    layoutJson: String? = null,
    onDismiss: () -> Unit,
    onCopyAll: (String) -> Unit
) {
    val palette = postScanPalette()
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
                                    text = wordCountText,
                                    maxLines = 1,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted
                                )
                            }
                        },
                        navigationIcon = {
                            IconButton(onClick = onDismiss) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.cd_back_button)
                                )
                            }
                        },
                        actions = {
                            IconButton(onClick = { onCopyAll(layout.plainText) }) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = stringResource(R.string.ocr_text_copy_all)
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
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .background(palette.bg)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = BeamUi.space16, vertical = BeamUi.space12),
                        verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
                    ) {
                        SelectionContainer {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
                            ) {
                                readableBlocks.forEach { block ->
                                    OcrTextBlockView(
                                        block = block,
                                        entitySpans = entitySpans,
                                        textColor = palette.textSub,
                                        highlightColor = palette.primary.copy(alpha = 0.24f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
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

internal fun buildHighlightedBlockText(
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
