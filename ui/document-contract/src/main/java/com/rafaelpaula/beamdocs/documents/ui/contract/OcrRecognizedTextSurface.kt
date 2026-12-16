package com.rafaelpaula.beamdocs.documents.ui.contract

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextBlock
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextEntitySpan
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus

@Composable
internal fun OcrRecognizedTextSurface(
    viewerText: OcrViewerText?,
    modifier: Modifier,
    textColor: Color,
    highlightStyle: SpanStyle,
    palette: PostScanPalette,
    isRefreshing: Boolean,
    ocrStatus: OcrStatus?,
    bodyNestedScrollConnection: NestedScrollConnection? = null
) {
    val contentAlpha by animateFloatAsState(
        targetValue = if (isRefreshing && viewerText?.readableBlocks?.isNotEmpty() == true) 0.58f else 1f,
        label = "ocrTextRefreshAlpha"
    )
    val scrollState = rememberScrollState()
    // The text well of board `B-OCR-Tekst`: the screen background role, rounded, no outline.
    Surface(
        modifier = modifier,
        color = palette.bg,
        shape = RoundedCornerShape(BeamRadius.xl)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(contentAlpha)
                    .then(
                        if (bodyNestedScrollConnection != null) {
                            Modifier.nestedScroll(bodyNestedScrollConnection)
                        } else {
                            Modifier
                        }
                    )
                    .verticalScroll(scrollState)
                    .padding(horizontal = OcrWellHorizontalPadding, vertical = BeamUi.space16),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
            ) {
                if (viewerText == null) {
                    // Preparation still in flight: an empty-state message here would claim the
                    // document has no text before that is known.
                } else if (viewerText.readableBlocks.isEmpty()) {
                    Text(
                        text = ocrEmptyBodyForStatus(ocrStatus),
                        style = ocrWellTextStyle(),
                        color = textColor
                    )
                } else {
                    SelectionContainer {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
                        ) {
                            viewerText.readableBlocks.forEach { block ->
                                OcrTextBlockView(
                                    block = block,
                                    entitySpans = viewerText.entitySpans,
                                    textColor = textColor,
                                    highlightStyle = highlightStyle
                                )
                            }
                        }
                    }
                }
            }
            AnimatedVisibility(
                visible = isRefreshing,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = BeamUi.space12)
            ) {
                Surface(
                    shape = RoundedCornerShape(BeamRadius.pill),
                    color = palette.surface.copy(alpha = 0.94f),
                    contentColor = palette.secondary,
                    border = BorderStroke(BeamUi.borderHairline, palette.borderSoft)
                ) {
                    Row(
                        modifier = Modifier.padding(
                            horizontal = BeamUi.space12,
                            vertical = BeamUi.space8
                        ),
                        horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(BeamUi.iconSm))
                        Text(
                            text = stringResource(R.string.ocr_status_processing),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ocrEmptyBodyForStatus(ocrStatus: OcrStatus?): String =
    when (ocrStatus) {
        OcrStatus.NONE -> stringResource(R.string.ocr_status_none_body)
        OcrStatus.PENDING -> stringResource(R.string.ocr_status_pending_body)
        OcrStatus.PROCESSING -> stringResource(R.string.ocr_status_processing_body)
        OcrStatus.NO_TEXT -> stringResource(R.string.ocr_status_no_text_body)
        OcrStatus.FAILED -> stringResource(R.string.ocr_status_failed_body)
        OcrStatus.DONE,
        null -> stringResource(R.string.ocr_text_empty_body)
    }

@Composable
private fun OcrTextBlockView(
    block: OcrTextBlock,
    entitySpans: List<OcrTextEntitySpan>,
    textColor: Color,
    highlightStyle: SpanStyle
) {
    Text(
        text = remember(block, entitySpans, highlightStyle) {
            buildHighlightedBlockText(
                block = block,
                entitySpans = entitySpans,
                highlightStyle = highlightStyle
            )
        },
        modifier = Modifier.fillMaxWidth(),
        style = ocrWellTextStyle(),
        color = textColor
    )
}

/** The well's text: the body size at the board's 1.6 line height. */
@Composable
private fun ocrWellTextStyle(): TextStyle = MaterialTheme.typography.bodyMedium.let { body ->
    body.copy(lineHeight = body.fontSize * OcrWellLineHeightFactor, fontFamily = FontFamily.Default)
}

private const val OcrWellLineHeightFactor = 1.6f

/** The board's 18 dp inset beside the text. */
private val OcrWellHorizontalPadding = BeamUi.space10 + BeamUi.space8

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
