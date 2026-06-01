package com.rafaelpaula.beamdocs.documents.ui.detail.components

import android.widget.Toast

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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.automirrored.filled.HelpOutline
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import coil.compose.AsyncImage
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.components.BeamQuickAction
import com.rafaelpaula.beamdocs.core.ui.components.BeamQuickActions
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.intelligence.AnalysisSummaryUi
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
    onRename: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit,
    onRetryOcr: () -> Unit,
    onApplySmartSuggestion: (String, String?, String?) -> Unit,
    onApplySuggestedName: (String) -> Unit,
    onIgnoreSmartSuggestion: () -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val textCopiedMessage = stringResource(R.string.ocr_text_copied)
    var showSmartEditDialog by remember { mutableStateOf(false) }
    var showOcrTextViewer by remember(document.id) { mutableStateOf(false) }
    val proposedFolderName = document.preferredFolderName
        ?: document.category?.let { categoryFolderName(it) }
    val palette = postScanPalette()
    val analysisSummary = AnalysisSummaryUi.rememberSummary(document)
    val suggestionGate = AnalysisSummaryUi.buildSuggestionGate(
        ocrStatus = document.ocrStatus,
        confidence = document.analysisConfidence,
        hasAnalysisSummary = analysisSummary != null,
        suggestedName = document.suggestedName,
        currentName = document.displayName,
        hasCategoryLabel = document.categoryLabel != null
    )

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
                verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
            ) {
                DetailPreviewSection(
                    document = document,
                    palette = palette,
                    adaptivePolicy = metrics.adaptivePolicy,
                    onOpenPdf = onOpenPdf
                )

                DetailActionStrip(
                    onShare = onShare,
                    onRename = onRename,
                    onMove = onMove
                )

                DetailTextCard(
                    document = document,
                    palette = palette,
                    onOpenText = { showOcrTextViewer = true },
                    onCopyText = { text ->
                        clipboardManager.setText(AnnotatedString(text))
                        Toast.makeText(context, textCopiedMessage, Toast.LENGTH_SHORT).show()
                    },
                    onRetryOcr = onRetryOcr
                )

                if (isPro && document.learnedTitleProposal != null) {
                    DetailInlineSmartSuggestion(
                        title = stringResource(R.string.learned_title_title),
                        detailText = listOf(
                            stringResource(R.string.smart_suggested_name) + ": " + document.learnedTitleProposal,
                            stringResource(R.string.learned_title_body)
                        ).joinToString(" · "),
                        palette = palette,
                        onApply = { onApplySuggestedName(document.learnedTitleProposal) },
                        onEdit = null,
                        actionLabel = stringResource(R.string.learned_title_use_name)
                    )
                } else if (isPro &&
                    suggestionGate.showSmartSuggestion &&
                    !document.suggestedName.isNullOrBlank() &&
                    document.suggestedName != document.displayName
                ) {
                    val detailText = listOfNotNull(
                        document.suggestedName?.let { stringResource(R.string.smart_suggested_name) + ": " + it },
                        proposedFolderName?.let { stringResource(R.string.smart_proposed_folder) + ": " + it }
                    ).joinToString(" · ")
                    DetailInlineSmartSuggestion(
                        title = stringResource(R.string.smart_suggestion_title),
                        detailText = detailText,
                        palette = palette,
                        onApply = {
                            val name = document.suggestedName ?: return@DetailInlineSmartSuggestion
                            onApplySmartSuggestion(name, document.category, proposedFolderName)
                        },
                        onEdit = { showSmartEditDialog = true },
                        actionLabel = stringResource(R.string.smart_apply)
                    )
                } else if (!isPro && document.categoryLabel != null && suggestionGate.showFreeHint) {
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

    val ocrText = document.extractedText?.takeIf { it.isNotBlank() }
    if (showOcrTextViewer && ocrText != null) {
        OcrTextViewerDialog(
            title = stringResource(R.string.ocr_text_title),
            text = ocrText,
            onDismiss = { showOcrTextViewer = false },
            onCopyAll = { text ->
                clipboardManager.setText(AnnotatedString(text))
                Toast.makeText(context, textCopiedMessage, Toast.LENGTH_SHORT).show()
            }
        )
    }
}

@Composable
private fun DetailPreviewSection(
    document: DocumentDetailUiModel,
    palette: PostScanPalette,
    adaptivePolicy: BeamUi.AdaptivePolicy,
    onOpenPdf: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
    ) {
        Text(
            text = document.displayName,
            style = MaterialTheme.typography.headlineSmall,
            color = palette.text,
            fontWeight = FontWeight.Bold,
            maxLines = adaptivePolicy.titleMaxLines,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${document.formattedDate} · ${pluralStringResource(R.plurals.page_count, document.pageCount, document.pageCount)}",
            style = MaterialTheme.typography.labelMedium,
            color = palette.textMuted,
            maxLines = adaptivePolicy.supportingMaxLines,
            overflow = TextOverflow.Ellipsis
        )
        DetailPreviewHero(
            document = document,
            palette = palette,
            onOpenPdf = onOpenPdf
        )
        DetailMetaChips(document = document, palette = palette)
    }
}

@Composable
private fun DetailPreviewHero(
    document: DocumentDetailUiModel,
    palette: PostScanPalette,
    onOpenPdf: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(BeamUi.Preview.documentDetailHeight)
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
                    .padding(BeamUi.chipPaddingHorizontal)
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
            color = palette.previewOverlay
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.OpenInFull,
                    contentDescription = null,
                    tint = palette.onPreviewOverlay,
                    modifier = Modifier.size(BeamUi.iconSm)
                )
            }
        }
    }
}

@Composable
private fun DetailActionStrip(
    onShare: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit
) {
    BeamQuickActions(
        actions = listOf(
            BeamQuickAction(
                label = stringResource(R.string.share),
                icon = Icons.Default.Share,
                onClick = onShare
            ),
            BeamQuickAction(
                label = stringResource(R.string.detail_action_rename_short),
                icon = Icons.Default.Edit,
                onClick = onRename
            ),
            BeamQuickAction(
                label = stringResource(R.string.detail_action_move_short),
                icon = Icons.AutoMirrored.Filled.DriveFileMove,
                onClick = onMove
            )
        ),
        preferredColumns = 3
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailMetaChips(
    document: DocumentDetailUiModel,
    palette: PostScanPalette
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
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
        border = BorderStroke(BeamUi.borderThin, palette.borderSoft)
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = BeamUi.chipPaddingHorizontal,
                vertical = BeamUi.chipPaddingVertical
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.textMuted,
                modifier = Modifier.size(BeamUi.documentChipIcon)
            )
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall,
                color = if (mutedValue) palette.textMuted else palette.text,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DetailTextCard(
    document: DocumentDetailUiModel,
    palette: PostScanPalette,
    onOpenText: () -> Unit,
    onCopyText: (String) -> Unit,
    onRetryOcr: () -> Unit
) {
    val hasText = !document.extractedText.isNullOrBlank()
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
            border = BorderStroke(BeamUi.borderThin, palette.borderSoft)
        ) {
            Column {
                Column(
                    modifier = Modifier.padding(BeamUi.space12),
                    verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
                    ) {
                        Surface(
                            color = ocrStatusContainer(document.ocrStatus, palette),
                            shape = RoundedCornerShape(BeamRadius.sm),
                            modifier = Modifier.size(BeamUi.smartIconContainer)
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
                            verticalArrangement = Arrangement.spacedBy(BeamUi.compactPillPaddingVertical)
                        ) {
                            Text(
                                text = stringResource(ocrStatusLabel(document.ocrStatus)),
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.text,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = ocrMetaText(document),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (document.ocrStatus.needsRecovery) {
                        TextButton(onClick = onRetryOcr, modifier = Modifier.fillMaxWidth()) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(BeamUi.iconSm)
                            )
                            Spacer(Modifier.width(BeamUi.space4))
                            Text(
                                text = stringResource(R.string.ocr_retry),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else if (!document.extractedText.isNullOrBlank()) {
                        DetailPillAction(
                            label = stringResource(R.string.ocr_text_copy),
                            icon = Icons.Default.ContentCopy,
                            palette = palette,
                            onClick = { onCopyText(document.extractedText) }
                        )
                    }
                }

                if (hasText) {
                    Surface(
                        onClick = onOpenText,
                        color = palette.surfaceVar,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OcrTextCardFooter(
                            text = stringResource(R.string.ocr_text_show),
                            textColor = palette.textSub,
                            iconTint = palette.textMuted,
                            showOpenIcon = true
                        )
                    }
                } else {
                    Surface(
                        color = palette.surfaceVar,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OcrTextCardFooter(
                            text = stringResource(R.string.ocr_text_empty_body),
                            textColor = palette.textMuted,
                            iconTint = palette.textMuted,
                            showOpenIcon = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OcrTextCardFooter(
    text: String,
    textColor: Color,
    iconTint: Color,
    showOpenIcon: Boolean
) {
    Row(
        modifier = Modifier.padding(
            horizontal = BeamUi.space16,
            vertical = BeamUi.chipPaddingHorizontal
        ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelMedium,
            color = textColor,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (showOpenIcon) {
            Icon(
                imageVector = Icons.Default.OpenInFull,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(BeamUi.iconSm)
            )
        }
    }
}

@Composable
private fun DetailPillAction(
    label: String,
    icon: ImageVector,
    palette: PostScanPalette,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(BeamRadius.pill),
        color = palette.surface,
        border = BorderStroke(BeamUi.borderThin, palette.primary),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = BeamUi.minTouchTarget)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BeamUi.space12, vertical = BeamUi.space8),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.primary,
                modifier = Modifier.size(BeamUi.iconSm)
            )
            Spacer(Modifier.width(BeamUi.space4))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.primary,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DetailPrimaryPillAction(
    label: String,
    icon: ImageVector,
    palette: PostScanPalette,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = palette.primary,
        shape = RoundedCornerShape(BeamRadius.pill),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = BeamUi.minTouchTarget)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BeamUi.space12, vertical = BeamUi.space8),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.onPrimary,
                modifier = Modifier.size(BeamUi.iconSm)
            )
            Spacer(Modifier.width(BeamUi.space4))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.onPrimary,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DetailInlineSmartSuggestion(
    title: String,
    detailText: String,
    palette: PostScanPalette,
    onApply: () -> Unit,
    onEdit: (() -> Unit)?,
    actionLabel: String
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = palette.primaryCont,
        shape = RoundedCornerShape(BeamRadius.lg),
        border = BorderStroke(BeamUi.borderThin, palette.smartSuggestionBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = BeamUi.space12, vertical = BeamUi.space12),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
            ) {
                Surface(
                    color = palette.primary,
                    shape = RoundedCornerShape(BeamRadius.sm),
                    modifier = Modifier.size(BeamUi.smartIconContainer)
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
                        .then(if (onEdit != null) Modifier.clickable(onClick = onEdit) else Modifier),
                    verticalArrangement = Arrangement.spacedBy(BeamUi.compactPillPaddingVertical)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.primary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = detailText,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            DetailPrimaryPillAction(
                label = actionLabel,
                icon = Icons.Default.Check,
                palette = palette,
                onClick = onApply
            )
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
        border = BorderStroke(BeamUi.borderThin, palette.smartSuggestionBorder)
    ) {
        Row(
            modifier = Modifier.padding(BeamUi.space12),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = palette.primary,
                modifier = Modifier.size(BeamUi.iconMd)
            )
            Text(
                text = stringResource(R.string.smart_free_hint, categoryLabel),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSub,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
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
        border = BorderStroke(BeamUi.borderThin, palette.borderSoft)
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
                modifier = Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.labelLarge,
                color = palette.danger,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun ocrStatusIcon(status: OcrStatus): ImageVector = when (status) {
    OcrStatus.NONE -> Icons.AutoMirrored.Filled.HelpOutline
    OcrStatus.PENDING -> Icons.Default.HourglassEmpty
    OcrStatus.PROCESSING -> Icons.Default.Sync
    OcrStatus.DONE -> Icons.Default.Description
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
    OcrStatus.DONE -> palette.primary
    OcrStatus.FAILED -> palette.danger
    OcrStatus.NO_TEXT -> palette.textMuted
    else -> palette.primary
}

private fun ocrStatusContainer(status: OcrStatus, palette: PostScanPalette): Color = when (status) {
    OcrStatus.DONE -> palette.primaryCont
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
