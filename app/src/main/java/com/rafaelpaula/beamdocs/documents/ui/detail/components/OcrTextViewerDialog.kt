package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextBlock
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextEntitySpan
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextEntityType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.GlobalOcrTextEntityDetector
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.OcrTextEntityDetectorRegistry
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.OcrTextLayoutFormatter
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.PolishOcrTextEntityDetector
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OcrTextViewerDialog(
    title: String,
    text: String,
    onDismiss: () -> Unit,
    onCopyAll: (String) -> Unit
) {
    val palette = postScanPalette()
    val layout = remember(text) { OcrTextLayoutFormatter().format(text) }
    val entitySpans = remember(layout) {
        OcrTextEntityDetectorRegistry(
            globalDetectors = listOf(GlobalOcrTextEntityDetector()),
            countrySpecificDetectors = mapOf("PL" to listOf(PolishOcrTextEntityDetector()))
        ).detect(layout, countryCode = "PL")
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
    val entityCountText = pluralStringResource(
        R.plurals.ocr_entity_highlight_count,
        entitySpans.size,
        entitySpans.size
    )
    val entitySummaries = remember(layout.plainText, entitySpans) {
        entitySpans.toTopEntitySummaries(layout.plainText)
    }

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
                                    text = "$wordCountText · $entityCountText",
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
                    SelectionContainer {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = BeamUi.space16, vertical = BeamUi.space12),
                            verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
                        ) {
                            if (entitySummaries.isNotEmpty()) {
                                OcrEntitySummaryStrip(
                                    summaries = entitySummaries,
                                    containerColor = palette.primary.copy(alpha = 0.12f),
                                    textColor = palette.text,
                                    labelColor = palette.primary
                                )
                            }
                            layout.blocks.forEach { block ->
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

@Composable
private fun OcrEntitySummaryStrip(
    summaries: List<OcrEntitySummary>,
    containerColor: Color,
    textColor: Color,
    labelColor: Color
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = containerColor,
        shape = RoundedCornerShape(BeamRadius.md)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = BeamUi.space12, vertical = BeamUi.space8),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            summaries.forEach { summary ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = BeamUi.space24),
                    horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
                ) {
                    Text(
                        text = stringResource(summary.labelRes),
                        style = MaterialTheme.typography.labelMedium,
                        color = labelColor,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = summary.value,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelMedium,
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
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
            .filter { it.startOffset < block.endOffset && it.endOffset > block.startOffset }
            .forEach { span ->
                val localStart = (span.startOffset - block.startOffset).coerceAtLeast(0)
                val localEnd = (span.endOffset - block.startOffset).coerceAtMost(blockText.length)
                if (localStart < localEnd) {
                    addStyle(highlightStyle, localStart, localEnd)
                }
            }
    }
}

internal data class OcrEntitySummary(
    val type: OcrTextEntityType,
    val labelRes: Int,
    val value: String
)

internal fun List<OcrTextEntitySpan>.toTopEntitySummaries(
    plainText: String,
    limit: Int = 2
): List<OcrEntitySummary> =
    sortedWith(compareBy<OcrTextEntitySpan> { it.type.summaryPriority() }.thenBy { it.startOffset })
        .distinctBy { it.type }
        .take(limit)
        .map { span ->
            OcrEntitySummary(
                type = span.type,
                labelRes = span.type.labelRes(),
                value = plainText.substring(span.startOffset, span.endOffset)
            )
        }

private fun OcrTextEntityType.summaryPriority(): Int = when (this) {
    OcrTextEntityType.AMOUNT -> 0
    OcrTextEntityType.IBAN -> 1
    OcrTextEntityType.BANK_ACCOUNT -> 2
    OcrTextEntityType.DATE -> 3
    OcrTextEntityType.EMAIL -> 4
    OcrTextEntityType.PHONE -> 5
    OcrTextEntityType.URL -> 6
    OcrTextEntityType.REFERENCE -> 7
}

private fun OcrTextEntityType.labelRes(): Int = when (this) {
    OcrTextEntityType.AMOUNT -> R.string.ocr_entity_amount
    OcrTextEntityType.IBAN -> R.string.ocr_entity_iban
    OcrTextEntityType.BANK_ACCOUNT -> R.string.ocr_entity_bank_account
    OcrTextEntityType.DATE -> R.string.ocr_entity_date
    OcrTextEntityType.EMAIL -> R.string.ocr_entity_email
    OcrTextEntityType.PHONE -> R.string.ocr_entity_phone
    OcrTextEntityType.URL -> R.string.ocr_entity_url
    OcrTextEntityType.REFERENCE -> R.string.ocr_entity_reference
}
