package com.rafaelpaula.beamdocs.documents.ui.postscan

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailAction
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailEvent
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailViewModel
import com.rafaelpaula.beamdocs.paywall.PaywallSource
import com.rafaelpaula.beamdocs.scanner.ui.ScanUiState
import com.rafaelpaula.beamdocs.scanner.ui.ScanViewModel
import com.rafaelpaula.beamdocs.scanner.ui.toActionRes
import com.rafaelpaula.beamdocs.scanner.ui.toMessageRes
import com.rafaelpaula.beamdocs.scanner.ui.toPaywallSource
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun PostScanReviewRoute(
    documentId: Long,
    onNavigateBack: () -> Unit,
    onNavigateToDocuments: () -> Unit,
    onNavigateToPaywall: (String) -> Unit,
    onNavigateToSignDocument: (Long) -> Unit,
    onNavigateToPostScanReview: (Long) -> Unit,
    viewModel: DocumentDetailViewModel = hiltViewModel(),
    scanViewModel: ScanViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scanState by scanViewModel.uiState.collectAsStateWithLifecycle()
    val isPro by viewModel.isPro.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val scanCount by viewModel.scanCount.collectAsStateWithLifecycle()
    val scanPageQuota by viewModel.scanPageQuota.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(documentId) {
        viewModel.loadDocument(documentId)
    }

    val scanLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        scanViewModel.handleScanResult(result.resultCode, result.data)
    }

    LaunchedEffect(uiState) {
        val doc = (uiState as? DocumentDetailUiState.Success)?.document ?: return@LaunchedEffect
        if (!doc.ocrStatus.isFinished()) {
            delay(1500)
            viewModel.loadDocument(documentId)
        }
    }

    LaunchedEffect(scanState) {
        when (val state = scanState) {
            is ScanUiState.Success -> {
                scanViewModel.resetState()
                onNavigateToPostScanReview(state.documentId)
            }
            is ScanUiState.Error -> {
                val errorMessage = context.getString(state.error.toMessageRes())
                val result = snackbarHostState.showSnackbar(
                    message = errorMessage,
                    actionLabel = state.error.toActionRes()?.let(context::getString)
                )
                val paywallSource = state.error.toPaywallSource()
                if (result == SnackbarResult.ActionPerformed && paywallSource != null) {
                    onNavigateToPaywall(paywallSource)
                }
                scanViewModel.resetState()
            }
            ScanUiState.Cancelled -> scanViewModel.resetState()
            else -> Unit
        }
    }

    var showSaveSheet by remember { mutableStateOf(false) }
    var createdFolderId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is DocumentDetailEvent.NavigateBack -> onNavigateBack()
                is DocumentDetailEvent.PostScanReviewSaved,
                is DocumentDetailEvent.SmartSuggestionApplied -> {
                    showSaveSheet = true
                }
                is DocumentDetailEvent.NavigateToSignDocument -> onNavigateToSignDocument(event.documentId)
                is DocumentDetailEvent.NavigateToPaywall -> onNavigateToPaywall(event.source)
                is DocumentDetailEvent.ShowError -> snackbarHostState.showSnackbar(context.getString(event.messageRes))
                is DocumentDetailEvent.FolderCreated -> createdFolderId = event.folderId
                else -> Unit
            }
        }
    }

    val doc = (uiState as? DocumentDetailUiState.Success)?.document

    if (showSaveSheet && doc != null) {
        PostSaveActionSheet(
            documentId = doc.id,
            requiresSignature = doc.requiresSignature,
            onOpen = { viewModel.onAction(DocumentDetailAction.OpenPdfClick) },
            onSignNow = { id ->
                if (!doc.requiresSignature) {
                    viewModel.onAction(DocumentDetailAction.MarkRequiresSignature)
                }
                viewModel.onAction(DocumentDetailAction.SignClick)
            },
            onMarkAsToSign = { viewModel.onAction(DocumentDetailAction.MarkRequiresSignature) },
            onRemoveSignatureStatus = { viewModel.onAction(DocumentDetailAction.RemoveRequiresSignature) },
            onDone = {
                if (!isPro && scanCount == 3) {
                    onNavigateToPaywall(PaywallSource.THIRD_SCAN_COMPLETED)
                } else {
                    onNavigateToDocuments()
                }
            },
            onDismiss = {
                // Same as onDone if dismissed via drag or back
                if (!isPro && scanCount == 3) {
                    onNavigateToPaywall(PaywallSource.THIRD_SCAN_COMPLETED)
                } else {
                    onNavigateToDocuments()
                }
            }
        )
    }

    PostScanReviewScreen(
        uiState = uiState,
        isPro = isPro,
        remainingScanPages = scanPageQuota.remainingPages,
        scanPageLimit = scanPageQuota.limitPages,
        folders = folders,
        snackbarHostState = snackbarHostState,
        onBack = { viewModel.onAction(DocumentDetailAction.BackClick) },
        onRetryOcr = { viewModel.onAction(DocumentDetailAction.RetryOcr) },
        onRescan = {
            val requiresSignature = doc?.requiresSignature ?: false
            scanViewModel.startScan(context as Activity, scanLauncher, requiresSignature)
        },
        onSave = { name, folderId, requiresSignature, signNow ->
            viewModel.onAction(DocumentDetailAction.SavePostScanReview(name, folderId, requiresSignature, signNow))
        },
        onApplySmartSuggestion = { name, category, folderName ->
            viewModel.onAction(DocumentDetailAction.ApplySmartSuggestion(name, category, folderName))
        },
        onIgnoreSmartSuggestion = {
            viewModel.onAction(DocumentDetailAction.IgnoreSmartSuggestion)
        },
        createdFolderId = createdFolderId,
        onFolderCreatedConsumed = { createdFolderId = null },
        onCreateFolder = { name -> viewModel.onAction(DocumentDetailAction.CreateFolder(name)) }
    )

    if (scanState is ScanUiState.Scanning || scanState is ScanUiState.Saving) {
        LoadingContent()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PostScanReviewScreen(
    uiState: DocumentDetailUiState,
    isPro: Boolean,
    remainingScanPages: Int,
    scanPageLimit: Int,
    folders: List<FolderItem>,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onRetryOcr: () -> Unit,
    onRescan: () -> Unit,
    onSave: (String, Long?, Boolean, Boolean) -> Unit,
    onApplySmartSuggestion: (String, String?, String?) -> Unit,
    onIgnoreSmartSuggestion: () -> Unit,
    createdFolderId: Long?,
    onFolderCreatedConsumed: () -> Unit,
    onCreateFolder: (String) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val titleRes = when ((uiState as? DocumentDetailUiState.Success)?.document?.sourceType) {
                        SOURCE_TYPE_IMPORT -> R.string.post_scan_review_pdf_title
                        else -> R.string.post_scan_review_title
                    }
                    Text(stringResource(titleRes))
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back_button)
                        )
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
                is DocumentDetailUiState.FileNotFound -> ErrorContent(stringResource(R.string.error_file_missing))
                is DocumentDetailUiState.Error -> ErrorContent(state.message)
                is DocumentDetailUiState.Success -> PostScanReviewContent(
                    document = state.document,
                    isPro = isPro,
                    remainingScanPages = remainingScanPages,
                    scanPageLimit = scanPageLimit,
                    folders = folders,
                    onRetryOcr = onRetryOcr,
                    onRescan = onRescan,
                    onSave = onSave,
                    onApplySmartSuggestion = onApplySmartSuggestion,
                    onIgnoreSmartSuggestion = onIgnoreSmartSuggestion,
                    createdFolderId = createdFolderId,
                    onFolderCreatedConsumed = onFolderCreatedConsumed,
                    onCreateFolder = onCreateFolder
                )
            }
        }
    }
}

@Composable
private fun PostScanReviewContent(
    document: DocumentDetailUiModel,
    isPro: Boolean,
    remainingScanPages: Int,
    scanPageLimit: Int,
    folders: List<FolderItem>,
    onRetryOcr: () -> Unit,
    onRescan: () -> Unit,
    onSave: (String, Long?, Boolean, Boolean) -> Unit,
    onApplySmartSuggestion: (String, String?, String?) -> Unit,
    onIgnoreSmartSuggestion: () -> Unit,
    createdFolderId: Long?,
    onFolderCreatedConsumed: () -> Unit,
    onCreateFolder: (String) -> Unit
) {
    var name by remember(document.id, document.displayName) { mutableStateOf(document.displayName) }
    var selectedFolderId by remember(document.id, document.folderId) { mutableStateOf(document.folderId) }
    var requiresSignature by remember(document.id, document.requiresSignature) { mutableStateOf(document.requiresSignature) }
    var hasAutoPrefilledSuggestion by remember(document.id) { mutableStateOf(false) }
    var canUndoAutoPrefill by remember(document.id) { mutableStateOf(false) }
    var showCreateFolderDialog by remember(document.id) { mutableStateOf(false) }
    val proposedFolderName = document.preferredFolderName
        ?: document.category?.let { categoryFolderName(it) }
    val suggestedName = document.suggestedName
        ?.takeIf { it.isNotBlank() && it != document.displayName }

    LaunchedEffect(document.id, document.ocrStatus, suggestedName, folders) {
        val canAutoPrefill = isPro && document.ocrStatus == OcrStatus.DONE && suggestedName != null
        if (!canAutoPrefill || hasAutoPrefilledSuggestion) return@LaunchedEffect
        name = suggestedName
        if (selectedFolderId == null && !proposedFolderName.isNullOrBlank()) {
            selectedFolderId = folders.firstOrNull { it.name.equals(proposedFolderName, ignoreCase = true) }?.id
        }
        hasAutoPrefilledSuggestion = true
        canUndoAutoPrefill = true
    }
    LaunchedEffect(createdFolderId) {
        val folderId = createdFolderId ?: return@LaunchedEffect
        selectedFolderId = folderId
        onFolderCreatedConsumed()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        PreviewBox(document)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OcrStatusPill(document.ocrStatus)
            Text(
                text = "${document.formattedDate} · ${pluralStringResource(R.plurals.page_count, document.pageCount, document.pageCount)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(stringResource(R.string.rename_hint)) },
            singleLine = true,
            isError = name.isBlank(),
            supportingText = {
                if (name.isBlank()) Text(stringResource(R.string.rename_empty_error))
            },
            modifier = Modifier.fillMaxWidth()
        )

        FolderSelector(
            folders = folders,
            selectedFolderId = selectedFolderId,
            canCreateFolder = isPro || folders.size < 3,
            onSelected = { selectedFolderId = it },
            onCreateFolder = { showCreateFolderDialog = true }
        )
            }
        }
        if (showCreateFolderDialog) {
            CreateFolderDialog(
                onDismiss = { showCreateFolderDialog = false },
                onConfirm = { folderName ->
                    onCreateFolder(folderName)
                    showCreateFolderDialog = false
                }
            )
        }

        if (canUndoAutoPrefill && suggestedName != null && name == suggestedName) {
            Surface(
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.smart_prefill_applied),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    TextButton(
                        onClick = {
                            name = document.displayName
                            canUndoAutoPrefill = false
                        }
                    ) {
                        Text(stringResource(R.string.smart_prefill_undo))
                    }
                }
            }
        }

        if (document.sourceType == SOURCE_TYPE_SCAN && !isPro) {
            Text(
                text = stringResource(R.string.scan_pages_remaining, remainingScanPages, scanPageLimit),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (document.sourceType == SOURCE_TYPE_IMPORT) {
            Text(
                text = stringResource(R.string.import_original_unchanged),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SignatureRequiredRow(
            checked = requiresSignature,
            onCheckedChange = { requiresSignature = it }
        )

        if (isPro) {
            when {
                !document.ocrStatus.isFinished() ->
                    SmartSuggestionLoadingCard()
                document.ocrStatus.needsRecovery ->
                    OcrRecoveryCard(
                        status = document.ocrStatus,
                        onRetry = onRetryOcr,
                        onRescan = onRescan,
                        onContinue = onIgnoreSmartSuggestion
                    )
                !document.suggestedName.isNullOrBlank() && document.suggestedName != document.displayName ->
                    SmartSuggestionCard(
                        document = document,
                        proposedFolderName = proposedFolderName,
                        onApply = {
                            onApplySmartSuggestion(document.suggestedName, document.category, proposedFolderName)
                        },
                        onIgnore = onIgnoreSmartSuggestion
                    )
            }
        } else if (document.categoryLabel != null && document.ocrStatus == OcrStatus.DONE) {
            SmartFreeHint(categoryLabel = stringResource(document.categoryLabel))
        } else if (document.ocrStatus.needsRecovery) {
            OcrRecoveryCard(status = document.ocrStatus, onRetry = onRetryOcr, onRescan = onRescan)
        }

        if (requiresSignature) {
            Button(
                onClick = { onSave(name, selectedFolderId, true, true) },
                enabled = name.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Draw, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.sign_now))
            }

            OutlinedButton(
                onClick = { onSave(name, selectedFolderId, true, false) },
                enabled = name.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(stringResource(R.string.save_sign_later))
            }
        } else {
            Button(
                onClick = { onSave(name, selectedFolderId, false, false) },
                enabled = name.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Save, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.post_scan_save))
            }
        }
    }
}

@Composable
private fun SignatureRequiredRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onCheckedChange(!checked) }
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.requires_signature),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.requires_signature_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@Composable
private fun PreviewBox(document: DocumentDetailUiModel) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(300.dp)
            .clip(RoundedCornerShape(18.dp))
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
}

@Composable
private fun FolderSelector(
    folders: List<FolderItem>,
    selectedFolderId: Long?,
    canCreateFolder: Boolean,
    onSelected: (Long?) -> Unit,
    onCreateFolder: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.Folder,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.smart_folder),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(
                    selected = selectedFolderId == null,
                    onClick = { onSelected(null) },
                    label = { Text(stringResource(R.string.no_folder), maxLines = 1) }
                )
            }
            items(folders) { folder ->
                FilterChip(
                    selected = selectedFolderId == folder.id,
                    onClick = { onSelected(folder.id) },
                    label = { Text(folder.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }
            if (canCreateFolder) {
                item {
                    FilterChip(
                        selected = false,
                        onClick = onCreateFolder,
                        label = { Text(stringResource(R.string.new_folder_option), maxLines = 1) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.CreateNewFolder,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun CreateFolderDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var folderName by remember { mutableStateOf("") }
    val trimmedName = folderName.trim()
    val isError = folderName.length > 32
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.new_folder_title)) },
        text = {
            OutlinedTextField(
                value = folderName,
                onValueChange = { if (it.length <= 32) folderName = it },
                label = { Text(stringResource(R.string.folder_name_label)) },
                singleLine = true,
                isError = isError,
                supportingText = {
                    Text(
                        text = "${folderName.length}/32",
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.End
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(trimmedName) },
                enabled = trimmedName.isNotEmpty() && !isError
            ) {
                Text(text = stringResource(R.string.confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
private fun OcrStatusPill(status: OcrStatus) {
    val (icon, color, labelRes, _) = when (status) {
        OcrStatus.NONE -> OcrStatusPillData(Icons.Default.HourglassEmpty, MaterialTheme.colorScheme.outline, R.string.ocr_status_none, R.string.ocr_status_none_body)
        OcrStatus.PENDING -> OcrStatusPillData(Icons.Default.HourglassEmpty, MaterialTheme.colorScheme.primary, R.string.ocr_status_pending, R.string.ocr_status_pending_body)
        OcrStatus.PROCESSING -> OcrStatusPillData(Icons.Default.Sync, MaterialTheme.colorScheme.primary, R.string.ocr_status_processing, R.string.ocr_status_processing_body)
        OcrStatus.DONE -> OcrStatusPillData(Icons.Default.CheckCircle, Color(0xFF4CAF50), R.string.ocr_status_done, R.string.ocr_status_done_body)
        OcrStatus.NO_TEXT -> OcrStatusPillData(Icons.Default.Error, MaterialTheme.colorScheme.tertiary, R.string.ocr_status_no_text, R.string.ocr_status_no_text_body)
        OcrStatus.FAILED -> OcrStatusPillData(Icons.Default.Error, MaterialTheme.colorScheme.error, R.string.ocr_status_failed, R.string.ocr_status_failed_body)
    }

    Card(
        shape = RoundedCornerShape(999.dp),
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.1f)),
        border = BorderStroke(1.dp, color.copy(alpha = 0.2f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (status == OcrStatus.PROCESSING) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            } else {
                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = color)
            }
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(labelRes),
                style = MaterialTheme.typography.labelMedium,
                color = color,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private data class OcrStatusPillData(
    val icon: ImageVector,
    val color: Color,
    val labelRes: Int,
    val bodyRes: Int
)

@Composable
private fun SmartSuggestionCard(
    document: DocumentDetailUiModel,
    proposedFolderName: String?,
    onApply: () -> Unit,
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
                value = proposedFolderName ?: stringResource(R.string.no_folder)
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onApply,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                ) {
                    Text(stringResource(R.string.smart_apply), maxLines = 1)
                }
                TextButton(
                    onClick = onIgnore,
                    modifier = Modifier.weight(1f)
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
private fun OcrRecoveryCard(
    status: OcrStatus,
    onRetry: () -> Unit,
    onRescan: () -> Unit,
    onContinue: (() -> Unit)? = null
) {
    val color = if (status == OcrStatus.FAILED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
    val titleRes = if (status == OcrStatus.FAILED) R.string.ocr_recovery_failed_title else R.string.ocr_recovery_no_text_title
    val bodyRes = if (status == OcrStatus.FAILED) R.string.ocr_recovery_failed_body else R.string.ocr_recovery_no_text_body

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = color.copy(alpha = 0.06f)
        ),
        border = BorderStroke(1.dp, color.copy(alpha = 0.18f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = color
            )
            Text(
                text = stringResource(bodyRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onRetry,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.ocr_retry))
                }
                if (status == OcrStatus.NO_TEXT) {
                    OutlinedButton(
                        onClick = onRescan,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.ocr_rescan))
                    }
                }
                if (onContinue != null) {
                    TextButton(
                        onClick = onContinue,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.ocr_continue_manually))
                    }
                }
            }
        }
    }
}

private fun OcrStatus.isFinished(): Boolean = this == OcrStatus.DONE || needsRecovery

private val OcrStatus.needsRecovery: Boolean
    get() = this == OcrStatus.NO_TEXT || this == OcrStatus.FAILED

@Composable
private fun SmartFreeHint(categoryLabel: String) {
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

@Composable
private fun LoadingContent() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
private fun ErrorContent(message: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(message, color = MaterialTheme.colorScheme.error)
    }
}
