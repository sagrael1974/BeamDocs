package com.rafaelpaula.beamdocs.documents.ui.detail

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.file.ShareManager
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import kotlinx.coroutines.delay
import java.util.Locale

// ─────────────────────────────────────────────
// Route – owns ViewModel, handles side effects
// ─────────────────────────────────────────────
@Composable
fun DocumentDetailRoute(
    documentId: Long,
    isReviewMode: Boolean,
    onNavigateBack: () -> Unit,
    onNavigateToPaywall: (String) -> Unit,
    onNavigateToSignDocument: (Long) -> Unit,
    onNavigateToDocuments: () -> Unit,
    viewModel: DocumentDetailViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isPro by viewModel.isPro.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(documentId) {
        viewModel.loadDocument(documentId)
    }

    LaunchedEffect(isReviewMode, uiState) {
        val doc = (uiState as? DocumentDetailUiState.Success)?.document ?: return@LaunchedEffect
        if (isReviewMode && !doc.ocrStatus.isFinished()) {
            delay(1500)
            viewModel.loadDocument(documentId)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is DocumentDetailEvent.NavigateBack ->
                    onNavigateBack()

                is DocumentDetailEvent.ShareDocument ->
                    handleShare(context, event.uiModel, viewModel)

                is DocumentDetailEvent.OpenDocument ->
                    handleOpen(context, event.uiModel)

                is DocumentDetailEvent.NavigateToSignDocument ->
                    onNavigateToSignDocument(event.documentId)

                is DocumentDetailEvent.NavigateToPaywall ->
                    onNavigateToPaywall(event.source)

                is DocumentDetailEvent.ShowError ->
                    snackbarHostState.showSnackbar(context.getString(event.messageRes))

                is DocumentDetailEvent.SmartSuggestionApplied ->
                    if (isReviewMode) onNavigateToDocuments()

                is DocumentDetailEvent.PostScanReviewSaved ->
                    onNavigateToDocuments()

                is DocumentDetailEvent.FolderCreated -> Unit
            }
        }
    }

    DocumentDetailScreen(
        uiState = uiState,
        isPro = isPro,
        isReviewMode = isReviewMode,
        folders = folders,
        snackbarHostState = snackbarHostState,
        onAction = viewModel::onAction
    )
}

private fun handleShare(
    context: Context,
    doc: DocumentDetailUiModel,
    viewModel: DocumentDetailViewModel
) {
    val domainDoc = doc.toDomainForShare()
    val intent = ShareManager(context).buildShareIntent(domainDoc)
    if (intent != null) {
        context.startActivity(Intent.createChooser(intent, null))
        viewModel.onShareCompleted()
    } else {
        viewModel.onShareFailed("no_app_or_file_missing")
    }
}

private fun handleOpen(context: Context, doc: DocumentDetailUiModel) {
    val domainDoc = doc.toDomainForShare()
    ShareManager(context).buildViewIntent(domainDoc)?.let { context.startActivity(it) }
}

/** Minimal domain stub for ShareManager – only fileUri and fileName needed. */
private fun DocumentDetailUiModel.toDomainForShare() = DocumentItem(
    id = id,
    fileName = fileName,
    fileUri = fileUri,
    thumbnailUri = thumbnailUri,
    createdAt = 0L,
    pageCount = pageCount
)

// ─────────────────────────────────────────────
// Screen – pure stateless Composable
// ─────────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentDetailScreen(
    uiState: DocumentDetailUiState,
    isPro: Boolean,
    isReviewMode: Boolean,
    folders: List<FolderItem>,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onAction: (DocumentDetailAction) -> Unit
) {
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showMoveDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { onAction(DocumentDetailAction.BackClick) }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back_button)
                        )
                    }
                },
                actions = {
                    val doc = (uiState as? DocumentDetailUiState.Success)?.document
                    if (doc != null && !doc.isSignedCopy) {
                        var showMenu by remember { mutableStateOf(false) }
                        Box {
                            IconButton(onClick = { showMenu = true }) {
                                Icon(Icons.Default.MoreVert, contentDescription = null)
                            }
                            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                                if (doc.requiresSignature) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.action_sign_now)) },
                                        onClick = { showMenu = false; onAction(DocumentDetailAction.SignClick) },
                                        leadingIcon = { Icon(Icons.Default.Draw, contentDescription = null) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.action_remove_to_sign)) },
                                        onClick = { showMenu = false; onAction(DocumentDetailAction.RemoveRequiresSignature) },
                                        leadingIcon = { Icon(Icons.Default.EditOff, contentDescription = null) }
                                    )
                                } else {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.sign_document_action)) },
                                        onClick = { showMenu = false; onAction(DocumentDetailAction.SignClick) },
                                        leadingIcon = { Icon(Icons.Default.Draw, contentDescription = null) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.action_mark_to_sign)) },
                                        onClick = { showMenu = false; onAction(DocumentDetailAction.MarkRequiresSignature) },
                                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) }
                                    )
                                }
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (val state = uiState) {
                is DocumentDetailUiState.Loading -> LoadingContent()
                is DocumentDetailUiState.FileNotFound -> FileNotFoundContent(
                    onDeleteOrphan = { onAction(DocumentDetailAction.DeleteOrphanClick) },
                    onBack = { onAction(DocumentDetailAction.BackClick) }
                )
                is DocumentDetailUiState.Error -> ErrorContent(message = state.message)
                is DocumentDetailUiState.Success -> DetailContent(
                    document = state.document,
                    isPro = isPro,
                    isReviewMode = isReviewMode,
                    folders = folders,
                    onOpenPdf = { onAction(DocumentDetailAction.OpenPdfClick) },
                    onShare = { onAction(DocumentDetailAction.ShareClick) },
                    onSign = { onAction(DocumentDetailAction.SignClick) },
                    onRename = { showRenameDialog = true },
                    onMove = { showMoveDialog = true },
                    onDelete = { showDeleteDialog = true },
                    onRetryOcr = { onAction(DocumentDetailAction.RetryOcr) },
                    onApplySmartSuggestion = { name, category, folderName ->
                        onAction(DocumentDetailAction.ApplySmartSuggestion(name, category, folderName))
                    },
                    onIgnoreSmartSuggestion = { onAction(DocumentDetailAction.IgnoreSmartSuggestion) }
                )
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.delete_confirm_title)) },
            text = { Text(stringResource(R.string.delete_confirm_message)) },
            confirmButton = {
                TextButton(onClick = {
                    onAction(DocumentDetailAction.DeleteClick)
                    showDeleteDialog = false
                }) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showRenameDialog) {
        val currentName = (uiState as? DocumentDetailUiState.Success)
            ?.document?.fileName?.removeSuffix(".pdf") ?: ""
        RenameDialog(
            currentName = currentName,
            onConfirm = { newName ->
                onAction(DocumentDetailAction.RenameConfirm(newName))
                showRenameDialog = false
            },
            onDismiss = { showRenameDialog = false }
        )
    }

    if (showMoveDialog) {
        val doc = (uiState as? DocumentDetailUiState.Success)?.document
        MoveToFolderDialog(
            folders = folders,
            selectedFolderId = doc?.folderId,
            onMove = { folderId ->
                onAction(DocumentDetailAction.MoveToFolder(folderId))
                showMoveDialog = false
            },
            onDismiss = { showMoveDialog = false }
        )
    }
}

// ─────────────────────────────────────────────
// Private sub-composables
// ─────────────────────────────────────────────

@Composable
private fun DetailContent(
    document: DocumentDetailUiModel,
    isPro: Boolean,
    isReviewMode: Boolean,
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Metadata – all pre-formatted, no logic here
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = document.displayName,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${document.formattedDate} · ${pluralStringResource(R.plurals.page_count, document.pageCount, document.pageCount)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (document.isSignedCopy || document.requiresSignature) {
            val statusColor = if (document.isSignedCopy) {
                MaterialTheme.colorScheme.secondary
            } else {
                MaterialTheme.colorScheme.tertiary
            }
            val statusTextRes = if (document.isSignedCopy) {
                R.string.signed_status
            } else {
                R.string.pending_signature_status
            }
            Surface(
                color = statusColor.copy(alpha = 0.12f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (document.isSignedCopy) Icons.Default.Verified else Icons.Default.Draw,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(statusTextRes),
                        style = MaterialTheme.typography.labelLarge,
                        color = statusColor,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        SectionLabel(stringResource(R.string.detail_section_preview))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(360.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            if (document.thumbnailUri != null) {
                AsyncImage(
                    model = document.thumbnailUri,
                    contentDescription = stringResource(R.string.cd_document_thumbnail),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Description,
                    contentDescription = null,
                    modifier = Modifier.size(72.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                )
            }
        }

        PrimaryDocumentAction(
            document = document,
            onOpenPdf = onOpenPdf,
            onSign = onSign
        )

        SectionLabel(stringResource(R.string.detail_section_info))
        DocumentInfoSection(document)

        SectionLabel(stringResource(R.string.detail_section_text))
        OcrStatusSection(
            status = document.ocrStatus,
            onRetryOcr = onRetryOcr
        )
        OcrTextSection(
            extractedText = document.extractedText,
            expanded = showOcrText,
            onToggleExpanded = { showOcrText = !showOcrText },
            onCopyText = { text ->
                clipboardManager.setText(AnnotatedString(text))
            }
        )

        if (isPro && !document.suggestedName.isNullOrBlank() && document.suggestedName != document.displayName) {
            SmartSuggestionCard(
                document = document,
                proposedFolderName = proposedFolderName,
                onApply = {
                    onApplySmartSuggestion(document.suggestedName, document.category, proposedFolderName)
                },
                onEdit = { showSmartEditDialog = true },
                onIgnore = onIgnoreSmartSuggestion
            )
        } else if (!isPro && document.categoryLabel != null && document.ocrStatus == OcrStatus.DONE) {
            SmartHintCard(categoryLabel = stringResource(document.categoryLabel))
        }

        SecondaryDocumentActions(
            onShare = onShare,
            onRename = onRename,
            onMove = onMove
        )

        DeleteDocumentAction(onDelete = onDelete)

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
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.SemiBold
    )
}

@Composable
private fun PrimaryDocumentAction(
    document: DocumentDetailUiModel,
    onOpenPdf: () -> Unit,
    onSign: () -> Unit
) {
    val shouldSign = document.requiresSignature && !document.isSignedCopy
    Button(
        onClick = if (shouldSign) onSign else onOpenPdf,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(vertical = 14.dp)
    ) {
        Icon(
            imageVector = if (shouldSign) Icons.Default.Draw else Icons.Default.OpenInNew,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(if (shouldSign) R.string.sign_document_action else R.string.open_pdf),
            maxLines = 1
        )
    }
}

@Composable
private fun DocumentInfoSection(document: DocumentDetailUiModel) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            InfoRow(
                label = stringResource(R.string.smart_category),
                value = document.categoryLabel?.let { stringResource(it) } ?: stringResource(R.string.category_other)
            )
            InfoRow(
                label = stringResource(R.string.smart_folder),
                value = document.folderName ?: stringResource(R.string.no_folder)
            )

            if (document.requiresSignature && !document.isSignedCopy) {
                StatusNotice(
                    text = stringResource(R.string.pending_signature_status),
                    color = MaterialTheme.colorScheme.tertiary
                )
            } else if (document.isSignedCopy) {
                StatusNotice(
                    text = stringResource(R.string.signed_status),
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(0.42f),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            modifier = Modifier.weight(0.58f),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StatusNotice(text: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.12f),
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelMedium,
            color = color,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun SecondaryDocumentActions(
    onShare: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onShare,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.share), maxLines = 1)
            }
            OutlinedButton(
                onClick = onRename,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.rename), maxLines = 1)
            }
        }
        OutlinedButton(
            onClick = onMove,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.DriveFileMove, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.move_to_folder), maxLines = 1)
        }
    }
}

@Composable
private fun MoveToFolderDialog(
    folders: List<FolderItem>,
    selectedFolderId: Long?,
    onMove: (Long?) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.move_to_folder)) },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                item {
                    FolderChoiceRow(
                        label = stringResource(R.string.no_folder),
                        selected = selectedFolderId == null,
                        icon = Icons.Default.FolderOpen,
                        onClick = { onMove(null) }
                    )
                }
                items(folders) { folder ->
                    FolderChoiceRow(
                        label = folder.name,
                        selected = selectedFolderId == folder.id,
                        icon = Icons.Default.Folder,
                        onClick = { onMove(folder.id) }
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
private fun FolderChoiceRow(
    label: String,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    ListItem(
        headlineContent = {
            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        leadingContent = {
            Icon(icon, contentDescription = null)
        },
        trailingContent = {
            if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        },
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    )
}

@Composable
private fun DeleteDocumentAction(onDelete: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.CenterEnd
    ) {
        TextButton(
            onClick = onDelete,
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
        ) {
            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.delete))
        }
    }
}

@Composable
private fun OcrTextSection(
    extractedText: String?,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onCopyText: (String) -> Unit
) {
    val hasText = !extractedText.isNullOrBlank()

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.18f)
        ),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.TextSnippet,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(R.string.ocr_text_title),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                if (hasText) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = { extractedText?.let(onCopyText) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.ocr_text_copy),
                                fontSize = 12.sp
                            )
                        }
                        TextButton(
                            onClick = onToggleExpanded,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) {
                            Text(
                                text = stringResource(
                                    if (expanded) R.string.ocr_text_hide else R.string.ocr_text_show
                                ),
                                fontSize = 12.sp
                            )
                            Spacer(Modifier.width(2.dp))
                            Icon(
                                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            if (hasText && expanded) {
                Text(
                    text = extractedText.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = stringResource(
                        if (hasText) R.string.ocr_text_available_body else R.string.ocr_text_empty_body
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SmartSuggestionCard(
    document: DocumentDetailUiModel,
    proposedFolderName: String?,
    onApply: () -> Unit,
    onEdit: () -> Unit,
    onIgnore: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.06f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.smart_suggestion_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            SmartSuggestionLine(
                label = stringResource(R.string.smart_recognized),
                value = document.categoryLabel?.let { stringResource(it) } ?: stringResource(R.string.category_other)
            )
            SmartSuggestionLine(
                label = stringResource(R.string.smart_suggested_name),
                value = document.suggestedName.orEmpty()
            )
            SmartSuggestionLine(
                label = stringResource(R.string.smart_proposed_folder),
                value = when {
                    proposedFolderName == null -> stringResource(R.string.no_folder)
                    document.preferredFolderName != null -> stringResource(
                        R.string.smart_preferred_folder_value,
                        proposedFolderName
                    )
                    else -> proposedFolderName
                }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onApply,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                ) {
                    Text(stringResource(R.string.smart_apply), maxLines = 1)
                }
                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                ) {
                    Text(stringResource(R.string.smart_edit), maxLines = 1)
                }
                TextButton(
                    onClick = onIgnore,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                ) {
                    Text(stringResource(R.string.smart_ignore), maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun SmartSuggestionLoadingCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.06f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.smart_analyzing_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.smart_analyzing_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SmartSuggestionFailedCard(
    onRetry: () -> Unit,
    onIgnore: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.06f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.18f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Error,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.smart_failed_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Text(
                text = stringResource(R.string.smart_failed_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onRetry,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(stringResource(R.string.ocr_retry))
                }
                TextButton(onClick = onIgnore) {
                    Text(stringResource(R.string.smart_ignore))
                }
            }
        }
    }
}

@Composable
private fun SmartSuggestionLine(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SmartHintCard(categoryLabel: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        )
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.smart_free_hint, categoryLabel),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun categoryFolderName(category: String): String = stringResource(
    when (category) {
        "invoice" -> R.string.category_folder_invoice
        "receipt" -> R.string.category_folder_receipt
        "contract" -> R.string.category_folder_contract
        "tax" -> R.string.category_folder_tax
        "note" -> R.string.category_folder_note
        else -> R.string.category_folder_other
    }
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SmartSuggestionEditDialog(
    document: DocumentDetailUiModel,
    folders: List<FolderItem>,
    proposedFolderName: String?,
    onApply: (String, String?, String?) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(document.id, document.suggestedName) {
        mutableStateOf(document.suggestedName ?: document.displayName)
    }
    var category by remember(document.id, document.category) { mutableStateOf(document.category) }
    var folderName by remember(document.id, proposedFolderName) { mutableStateOf(proposedFolderName) }

    val categoryOptions = listOf(
        "invoice" to stringResource(R.string.category_invoice),
        "receipt" to stringResource(R.string.category_receipt),
        "contract" to stringResource(R.string.category_contract),
        "tax" to stringResource(R.string.category_tax),
        "note" to stringResource(R.string.category_note),
        "other" to stringResource(R.string.category_other)
    )
    val folderOptions = listOf(null to stringResource(R.string.no_folder)) +
        listOfNotNull(proposedFolderName?.let { it to it }) +
        folders.map { it.name to it.name }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.smart_edit_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.rename_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = stringResource(R.string.smart_category),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(categoryOptions) { (key, label) ->
                        FilterChip(
                            selected = category == key,
                            onClick = { category = key },
                            label = { Text(label, maxLines = 1) }
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.smart_folder),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(folderOptions.distinctBy { it.first?.lowercase(Locale.US) ?: "" }) { (key, label) ->
                        FilterChip(
                            selected = folderName == key,
                            onClick = { folderName = key },
                            label = { Text(label, maxLines = 1) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onApply(name, category, folderName) },
                enabled = name.isNotBlank()
            ) {
                Text(stringResource(R.string.smart_apply))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
private fun OcrStatusSection(
    status: OcrStatus,
    onRetryOcr: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val (icon, color, labelRes) = when (status) {
                    OcrStatus.NONE -> Triple(Icons.Default.HelpOutline, MaterialTheme.colorScheme.outline, R.string.ocr_status_none)
                    OcrStatus.PENDING -> Triple(Icons.Default.HourglassEmpty, MaterialTheme.colorScheme.primary, R.string.ocr_status_pending)
                    OcrStatus.PROCESSING -> Triple(Icons.Default.Sync, MaterialTheme.colorScheme.primary, R.string.ocr_status_processing)
                    OcrStatus.DONE -> Triple(Icons.Default.CheckCircle, Color(0xFF4CAF50), R.string.ocr_status_done)
                    OcrStatus.NO_TEXT -> Triple(Icons.Default.ErrorOutline, MaterialTheme.colorScheme.tertiary, R.string.ocr_status_no_text)
                    OcrStatus.FAILED -> Triple(Icons.Default.Error, MaterialTheme.colorScheme.error, R.string.ocr_status_failed)
                }
                
                if (status == OcrStatus.PROCESSING) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
                }
                
                Text(
                    text = stringResource(labelRes),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = color
                )
                
                if (status.needsRecovery) {
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onRetryOcr, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.ocr_retry), fontSize = 12.sp)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(ocrStatusBodyRes(status)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun ocrStatusBodyRes(status: OcrStatus): Int = when (status) {
    OcrStatus.NONE -> R.string.ocr_status_none_body
    OcrStatus.PENDING -> R.string.ocr_status_pending_body
    OcrStatus.PROCESSING -> R.string.ocr_status_processing_body
    OcrStatus.DONE -> R.string.ocr_status_done_body
    OcrStatus.NO_TEXT -> R.string.ocr_status_no_text_body
    OcrStatus.FAILED -> R.string.ocr_status_failed_body
}

private fun OcrStatus.isFinished(): Boolean = this == OcrStatus.DONE || needsRecovery

private val OcrStatus.needsRecovery: Boolean
    get() = this == OcrStatus.NO_TEXT || this == OcrStatus.FAILED

@Composable
private fun FileNotFoundContent(onDeleteOrphan: () -> Unit, onBack: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.ErrorOutline,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.error_file_missing),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onBack) { Text(stringResource(R.string.back)) }
            Button(
                onClick = onDeleteOrphan,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error
                )
            ) { Text(stringResource(R.string.delete_entry)) }
        }
    }
}

@Composable
private fun LoadingContent() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
private fun ErrorContent(message: String) {
    Box(
        Modifier.fillMaxSize().padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(message, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
    }
}

@Composable
private fun RenameDialog(
    currentName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(currentName) }
    val isValid = text.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename_dialog_title)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(stringResource(R.string.rename_hint)) },
                singleLine = true,
                isError = !isValid,
                supportingText = {
                    if (!isValid) Text(stringResource(R.string.rename_empty_error))
                }
            )
        },
        confirmButton = {
            TextButton(onClick = { if (isValid) onConfirm(text) }, enabled = isValid) {
                Text(stringResource(R.string.confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}
