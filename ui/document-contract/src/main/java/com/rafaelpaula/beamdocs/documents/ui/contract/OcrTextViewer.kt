package com.rafaelpaula.beamdocs.documents.ui.contract

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayoutCodec
import com.rafaelpaula.beamdocs.core.ui.components.BeamDropdownMenu
import com.rafaelpaula.beamdocs.core.ui.components.BeamMenuDivider
import com.rafaelpaula.beamdocs.core.ui.components.BeamMenuRow
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextBlock
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextEntitySpan
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.OcrTextEntityReader
import com.rafaelpaula.beamdocs.documents.domain.ocr.formatting.CanonicalOcrTextLayoutMapper

/**
 * What the recognized-text viewer shows. Plain data: the caller resolves the
 * document once and the viewer never reaches back for it.
 */
data class OcrTextViewerContent(
    val title: String,
    val text: String?,
    val ocrStatus: OcrStatus?,
    val layoutJson: String? = null
)

/**
 * What the viewer can do with that text. [canShare] and [canRetryOcr] describe
 * which of the callbacks the host is willing to serve, so the toolbar decides
 * what to render from one object instead of from parallel flags.
 */
data class OcrTextViewerActions(
    val canShare: Boolean,
    val canRetryOcr: Boolean,
    val onCopyAll: (String) -> Unit,
    val onShareText: (String) -> Unit,
    val onRetryOcr: () -> Unit
)

/**
 * How the host wants the viewer to sit inside it: the action labels it prefers,
 * whether the secondary actions collapse into a "more" menu, and the scroll and
 * inset handling the surrounding sheet needs. Built by
 * [ocrTextViewerChrome] so the default labels stay in one place.
 */
data class OcrTextViewerChrome(
    val copyLabel: String,
    val shareLabel: String,
    val moreLabel: String,
    val useMoreMenu: Boolean = false,
    val includeNavigationBarPadding: Boolean = false,
    val bodyNestedScrollConnection: NestedScrollConnection? = null
)

@Composable
fun ocrTextViewerChrome(
    copyLabel: String = stringResource(R.string.document_text_panel_copy),
    shareLabel: String = stringResource(R.string.share),
    moreLabel: String = stringResource(R.string.post_scan_action_more),
    useMoreMenu: Boolean = false,
    includeNavigationBarPadding: Boolean = false,
    bodyNestedScrollConnection: NestedScrollConnection? = null
): OcrTextViewerChrome = OcrTextViewerChrome(
    copyLabel = copyLabel,
    shareLabel = shareLabel,
    moreLabel = moreLabel,
    useMoreMenu = useMoreMenu,
    includeNavigationBarPadding = includeNavigationBarPadding,
    bodyNestedScrollConnection = bodyNestedScrollConnection
)

/**
 * The recognized-text viewer as a sheet body. The only entry point: both the
 * Detail dock and the post-scan overlay host it inside their own sheet.
 */
@Composable
fun OcrTextViewerSheetContent(
    content: OcrTextViewerContent,
    actions: OcrTextViewerActions,
    modifier: Modifier = Modifier,
    chrome: OcrTextViewerChrome = ocrTextViewerChrome()
) {
    DocumentTextPanel(
        content = content,
        actions = actions,
        chrome = chrome,
        modifier = modifier
    )
}

@Composable
private fun DocumentTextPanel(
    content: OcrTextViewerContent,
    actions: OcrTextViewerActions,
    chrome: OcrTextViewerChrome,
    modifier: Modifier = Modifier
) {
    val palette = postScanPalette()
    val safeText = content.text.orEmpty()
    val layoutData = rememberOcrLayoutData(safeText, content.layoutJson)
    val substatus = ocrViewerSubstatus(content.ocrStatus, layoutData.wordCountText)
    val isRefreshing = content.ocrStatus == OcrStatus.PENDING ||
        content.ocrStatus == OcrStatus.PROCESSING

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = BeamUi.space16)
            .padding(bottom = BeamUi.space4)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = true),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            DocumentTextPanelHeader(
                modifier = Modifier.padding(horizontal = BeamUi.space20),
                title = content.title,
                substatus = substatus,
                ocrStatus = content.ocrStatus,
                palette = palette
            )

            OcrRecognizedTextSurface(
                layoutData = layoutData,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = BeamUi.space20)
                    .weight(1f, fill = true),
                textColor = palette.textSub,
                highlightColor = palette.secondary.copy(alpha = 0.18f),
                palette = palette,
                isRefreshing = isRefreshing,
                ocrStatus = content.ocrStatus,
                bodyNestedScrollConnection = chrome.bodyNestedScrollConnection
            )
        }

        Spacer(modifier = Modifier.height(BeamUi.space20))

        DocumentTextActionToolbar(
            plainText = layoutData.plainText,
            isRetrying = isRefreshing,
            palette = palette,
            actions = actions,
            chrome = chrome,
            modifier = if (chrome.includeNavigationBarPadding) {
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            } else {
                Modifier.fillMaxWidth()
            }
        )
    }
}

@Composable
private fun DocumentTextPanelHeader(
    modifier: Modifier = Modifier,
    title: String,
    substatus: String,
    ocrStatus: OcrStatus?,
    palette: PostScanPalette
) {
    val isRecognized = ocrStatus == OcrStatus.DONE
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space12),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            modifier = Modifier.weight(1f),
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = palette.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (isRecognized) {
            Text(
                text = substatus,
                style = MaterialTheme.typography.labelLarge,
                color = palette.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        } else if (ocrStatus != null) {
            OcrStatusPill(status = ocrStatus)
        }
    }
    if (!isRecognized) {
        Text(
            text = substatus,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DocumentTextActionToolbar(
    plainText: String,
    isRetrying: Boolean,
    palette: PostScanPalette,
    actions: OcrTextViewerActions,
    chrome: OcrTextViewerChrome,
    modifier: Modifier = Modifier
) {
    val hasText = plainText.isNotBlank()
    var moreExpanded by remember { mutableStateOf(false) }
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Color.Transparent,
        contentColor = palette.text,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(),
        ) {
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = BeamUi.space20),
                thickness = BeamUi.borderHairline,
                color = palette.borderSoft.copy(alpha = 0.7f)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(BeamUi.bottomNavShellHeight)
                    .padding(horizontal = BeamUi.space20),
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space4),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DocumentTextActionButton(
                    modifier = Modifier.weight(1f),
                    icon = BeamIcons.Copy,
                    label = chrome.copyLabel,
                    onClick = { actions.onCopyAll(plainText) },
                    enabled = hasText
                )
                if (actions.canShare) {
                    DocumentTextActionButton(
                        modifier = Modifier.weight(1f),
                        icon = BeamIcons.Share,
                        label = chrome.shareLabel,
                        onClick = { actions.onShareText(plainText) },
                        enabled = hasText
                    )
                }
                if (chrome.useMoreMenu) {
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        DocumentTextActionButton(
                            modifier = Modifier.fillMaxWidth(),
                            icon = BeamIcons.MoreHorizontal,
                            label = chrome.moreLabel,
                            onClick = { moreExpanded = true },
                            enabled = true
                        )
                        BeamDropdownMenu(
                            expanded = moreExpanded,
                            onDismissRequest = { moreExpanded = false }
                        ) {
                            BeamMenuRow(
                                icon = BeamIcons.Restore,
                                label = stringResource(R.string.ocr_retry),
                                onClick = {
                                    moreExpanded = false
                                    actions.onRetryOcr()
                                },
                                enabled = actions.canRetryOcr && !isRetrying
                            )
                            BeamMenuDivider()
                            BeamMenuRow(
                                icon = BeamIcons.Info,
                                label = stringResource(R.string.ocr_text_info),
                                onClick = { moreExpanded = false },
                                enabled = false
                            )
                        }
                    }
                } else if (actions.canRetryOcr || isRetrying) {
                    DocumentTextActionButton(
                        modifier = Modifier.weight(1f),
                        icon = BeamIcons.Restore,
                        label = stringResource(R.string.ocr_retry),
                        onClick = actions.onRetryOcr,
                        enabled = !isRetrying,
                        loading = isRetrying
                    )
                }
            }
        }
    }
}

@Composable
private fun DocumentTextActionButton(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean,
    loading: Boolean = false
) {
    TextButton(
        modifier = modifier.heightIn(min = BeamUi.bottomNavItemHeight),
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = BeamUi.space4, vertical = BeamUi.space4)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
        ) {
            if (loading) {
                CircularProgressIndicator(modifier = Modifier.size(BeamUi.iconSm))
            } else {
                Icon(
                    icon,
                    contentDescription = null,
                    modifier = Modifier.size(BeamUi.iconSm)
                )
            }
            Text(
                text = label,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

@Composable
private fun OcrRecognizedTextSurface(
    layoutData: OcrLayoutData,
    modifier: Modifier,
    textColor: Color,
    highlightColor: Color,
    palette: PostScanPalette,
    isRefreshing: Boolean,
    ocrStatus: OcrStatus?,
    bodyNestedScrollConnection: NestedScrollConnection? = null
) {
    val contentAlpha by animateFloatAsState(
        targetValue = if (isRefreshing && layoutData.readableBlocks.isNotEmpty()) 0.58f else 1f,
        label = "ocrTextRefreshAlpha"
    )
    val scrollState = rememberScrollState()
    Surface(
        modifier = modifier,
        color = palette.surface,
        shape = RoundedCornerShape(BeamRadius.sm),
        border = BorderStroke(BeamUi.borderHairline, palette.borderSoft)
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
                    .padding(horizontal = BeamUi.space16, vertical = BeamUi.space12),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
            ) {
                if (layoutData.readableBlocks.isEmpty()) {
                    Text(
                        text = ocrEmptyBodyForStatus(ocrStatus),
                        style = MaterialTheme.typography.bodyMedium,
                        color = textColor
                    )
                } else {
                    SelectionContainer {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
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
        OcrStatus.DONE -> null
        OcrStatus.PENDING,
        OcrStatus.PROCESSING -> stringResource(R.string.detail_meta_ocr_running)
        OcrStatus.FAILED -> stringResource(R.string.detail_meta_ocr_failed)
        OcrStatus.NO_TEXT,
        OcrStatus.NONE -> stringResource(R.string.detail_meta_no_text)
        null -> null
    }
    return statusText ?: wordCountText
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
