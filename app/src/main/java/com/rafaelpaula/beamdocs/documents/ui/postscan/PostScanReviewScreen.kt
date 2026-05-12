package com.rafaelpaula.beamdocs.documents.ui.postscan

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.rafaelpaula.beamdocs.core.billing.FeatureManager
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.model.MAX_FOLDER_NAME_LENGTH
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailAction
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailEvent
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun PostScanReviewRoute(
    documentId: Long,
    onNavigateBack: () -> Unit,
    onNavigateToDocuments: () -> Unit,
    onNavigateToPaywall: (String) -> Unit,
    onNavigateToSignDocument: (Long) -> Unit,
    viewModel: DocumentDetailViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isPro by viewModel.isPro.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val scanPageQuota by viewModel.scanPageQuota.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(documentId) {
        viewModel.loadDocument(documentId)
    }

    LaunchedEffect(uiState) {
        val doc = (uiState as? DocumentDetailUiState.Success)?.document ?: return@LaunchedEffect
        if (!doc.ocrStatus.isFinished()) {
            delay(1500)
            viewModel.loadDocument(documentId)
        }
    }

    var createdFolderId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is DocumentDetailEvent.NavigateBack -> onNavigateBack()
                is DocumentDetailEvent.PostScanReviewSaved -> onNavigateToDocuments()
                is DocumentDetailEvent.NavigateToSignDocument -> onNavigateToSignDocument(event.documentId)
                is DocumentDetailEvent.NavigateToPaywall -> onNavigateToPaywall(event.source)
                is DocumentDetailEvent.ShowError -> {
                    val result = snackbarHostState.showSnackbar(context.getString(event.messageRes))
                    if (result == SnackbarResult.Dismissed) Unit
                }
                is DocumentDetailEvent.FolderCreated -> createdFolderId = event.folderId
                else -> Unit
            }
        }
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
        onSave = { name, folderId, requiresSignature, signNow, proposedFolderName ->
            viewModel.onAction(
                DocumentDetailAction.SavePostScanReview(
                    name = name,
                    folderId = folderId,
                    requiresSignature = requiresSignature,
                    signNow = signNow,
                    proposedFolderName = proposedFolderName
                )
            )
        },
        createdFolderId = createdFolderId,
        onFolderCreatedConsumed = { createdFolderId = null },
        onCreateFolder = { name -> viewModel.onAction(DocumentDetailAction.CreateFolder(name)) }
    )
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
    onSave: (name: String, folderId: Long?, requiresSignature: Boolean, signNow: Boolean, proposedFolderName: String?) -> Unit,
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
                    onSave = onSave,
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
    onSave: (name: String, folderId: Long?, requiresSignature: Boolean, signNow: Boolean, proposedFolderName: String?) -> Unit,
    createdFolderId: Long?,
    onFolderCreatedConsumed: () -> Unit,
    onCreateFolder: (String) -> Unit
) {
    var name by remember(document.id, document.displayName) { mutableStateOf(document.displayName) }
    var selectedFolderId by remember(document.id, document.folderId) { mutableStateOf(document.folderId) }
    var requiresSignature by remember(document.id, document.requiresSignature) { mutableStateOf(document.requiresSignature) }
    var hasAutoPrefilledSuggestion by remember(document.id) { mutableStateOf(false) }
    var canUndoAutoPrefill by remember(document.id) { mutableStateOf(false) }
    var autoPrefilledFolder by remember(document.id) { mutableStateOf(false) }
    var showFolderPicker by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }

    val proposedFolderName = document.preferredFolderName
        ?: document.category?.let { categoryFolderName(it) }
    val suggestedName = document.suggestedName
        ?.takeIf { it.isNotBlank() && it != document.displayName }

    LaunchedEffect(document.id, document.ocrStatus, suggestedName, folders) {
        val canAutoPrefill = isPro && document.ocrStatus == OcrStatus.DONE && suggestedName != null
        if (!canAutoPrefill || hasAutoPrefilledSuggestion) return@LaunchedEffect
        name = suggestedName
        if (selectedFolderId == null && !proposedFolderName.isNullOrBlank()) {
            val matchedFolderId = folders.firstOrNull { it.name.equals(proposedFolderName, ignoreCase = true) }?.id
            selectedFolderId = matchedFolderId
            autoPrefilledFolder = matchedFolderId != null
        }
        hasAutoPrefilledSuggestion = true
        canUndoAutoPrefill = true
    }

    LaunchedEffect(createdFolderId) {
        val folderId = createdFolderId ?: return@LaunchedEffect
        selectedFolderId = folderId
        showFolderPicker = false
        onFolderCreatedConsumed()
    }

    val selectedFolder = folders.firstOrNull { it.id == selectedFolderId }
    val canCreateFolder = isPro || folders.size < FeatureManager.FREE_CUSTOM_FOLDER_LIMIT
    val suggestedFolderName = proposedFolderName?.takeIf { it.isNotBlank() && it.length <= MAX_FOLDER_NAME_LENGTH }
    val suggestedFolderExists = suggestedFolderName != null &&
        folders.any { it.name.equals(suggestedFolderName, ignoreCase = true) }
    val canCreateSuggestedFolder = isPro &&
        canCreateFolder &&
        suggestedFolderName != null &&
        !suggestedFolderExists

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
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

        if (document.ocrStatus.needsRecovery) {
            InlineOcrRetry(onRetry = onRetryOcr)
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.review_document_name_label),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                isError = name.isBlank(),
                supportingText = {
                    if (name.isBlank()) Text(stringResource(R.string.rename_empty_error))
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        FolderRowSelector(
            selectedFolderName = selectedFolder?.name,
            onClick = { showFolderPicker = true }
        )

        SmartHintRow(
            isPro = isPro,
            ocrStatus = document.ocrStatus,
            suggestedName = suggestedName,
            proposedFolderName = proposedFolderName,
            categoryLabelRes = document.categoryLabel,
            canUndoAutoPrefill = canUndoAutoPrefill,
            autoPrefilledFolder = autoPrefilledFolder,
            canCreateSuggestedFolder = canCreateSuggestedFolder,
            onUndoAutoPrefill = {
                name = document.displayName
                selectedFolderId = document.folderId
                canUndoAutoPrefill = false
                autoPrefilledFolder = false
            },
            onApplyManual = {
                suggestedName?.let { name = it }
                if (!proposedFolderName.isNullOrBlank()) {
                    val matched = folders.firstOrNull { it.name.equals(proposedFolderName, ignoreCase = true) }
                    if (matched != null) {
                        selectedFolderId = matched.id
                    }
                }
            },
            onCreateSuggestedFolder = {
                suggestedFolderName?.let(onCreateFolder)
            }
        )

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

        SignatureCompactRow(
            requiresSignature = requiresSignature,
            onMark = { requiresSignature = true },
            onRemoveMark = { requiresSignature = false }
        )

        Spacer(Modifier.height(4.dp))

        SaveActions(
            requiresSignature = requiresSignature,
            isNameValid = name.isNotBlank(),
            onSave = { signNow ->
                val effectiveProposed = suggestedFolderName?.takeIf {
                    selectedFolderId == null && canCreateSuggestedFolder
                }
                onSave(name.trim(), selectedFolderId, requiresSignature, signNow, effectiveProposed)
            }
        )
    }

    if (showFolderPicker) {
        FolderPickerSheet(
            folders = folders,
            selectedFolderId = selectedFolderId,
            canCreateFolder = canCreateFolder,
            onPick = { folderId ->
                selectedFolderId = folderId
                showFolderPicker = false
            },
            onCreateFolderClick = {
                showFolderPicker = false
                showCreateFolderDialog = true
            },
            onDismiss = { showFolderPicker = false }
        )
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
}

@Composable
private fun PreviewBox(document: DocumentDetailUiModel) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(280.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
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
private fun InlineOcrRetry(onRetry: () -> Unit) {
    TextButton(
        onClick = onRetry,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Sync,
            contentDescription = null,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = stringResource(R.string.ocr_retry),
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Composable
private fun FolderRowSelector(
    selectedFolderName: String?,
    onClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.review_folder_label),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (selectedFolderName != null) Icons.Default.Folder else Icons.Default.FolderOpen,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = selectedFolderName ?: stringResource(R.string.no_folder),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FolderPickerSheet(
    folders: List<FolderItem>,
    selectedFolderId: Long?,
    canCreateFolder: Boolean,
    onPick: (Long?) -> Unit,
    onCreateFolderClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = stringResource(R.string.review_folder_picker_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            FolderPickerRow(
                icon = Icons.Default.FolderOpen,
                label = stringResource(R.string.no_folder),
                selected = selectedFolderId == null,
                onClick = {
                    scope.launch { sheetState.hide() }
                    onPick(null)
                }
            )
            folders.forEach { folder ->
                FolderPickerRow(
                    icon = Icons.Default.Folder,
                    label = folder.name,
                    selected = selectedFolderId == folder.id,
                    onClick = {
                        scope.launch { sheetState.hide() }
                        onPick(folder.id)
                    }
                )
            }
            if (canCreateFolder) {
                HorizontalDivider(
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(vertical = 4.dp, horizontal = 16.dp)
                )
                FolderPickerRow(
                    icon = Icons.Default.CreateNewFolder,
                    label = stringResource(R.string.new_folder_option),
                    selected = false,
                    onClick = {
                        scope.launch { sheetState.hide() }
                        onCreateFolderClick()
                    },
                    accentTint = true
                )
            }
        }
    }
}

@Composable
private fun FolderPickerRow(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    accentTint: Boolean = false
) {
    val baseTint = if (accentTint) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        onClick = onClick,
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f) else Color.Transparent,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = baseTint
            )
            Spacer(Modifier.width(14.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (accentTint) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun SmartHintRow(
    isPro: Boolean,
    ocrStatus: OcrStatus,
    suggestedName: String?,
    proposedFolderName: String?,
    categoryLabelRes: Int?,
    canUndoAutoPrefill: Boolean,
    autoPrefilledFolder: Boolean,
    canCreateSuggestedFolder: Boolean,
    onUndoAutoPrefill: () -> Unit,
    onApplyManual: () -> Unit,
    onCreateSuggestedFolder: () -> Unit
) {
    val ocrReady = ocrStatus == OcrStatus.DONE

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when {
            canUndoAutoPrefill && suggestedName != null -> SmartHintSurface(
                primaryText = stringResource(R.string.smart_auto_prefill_title),
                secondaryText = stringResource(
                    if (autoPrefilledFolder) {
                        R.string.smart_auto_prefill_body
                    } else {
                        R.string.smart_auto_prefill_name_body
                    }
                ),
                actionLabel = stringResource(R.string.undo),
                onAction = onUndoAutoPrefill
            )
            isPro && ocrReady && suggestedName != null -> {
                val label = proposedFolderName
                    ?: categoryLabelRes?.let { stringResource(it) }
                    ?: suggestedName
                SmartHintSurface(
                    primaryText = stringResource(R.string.smart_suggestion_inline, label),
                    secondaryText = null,
                    actionLabel = stringResource(R.string.smart_apply),
                    onAction = onApplyManual
                )
            }
            !isPro && ocrReady && categoryLabelRes != null -> {
                SmartHintSurface(
                    primaryText = stringResource(R.string.smart_free_hint, stringResource(categoryLabelRes)),
                    secondaryText = null,
                    actionLabel = null,
                    onAction = null
                )
            }
            else -> Unit
        }

        if (isPro && ocrReady && canCreateSuggestedFolder && proposedFolderName != null) {
            SmartHintSurface(
                primaryText = stringResource(R.string.smart_suggestion_inline, proposedFolderName),
                secondaryText = null,
                actionLabel = stringResource(R.string.smart_create_folder),
                onAction = onCreateSuggestedFolder
            )
        }
    }
}

@Composable
private fun SmartHintSurface(
    primaryText: String,
    secondaryText: String?,
    actionLabel: String?,
    onAction: (() -> Unit)?
) {
    Surface(
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.06f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = primaryText,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!secondaryText.isNullOrBlank()) {
                    Text(
                        text = secondaryText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = onAction) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
private fun SignatureCompactRow(
    requiresSignature: Boolean,
    onMark: () -> Unit,
    onRemoveMark: () -> Unit
) {
    Surface(
        color = if (requiresSignature)
            MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
        else
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Draw,
                contentDescription = null,
                tint = if (requiresSignature) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = if (requiresSignature)
                    stringResource(R.string.signature_marked_title)
                else
                    stringResource(R.string.signature_optional_title),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (requiresSignature) {
                TextButton(onClick = onRemoveMark) {
                    Text(stringResource(R.string.action_remove_to_sign_short))
                }
            } else {
                TextButton(onClick = onMark) {
                    Text(stringResource(R.string.action_mark_to_sign_short))
                }
            }
        }
    }
}

@Composable
private fun SaveActions(
    requiresSignature: Boolean,
    isNameValid: Boolean,
    onSave: (Boolean) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (requiresSignature) {
            Button(
                onClick = { onSave(true) },
                enabled = isNameValid,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp),
                contentPadding = ButtonDefaults.ContentPadding
            ) {
                Icon(Icons.Default.Draw, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.sign_now), fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
                onClick = { onSave(false) },
                enabled = isNameValid,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(stringResource(R.string.save_sign_later), fontWeight = FontWeight.SemiBold)
            }
        } else {
            Button(
                onClick = { onSave(false) },
                enabled = isNameValid,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.Save, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.post_scan_save), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun OcrStatusPill(status: OcrStatus) {
    val data = when (status) {
        OcrStatus.NONE -> OcrStatusPillData(Icons.Default.HourglassEmpty, MaterialTheme.colorScheme.outline, R.string.ocr_status_none)
        OcrStatus.PENDING -> OcrStatusPillData(Icons.Default.HourglassEmpty, MaterialTheme.colorScheme.primary, R.string.ocr_status_pending)
        OcrStatus.PROCESSING -> OcrStatusPillData(Icons.Default.Sync, MaterialTheme.colorScheme.primary, R.string.ocr_status_processing)
        OcrStatus.DONE -> OcrStatusPillData(Icons.Default.CheckCircle, Color(0xFF4CAF50), R.string.ocr_status_done)
        OcrStatus.NO_TEXT -> OcrStatusPillData(Icons.Default.Error, MaterialTheme.colorScheme.tertiary, R.string.ocr_status_no_text)
        OcrStatus.FAILED -> OcrStatusPillData(Icons.Default.Error, MaterialTheme.colorScheme.error, R.string.ocr_status_failed)
    }

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = data.color.copy(alpha = 0.1f),
        border = BorderStroke(1.dp, data.color.copy(alpha = 0.22f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (status == OcrStatus.PROCESSING) {
                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
            } else {
                Icon(data.icon, contentDescription = null, modifier = Modifier.size(14.dp), tint = data.color)
            }
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(data.labelRes),
                style = MaterialTheme.typography.labelMedium,
                color = data.color,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private data class OcrStatusPillData(
    val icon: ImageVector,
    val color: Color,
    val labelRes: Int
)

@Composable
private fun CreateFolderDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var folderName by remember { mutableStateOf("") }
    val trimmedName = folderName.trim()
    val isError = folderName.length > MAX_FOLDER_NAME_LENGTH
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.new_folder_title)) },
        text = {
            OutlinedTextField(
                value = folderName,
                onValueChange = { if (it.length <= MAX_FOLDER_NAME_LENGTH) folderName = it },
                label = { Text(stringResource(R.string.folder_name_label)) },
                singleLine = true,
                isError = isError,
                supportingText = {
                    Text(
                        text = "${folderName.length}/$MAX_FOLDER_NAME_LENGTH",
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

private fun OcrStatus.isFinished(): Boolean = this == OcrStatus.DONE || needsRecovery

private val OcrStatus.needsRecovery: Boolean
    get() = this == OcrStatus.NO_TEXT || this == OcrStatus.FAILED
