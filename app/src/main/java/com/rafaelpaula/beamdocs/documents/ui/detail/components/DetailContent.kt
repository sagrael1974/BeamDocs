package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.TextSnippet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material3.Button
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.needsRecovery
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanPalette
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanPalette
import com.rafaelpaula.beamdocs.documents.ui.smart.categoryFolderName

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
    val palette = postScanPalette()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
    ) {
        BeamAdaptiveContent { metrics ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = metrics.screenPaddingHorizontal)
                    .padding(top = BeamUi.space4, bottom = BeamUi.space20),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                DetailPreviewSection(
                    document = document,
                    palette = palette,
                    onOpenPdf = onOpenPdf,
                    onSign = onSign
                )

                DetailActionStrip(
                    onShare = onShare,
                    onRename = onRename,
                    onMove = onMove,
                    onCopy = {
                        document.extractedText
                            ?.takeIf { it.isNotBlank() }
                            ?.let { clipboardManager.setText(AnnotatedString(it)) }
                    }
                )

                DetailTextCard(
                    document = document,
                    palette = palette,
                    expanded = showOcrText,
                    onToggleExpanded = { showOcrText = !showOcrText },
                    onCopyText = { text -> clipboardManager.setText(AnnotatedString(text)) },
                    onRetryOcr = onRetryOcr
                )

                if (isPro && !document.suggestedName.isNullOrBlank() && document.suggestedName != document.displayName) {
                    DetailInlineSmartSuggestion(
                        document = document,
                        proposedFolderName = proposedFolderName,
                        palette = palette,
                        onApply = {
                            val name = document.suggestedName ?: return@DetailInlineSmartSuggestion
                            onApplySmartSuggestion(name, document.category, proposedFolderName)
                        },
                        onEdit = { showSmartEditDialog = true }
                    )
                } else if (!isPro && document.categoryLabel != null && document.ocrStatus == OcrStatus.DONE) {
                    DetailFreeSmartHint(
                        categoryLabel = stringResource(document.categoryLabel),
                        palette = palette
                    )
                }

                Spacer(Modifier.weight(1f, fill = false))

                DetailDeleteButton(
                    palette = palette,
                    onDelete = onDelete
                )
            }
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

@Composable
private fun DetailPreviewSection(
    document: DocumentDetailUiModel,
    palette: PostScanPalette,
    onOpenPdf: () -> Unit,
    onSign: () -> Unit
) {
    val shouldSign = document.requiresSignature && !document.isSignedCopy
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
    ) {
        Text(
            text = document.displayName,
            style = MaterialTheme.typography.headlineSmall,
            color = palette.text,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${document.formattedDate} · ${pluralStringResource(R.plurals.page_count, document.pageCount, document.pageCount)}",
            style = MaterialTheme.typography.labelMedium,
            color = palette.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        DetailPreviewHero(
            document = document,
            palette = palette,
            primaryLabel = stringResource(if (shouldSign) R.string.sign_document_action else R.string.open_pdf),
            primaryIcon = if (shouldSign) Icons.Default.Draw else Icons.AutoMirrored.Filled.OpenInNew,
            onPrimary = if (shouldSign) onSign else onOpenPdf,
            onOpenPdf = onOpenPdf
        )
        DetailMetaChips(document = document, palette = palette)
    }
}

@Composable
private fun DetailPreviewHero(
    document: DocumentDetailUiModel,
    palette: PostScanPalette,
    primaryLabel: String,
    primaryIcon: ImageVector,
    onPrimary: () -> Unit,
    onOpenPdf: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(236.dp)
            .clip(RoundedCornerShape(BeamRadius.lg))
            .background(palette.surfaceVar)
            .clickable(onClick = onOpenPdf),
        contentAlignment = Alignment.Center
    ) {
        if (document.thumbnailUri != null) {
            AsyncImage(
                model = document.thumbnailUri,
                contentDescription = stringResource(R.string.cd_document_thumbnail),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp)
            )
        } else {
            Icon(
                imageVector = Icons.Default.Description,
                contentDescription = null,
                tint = palette.textTertiary,
                modifier = Modifier.size(BeamUi.thumbnailDetail)
            )
        }

        Surface(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(BeamUi.space8)
                .size(BeamUi.minTouchTarget),
            shape = RoundedCornerShape(BeamRadius.pill),
            color = Color(0xFF0F1A23).copy(alpha = 0.65f)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.OpenInFull,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(BeamUi.iconSm)
                )
            }
        }

        Button(
            onClick = onPrimary,
            shape = RoundedCornerShape(BeamRadius.pill),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = BeamUi.space12)
                .height(BeamUi.space40)
        ) {
            Icon(
                imageVector = primaryIcon,
                contentDescription = null,
                modifier = Modifier.size(BeamUi.iconSm)
            )
            Spacer(Modifier.width(BeamUi.space8))
            Text(
                text = primaryLabel,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DetailActionStrip(
    onShare: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onCopy: () -> Unit
) {
    val palette = postScanPalette()
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space4)
    ) {
        DetailActionItem(
            label = stringResource(R.string.share),
            icon = Icons.Default.Share,
            palette = palette,
            onClick = onShare,
            modifier = Modifier.weight(1f)
        )
        DetailActionItem(
            label = stringResource(R.string.detail_action_rename_short),
            icon = Icons.Default.Edit,
            palette = palette,
            onClick = onRename,
            modifier = Modifier.weight(1f)
        )
        DetailActionItem(
            label = stringResource(R.string.detail_action_move_short),
            icon = Icons.AutoMirrored.Filled.DriveFileMove,
            palette = palette,
            onClick = onMove,
            modifier = Modifier.weight(1f)
        )
        DetailActionItem(
            label = stringResource(R.string.detail_action_copy_short),
            icon = Icons.Default.ContentCopy,
            palette = palette,
            onClick = onCopy,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun DetailActionItem(
    label: String,
    icon: ImageVector,
    palette: PostScanPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = BeamUi.actionTileMinHeight),
        color = palette.surfaceVar,
        shape = RoundedCornerShape(BeamRadius.md)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = BeamUi.space8, vertical = BeamUi.space12),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.primary,
                modifier = Modifier.size(BeamUi.iconLg)
            )
            Text(
                text = label,
                style = BeamType.actionLabel,
                color = palette.textSub,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailMetaChips(
    document: DocumentDetailUiModel,
    palette: PostScanPalette
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        DetailMetaChip(
            label = stringResource(R.string.smart_category),
            value = document.categoryLabel?.let { stringResource(it) } ?: stringResource(R.string.category_other),
            icon = Icons.AutoMirrored.Filled.Label,
            palette = palette
        )
        DetailMetaChip(
            label = stringResource(R.string.smart_folder),
            value = document.folderName ?: stringResource(R.string.no_folder),
            icon = Icons.Default.Folder,
            palette = palette,
            mutedValue = document.folderName == null
        )
        if (document.requiresSignature && !document.isSignedCopy) {
            DetailMetaChip(
                label = stringResource(R.string.smart_recognized),
                value = stringResource(R.string.pending_signature_status),
                icon = Icons.Default.Draw,
                palette = palette
            )
        } else if (document.isSignedCopy) {
            DetailMetaChip(
                label = stringResource(R.string.smart_recognized),
                value = stringResource(R.string.signed_status),
                icon = Icons.Default.Verified,
                palette = palette
            )
        }
    }
}

@Composable
private fun DetailMetaChip(
    label: String,
    value: String,
    icon: ImageVector,
    palette: PostScanPalette,
    mutedValue: Boolean = false
) {
    Surface(
        color = palette.surface,
        shape = RoundedCornerShape(BeamRadius.sm),
        border = BorderStroke(1.dp, palette.borderSoft)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.textMuted,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall,
                color = if (mutedValue) palette.textMuted else palette.text,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DetailTextCard(
    document: DocumentDetailUiModel,
    palette: PostScanPalette,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onCopyText: (String) -> Unit,
    onRetryOcr: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space8)) {
        Text(
            text = stringResource(R.string.detail_section_text),
            style = MaterialTheme.typography.labelMedium,
            color = palette.textMuted,
            fontWeight = FontWeight.SemiBold
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = palette.surface,
            shape = RoundedCornerShape(BeamRadius.lg),
            border = BorderStroke(1.dp, palette.borderSoft)
        ) {
            Column {
                Row(
                    modifier = Modifier.padding(BeamUi.space12),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        color = ocrStatusContainer(document.ocrStatus, palette),
                        shape = RoundedCornerShape(BeamRadius.sm),
                        modifier = Modifier.size(BeamUi.space32)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = ocrStatusIcon(document.ocrStatus),
                                contentDescription = null,
                                tint = ocrStatusColor(document.ocrStatus, palette),
                                modifier = Modifier.size(BeamUi.iconMd)
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(ocrStatusLabel(document.ocrStatus)),
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.text,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = ocrMetaText(document),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (document.ocrStatus.needsRecovery) {
                        TextButton(onClick = onRetryOcr) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(BeamUi.iconSm)
                            )
                            Spacer(Modifier.width(BeamUi.space4))
                            Text(stringResource(R.string.ocr_retry), maxLines = 1)
                        }
                    } else if (!document.extractedText.isNullOrBlank()) {
                        Surface(
                            onClick = { onCopyText(document.extractedText) },
                            shape = RoundedCornerShape(BeamRadius.pill),
                            color = Color.Transparent,
                            border = BorderStroke(1.dp, palette.primary),
                            modifier = Modifier.heightIn(min = BeamUi.space32)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(BeamUi.space4)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = null,
                                    tint = palette.primary,
                                modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = stringResource(R.string.ocr_text_copy),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.primary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Surface(
                    onClick = onToggleExpanded,
                    color = palette.surfaceVar,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(if (expanded) R.string.ocr_text_hide else R.string.ocr_text_show),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSub,
                            fontWeight = FontWeight.Medium
                        )
                        Icon(
                            imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = palette.textMuted,
                            modifier = Modifier.size(BeamUi.iconSm)
                        )
                    }
                }

                if (expanded) {
                    Text(
                        text = document.extractedText?.takeIf { it.isNotBlank() }
                            ?: stringResource(R.string.ocr_text_empty_body),
                        modifier = Modifier.padding(14.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSub
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailInlineSmartSuggestion(
    document: DocumentDetailUiModel,
    proposedFolderName: String?,
    palette: PostScanPalette,
    onApply: () -> Unit,
    onEdit: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = palette.primaryCont,
        shape = RoundedCornerShape(BeamRadius.lg),
        border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.2f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = BeamUi.space12, vertical = BeamUi.space12),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = palette.primary,
                shape = RoundedCornerShape(BeamRadius.sm),
                modifier = Modifier.size(BeamUi.space32)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = palette.onPrimary,
                        modifier = Modifier.size(BeamUi.iconSm)
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onEdit),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = stringResource(R.string.smart_suggestion_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.primary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listOfNotNull(document.suggestedName, proposedFolderName).joinToString(" -> "),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                onClick = onApply,
                color = palette.primary,
                shape = RoundedCornerShape(BeamRadius.pill),
                modifier = Modifier.heightIn(min = BeamUi.space32)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = BeamUi.space12, vertical = BeamUi.space8),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(BeamUi.space4)
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = palette.onPrimary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = stringResource(R.string.smart_apply),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.onPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailFreeSmartHint(
    categoryLabel: String,
    palette: PostScanPalette
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = palette.primaryCont,
        shape = RoundedCornerShape(BeamRadius.lg),
        border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.2f))
    ) {
        Row(
            modifier = Modifier.padding(BeamUi.space12),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = palette.primary,
                modifier = Modifier.size(BeamUi.iconMd)
            )
            Text(
                text = stringResource(R.string.smart_free_hint, categoryLabel),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSub
            )
        }
    }
}

@Composable
private fun DetailDeleteButton(
    palette: PostScanPalette,
    onDelete: () -> Unit
) {
    Surface(
        onClick = onDelete,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = BeamUi.minTouchTarget),
        color = palette.surface,
        shape = RoundedCornerShape(BeamRadius.md),
        border = BorderStroke(1.dp, palette.borderSoft)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = BeamUi.space16, vertical = BeamUi.space12),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.DeleteOutline,
                contentDescription = null,
                tint = palette.danger,
                modifier = Modifier.size(BeamUi.iconSm)
            )
            Spacer(Modifier.width(BeamUi.space8))
            Text(
                text = stringResource(R.string.cd_delete_document),
                style = MaterialTheme.typography.labelLarge,
                color = palette.danger,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private fun ocrStatusIcon(status: OcrStatus): ImageVector = when (status) {
    OcrStatus.NONE -> Icons.AutoMirrored.Filled.HelpOutline
    OcrStatus.PENDING -> Icons.Default.HourglassEmpty
    OcrStatus.PROCESSING -> Icons.Default.Sync
    OcrStatus.DONE -> Icons.Default.CheckCircle
    OcrStatus.NO_TEXT -> Icons.Default.ErrorOutline
    OcrStatus.FAILED -> Icons.Default.Error
}

private fun ocrStatusLabel(status: OcrStatus): Int = when (status) {
    OcrStatus.NONE -> R.string.ocr_status_none
    OcrStatus.PENDING -> R.string.ocr_status_pending
    OcrStatus.PROCESSING -> R.string.ocr_status_processing
    OcrStatus.DONE -> R.string.ocr_status_done
    OcrStatus.NO_TEXT -> R.string.ocr_status_no_text
    OcrStatus.FAILED -> R.string.ocr_status_failed
}

private fun ocrStatusColor(status: OcrStatus, palette: PostScanPalette): Color = when (status) {
    OcrStatus.DONE -> palette.success
    OcrStatus.FAILED -> palette.danger
    OcrStatus.NO_TEXT -> palette.textMuted
    else -> palette.primary
}

private fun ocrStatusContainer(status: OcrStatus, palette: PostScanPalette): Color = when (status) {
    OcrStatus.DONE -> palette.successCont
    OcrStatus.FAILED -> palette.dangerCont
    else -> palette.surfaceVar
}

@Composable
private fun ocrMetaText(document: DocumentDetailUiModel): String {
    val wordCount = document.extractedText
        ?.trim()
        ?.takeIf { it.isNotBlank() }
        ?.split(Regex("\\s+"))
        ?.size
    return if (wordCount != null) {
        pluralStringResource(R.plurals.ocr_word_count, wordCount, wordCount)
    } else {
        stringResource(R.string.ocr_text_empty_body)
    }
}
