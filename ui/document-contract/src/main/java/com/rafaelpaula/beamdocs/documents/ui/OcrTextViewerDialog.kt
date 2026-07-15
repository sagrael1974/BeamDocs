package com.rafaelpaula.beamdocs.documents.ui.detail.components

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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayoutCodec
import com.rafaelpaula.beamdocs.core.ui.components.BeamDropdownMenu
import com.rafaelpaula.beamdocs.core.ui.components.BeamMenuDivider
import com.rafaelpaula.beamdocs.core.ui.components.BeamMenuRow
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanPalette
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
                            Text(
                                text = title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleMedium
                            )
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
                DocumentTextPanel(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(horizontal = BeamUi.space16, vertical = BeamUi.space12),
                    title = title,
                    text = text,
                    ocrStatus = ocrStatus,
                    layoutJson = layoutJson,
                    canRetryOcr = canRetryOcr && onRetryOcr != null,
                    canShareText = onShareText != null,
                    onCopyAll = onCopyAll,
                    onShareText = { value -> onShareText?.invoke(value) },
                    onRetryOcr = { onRetryOcr?.invoke() }
                )
            }
        }
    }
}

@Composable
fun DocumentTextPanel(
    modifier: Modifier = Modifier,
    title: String,
    text: String?,
    ocrStatus: OcrStatus?,
    layoutJson: String? = null,
    canRetryOcr: Boolean,
    canShareText: Boolean,
    onCopyAll: (String) -> Unit,
    onShareText: (String) -> Unit,
    copyLabel: String = stringResource(R.string.document_text_panel_copy),
    shareLabel: String = stringResource(R.string.share),
    moreLabel: String = stringResource(R.string.post_scan_action_more),
    useMoreMenu: Boolean = false,
    includeNavigationBarPadding: Boolean = false,
    onBodyDragDown: ((Float) -> Float)? = null,
    onBodyFlingDown: (suspend (Float) -> Float)? = null,
    onRetryOcr: () -> Unit
) {
    val palette = postScanPalette()
    val safeText = text.orEmpty()
    val layoutData = rememberOcrLayoutData(safeText, layoutJson)
    val substatus = ocrViewerSubstatus(ocrStatus, layoutData.wordCountText)
    val isRefreshing = ocrStatus == OcrStatus.PENDING || ocrStatus == OcrStatus.PROCESSING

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
                title = title,
                substatus = substatus,
                ocrStatus = ocrStatus,
                palette = palette
            )

            OcrRecognizedTextSurface(
                layoutData = layoutData,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = BeamUi.space20)
                    .weight(1f, fill = true),
                textColor = palette.textSub,
                highlightColor = palette.primary.copy(alpha = 0.18f),
                palette = palette,
                isRefreshing = isRefreshing,
                ocrStatus = ocrStatus,
                onBodyDragDown = onBodyDragDown,
                onBodyFlingDown = onBodyFlingDown
            )
        }

        Spacer(modifier = Modifier.height(BeamUi.space20))

        DocumentTextActionToolbar(
            modifier = if (includeNavigationBarPadding) {
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            } else {
                Modifier.fillMaxWidth()
            },
            plainText = layoutData.plainText,
            canShare = canShareText,
            canRetryOcr = canRetryOcr,
            isRetrying = isRefreshing,
            palette = palette,
            copyLabel = copyLabel,
            shareLabel = shareLabel,
            moreLabel = moreLabel,
            useMoreMenu = useMoreMenu,
            onCopyAll = onCopyAll,
            onShareText = onShareText,
            onRetryOcr = onRetryOcr
        )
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
    copyLabel: String = stringResource(R.string.document_text_panel_copy),
    shareLabel: String = stringResource(R.string.share),
    moreLabel: String = stringResource(R.string.post_scan_action_more),
    useMoreMenu: Boolean = false,
    includeNavigationBarPadding: Boolean = false,
    onBodyDragDown: ((Float) -> Float)? = null,
    onBodyFlingDown: (suspend (Float) -> Float)? = null,
    onCopyAll: (String) -> Unit,
    onShareText: (String) -> Unit,
    onRetryOcr: () -> Unit
) {
    DocumentTextPanel(
        modifier = modifier,
        title = title,
        text = text,
        ocrStatus = ocrStatus,
        layoutJson = layoutJson,
        canRetryOcr = canRetryOcr,
        canShareText = true,
        copyLabel = copyLabel,
        shareLabel = shareLabel,
        moreLabel = moreLabel,
        useMoreMenu = useMoreMenu,
        includeNavigationBarPadding = includeNavigationBarPadding,
        onBodyDragDown = onBodyDragDown,
        onBodyFlingDown = onBodyFlingDown,
        onCopyAll = onCopyAll,
        onShareText = onShareText,
        onRetryOcr = onRetryOcr
    )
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
    modifier: Modifier = Modifier,
    plainText: String,
    canShare: Boolean,
    canRetryOcr: Boolean,
    isRetrying: Boolean,
    palette: PostScanPalette,
    copyLabel: String,
    shareLabel: String,
    moreLabel: String,
    useMoreMenu: Boolean,
    onCopyAll: (String) -> Unit,
    onShareText: (String) -> Unit,
    onRetryOcr: () -> Unit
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
                    label = copyLabel,
                    onClick = { onCopyAll(plainText) },
                    enabled = hasText
                )
                if (canShare) {
                    DocumentTextActionButton(
                        modifier = Modifier.weight(1f),
                        icon = BeamIcons.Share,
                        label = shareLabel,
                        onClick = { onShareText(plainText) },
                        enabled = hasText
                    )
                }
                if (useMoreMenu) {
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        DocumentTextActionButton(
                            modifier = Modifier.fillMaxWidth(),
                            icon = BeamIcons.MoreHorizontal,
                            label = moreLabel,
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
                                    onRetryOcr()
                                },
                                enabled = canRetryOcr && !isRetrying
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
                } else if (canRetryOcr || isRetrying) {
                    DocumentTextActionButton(
                        modifier = Modifier.weight(1f),
                        icon = BeamIcons.Restore,
                        label = stringResource(R.string.ocr_retry),
                        onClick = onRetryOcr,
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
    onBodyDragDown: ((Float) -> Float)? = null,
    onBodyFlingDown: (suspend (Float) -> Float)? = null
) {
    val contentAlpha by animateFloatAsState(
        targetValue = if (isRefreshing && layoutData.readableBlocks.isNotEmpty()) 0.58f else 1f,
        label = "ocrTextRefreshAlpha"
    )
    val scrollState = rememberScrollState()
    val bodyDragConnection = remember(scrollState, onBodyDragDown, onBodyFlingDown) {
        if (onBodyDragDown == null && onBodyFlingDown == null) {
            null
        } else {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    if (available.y <= 0f || scrollState.value > 0) return Offset.Zero
                    val consumedY = onBodyDragDown?.invoke(available.y).orZero()
                    return Offset(x = 0f, y = consumedY)
                }

                override suspend fun onPreFling(available: Velocity): Velocity {
                    if (available.y <= 0f || scrollState.value > 0) return Velocity.Zero
                    val consumedY = onBodyFlingDown?.invoke(available.y).orZero()
                    return Velocity(x = 0f, y = consumedY)
                }
            }
        }
    }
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
                        if (bodyDragConnection != null) {
                            Modifier.nestedScroll(bodyDragConnection)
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
                    contentColor = palette.primary,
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
                            color = palette.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

private fun Float?.orZero(): Float = this ?: 0f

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
