package com.rafaelpaula.beamdocs.documents.ui.list

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.ImageSearch
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.Search
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.scanner.ui.ScanUiState
import com.rafaelpaula.beamdocs.scanner.ui.ScanViewModel
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer

// ─────────────────────────────────────────────
// Route – owns ViewModels, wires state & actions
// ─────────────────────────────────────────────
@Composable
fun DocumentsRoute(
    onNavigateToDetail: (Long) -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToPaywall: (String) -> Unit,
    viewModel: DocumentsViewModel = hiltViewModel(),
    scanViewModel: ScanViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scanState by scanViewModel.uiState.collectAsStateWithLifecycle()
    val scanCount by viewModel.scanCount.collectAsStateWithLifecycle()
    val isPro by viewModel.isPro.collectAsStateWithLifecycle()
    val sortOrder by viewModel.sortOrder.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    
    val snackbarHostState = remember { SnackbarHostState() }
    val haptic = LocalHapticFeedback.current

    val scanLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        scanViewModel.handleScanResult(result.resultCode, result.data)
    }

    LaunchedEffect(scanState) {
        when (val s = scanState) {
            is ScanUiState.Success -> {
                scanViewModel.resetState()
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                
                if (!isPro && (scanCount == 1 || (scanCount > 0 && scanCount % 3 == 0))) {
                    onNavigateToPaywall(if (scanCount == 1) "first_scan_completed" else "regular_upsell")
                } else {
                    onNavigateToDetail(s.documentId)
                }
                
                snackbarHostState.showSnackbar(context.getString(R.string.document_saved))
            }
            is ScanUiState.Error -> {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                val errorMessage = when (s.message) {
                    "ERROR_NO_STORAGE" -> context.getString(R.string.error_no_storage)
                    "ERROR_PRO_LIMIT" -> context.getString(R.string.error_pro_limit_reached)
                    else -> s.message
                }
                snackbarHostState.showSnackbar(errorMessage)
                scanViewModel.resetState()
            }
            else -> Unit
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is DocumentsEvent.DocumentDeleted -> {
                    snackbarHostState.showSnackbar(context.getString(R.string.document_deleted))
                }
            }
        }
    }

    DocumentsScreen(
        uiState = uiState,
        scanState = scanState,
        isPro = isPro,
        sortOrder = sortOrder,
        snackbarHostState = snackbarHostState,
        onAction = { action ->
            when (action) {
                is DocumentsAction.SortClick -> {
                    if (!isPro) onNavigateToPaywall("advanced_sorting")
                }
                is DocumentsAction.ChangeSortOrder -> {
                    viewModel.setSortOrder(action.order)
                }
                is DocumentsAction.ScanClick -> {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    scanViewModel.startScan(context as Activity, scanLauncher)
                }
                is DocumentsAction.DocumentClick ->
                    onNavigateToDetail(action.id)
                is DocumentsAction.SettingsClick ->
                    onNavigateToSettings()
                is DocumentsAction.DeleteClick -> {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    viewModel.onAction(action)
                }
                is DocumentsAction.ShareClick -> {
                    val domainDoc = com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem(
                        id = action.document.id,
                        fileName = action.document.fileName,
                        fileUri = action.document.fileUri,
                        thumbnailUri = action.document.thumbnailUri,
                        createdAt = 0L,
                        pageCount = action.document.pageCount
                    )
                    val intent = com.rafaelpaula.beamdocs.core.file.ShareManager(context).buildShareIntent(domainDoc)
                    if (intent != null) {
                        context.startActivity(android.content.Intent.createChooser(intent, null))
                    }
                }
                is DocumentsAction.ConfirmRename -> {
                    scanViewModel.confirmSave(action.name, action.uri, action.pageCount)
                }
                is DocumentsAction.CancelScan -> {
                    scanViewModel.resetState()
                }
                is DocumentsAction.SearchQueryChanged -> {
                    viewModel.setSearchQuery(action.query)
                }
                else ->
                    viewModel.onAction(action)
            }
        },
        searchQuery = searchQuery
    )
}

// ─────────────────────────────────────────────
// Screen – pure stateless Composable
// ─────────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentsScreen(
    uiState: DocumentsUiState,
    scanState: ScanUiState,
    isPro: Boolean,
    sortOrder: SortOrder,
    searchQuery: String,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onAction: (DocumentsAction) -> Unit
) {
    var deleteTargetId by remember { mutableStateOf<Long?>(null) }
    var showSortDialog by remember { mutableStateOf(false) }
    var isSearchActive by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (isSearchActive) {
                        TextField(
                            value = searchQuery,
                            onValueChange = { onAction(DocumentsAction.SearchQueryChanged(it)) },
                            placeholder = { Text(stringResource(R.string.search_placeholder)) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent
                            ),
                            singleLine = true,
                            trailingIcon = {
                                IconButton(onClick = { 
                                    isSearchActive = false
                                    onAction(DocumentsAction.SearchQueryChanged(""))
                                }) {
                                    Icon(Icons.Default.Close, contentDescription = null)
                                }
                            }
                        )
                    } else {
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = stringResource(R.string.app_subtitle),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    if (!isSearchActive) {
                        IconButton(onClick = { 
                            if (isPro) showSortDialog = true 
                            else onAction(DocumentsAction.SortClick) 
                        }) {
                            Icon(
                                imageVector = if (isPro) Icons.Default.FilterList else Icons.Default.Lock,
                                contentDescription = stringResource(R.string.sort_title),
                                tint = if (isPro) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            )
                        }
                        IconButton(onClick = { isSearchActive = true }) {
                            Icon(Icons.Default.Search, contentDescription = null)
                        }
                        IconButton(onClick = { onAction(DocumentsAction.SettingsClick) }) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = stringResource(R.string.settings)
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            if (uiState !is DocumentsUiState.Empty) {
                FloatingActionButton(
                    onClick = { onAction(DocumentsAction.ScanClick) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.size(width = 84.dp, height = 84.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = null,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.scan_button),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp
                        )
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Crossfade(targetState = uiState, label = "ui_state_crossfade") { state ->
                when (state) {
                    is DocumentsUiState.Loading -> LoadingContent()
                    is DocumentsUiState.Empty ->
                        EmptyContent(onScanClick = { onAction(DocumentsAction.ScanClick) })
                    is DocumentsUiState.Success ->
                        DocumentsList(
                            documents = state.documents,
                            onDocumentClick = { onAction(DocumentsAction.DocumentClick(it)) },
                            onDeleteDocumentAction = { deleteTargetId = it },
                            onShareClick = { onAction(DocumentsAction.ShareClick(it)) }
                        )
                    is DocumentsUiState.Error ->
                        ErrorContent(
                            message = state.message,
                            onRetryClick = { onAction(DocumentsAction.RetryClick) }
                        )
                }
            }

            if (scanState is ScanUiState.Saving) SavingOverlay()

            if (scanState is ScanUiState.RenameRequest) {
                RenameDialog(
                    defaultName = scanState.defaultName,
                    onConfirm = { name ->
                        onAction(DocumentsAction.ConfirmRename(name, scanState.pdfUri, scanState.pageCount))
                    },
                    onDismiss = { onAction(DocumentsAction.CancelScan) }
                )
            }
        }
    }

    deleteTargetId?.let { id ->
        DeleteConfirmDialog(
            onConfirm = {
                onAction(DocumentsAction.DeleteClick(id))
                deleteTargetId = null
            },
            onDismiss = { deleteTargetId = null }
        )
    }

    if (showSortDialog) {
        SortDialog(
            currentOrder = sortOrder,
            onOrderSelected = {
                onAction(DocumentsAction.ChangeSortOrder(it))
                showSortDialog = false
            },
            onDismiss = { showSortDialog = false }
        )
    }
}

@Composable
private fun DocumentsList(
    documents: List<DocumentUiModel>,
    onDocumentClick: (Long) -> Unit,
    onDeleteDocumentAction: (Long) -> Unit,
    onShareClick: (DocumentUiModel) -> Unit
) {
    val recentDocs = documents.take(2)
    val remainingDocs = documents.drop(2)

    LazyColumn(
        contentPadding = PaddingValues(bottom = 100.dp, top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (recentDocs.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = stringResource(R.string.recent_documents),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.view_all),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { /* Logic */ }
                    )
                }
            }
            items(recentDocs, key = { "recent_${it.id}" }) { doc ->
                RecentDocumentCard(
                    document = doc,
                    onClick = { onDocumentClick(doc.id) },
                    onShareClick = { onShareClick(doc) },
                    onDeleteClick = { onDeleteDocumentAction(doc.id) },
                    modifier = Modifier.padding(horizontal = 16.dp).animateItem()
                )
            }
        }

        if (remainingDocs.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.all_documents),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(Modifier.width(8.dp))
                    HorizontalDivider(
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }
            }
            items(remainingDocs, key = { it.id }) { doc ->
                DocumentCard(
                    document = doc,
                    onClick = { onDocumentClick(doc.id) },
                    onDeleteClick = { onDeleteDocumentAction(doc.id) },
                    onShareClick = { onShareClick(doc) },
                    modifier = Modifier.padding(horizontal = 16.dp).animateItem()
                )
            }
        }
        
        // Search Hint
        val isProcessingAny = documents.any { it.ocrStatus == OcrStatus.PENDING || it.ocrStatus == OcrStatus.PROCESSING }
        if (isProcessingAny) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = stringResource(R.string.ocr_search_hint),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentDocumentCard(
    document: DocumentUiModel,
    onClick: () -> Unit,
    onShareClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(if (isPressed) 0.96f else 1f, label = "scale")

    Card(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick
            ),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ThumbnailBox(thumbnailUri = document.thumbnailUri, width = 96.dp, height = 128.dp)
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = document.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.padding(vertical = 4.dp)
                ) {
                    Text(
                        text = "PDF",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                
                Text(
                    text = "${document.formattedDate} • ${pluralStringResource(R.plurals.page_count, document.pageCount, document.pageCount)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                
                if (document.ocrStatus == OcrStatus.PROCESSING || document.ocrStatus == OcrStatus.PENDING) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(10.dp), strokeWidth = 1.5.dp)
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.ocr_status_processing),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            
            var showMenu by remember { mutableStateOf(false) }
            Box {
                IconButton(onClick = { showMenu = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = null)
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_share)) },
                        onClick = { showMenu = false; onShareClick() },
                        leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_delete)) },
                        onClick = { showMenu = false; onDeleteClick() },
                        leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DocumentCard(
    document: DocumentUiModel,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onShareClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ThumbnailBox(thumbnailUri = document.thumbnailUri, size = 64.dp)
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = document.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${document.formattedDate} • ${pluralStringResource(R.plurals.page_count, document.pageCount, document.pageCount)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (document.ocrStatus == OcrStatus.PROCESSING || document.ocrStatus == OcrStatus.PENDING) {
                        Spacer(Modifier.width(8.dp))
                        CircularProgressIndicator(modifier = Modifier.size(10.dp), strokeWidth = 1.5.dp)
                    }
                }
            }
            IconButton(onClick = onShareClick) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = onDeleteClick) {
                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun ThumbnailBox(
    thumbnailUri: String?, 
    size: androidx.compose.ui.unit.Dp = 64.dp,
    width: androidx.compose.ui.unit.Dp? = null,
    height: androidx.compose.ui.unit.Dp? = null
) {
    Box(
        modifier = Modifier
            .then(if (width != null && height != null) Modifier.size(width, height) else Modifier.size(size))
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        if (thumbnailUri != null) {
            AsyncImage(
                model = thumbnailUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(Icons.Default.Description, contentDescription = null)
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
private fun EmptyContent(onScanClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Default.ImageSearch, contentDescription = null, modifier = Modifier.size(100.dp), tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
        Spacer(Modifier.height(24.dp))
        Text(text = stringResource(R.string.empty_desk_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(text = stringResource(R.string.empty_desk_message), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(32.dp))
        Button(onClick = onScanClick) {
            Icon(Icons.Default.CameraAlt, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.scan_first_document))
        }
    }
}

@Composable
private fun ErrorContent(message: String, onRetryClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(message, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        Button(onClick = onRetryClick) { Text(stringResource(R.string.retry)) }
    }
}

@Composable
private fun SavingOverlay() {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)), contentAlignment = Alignment.Center) {
        Card {
            Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator()
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.saving))
            }
        }
    }
}

@Composable
private fun DeleteConfirmDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delete_confirm_title)) },
        text = { Text(stringResource(R.string.delete_confirm_message)) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
private fun SortDialog(currentOrder: SortOrder, onOrderSelected: (SortOrder) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sort_title)) },
        text = {
            Column {
                SortOption(SortOrder.DATE_DESC, currentOrder, onOrderSelected)
                SortOption(SortOrder.DATE_ASC, currentOrder, onOrderSelected)
                SortOption(SortOrder.NAME_ASC, currentOrder, onOrderSelected)
                SortOption(SortOrder.NAME_DESC, currentOrder, onOrderSelected)
            }
        },
        confirmButton = {}
    )
}

@Composable
private fun SortOption(order: SortOrder, current: SortOrder, onSelected: (SortOrder) -> Unit) {
    val label = when (order) {
        SortOrder.DATE_DESC -> stringResource(R.string.sort_date_desc)
        SortOrder.DATE_ASC -> stringResource(R.string.sort_date_asc)
        SortOrder.NAME_ASC -> stringResource(R.string.sort_name_asc)
        SortOrder.NAME_DESC -> stringResource(R.string.sort_name_desc)
        SortOrder.SIZE_DESC -> stringResource(R.string.sort_page_count)
        SortOrder.PAGE_COUNT_DESC -> stringResource(R.string.sort_page_count)
    }
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onSelected(order) }.padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = order == current, onClick = null)
        Spacer(Modifier.width(8.dp))
        Text(label)
    }
}

@Composable
private fun RenameDialog(defaultName: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(defaultName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename_dialog_title)) },
        text = { OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text(stringResource(R.string.rename_hint)) }, singleLine = true) },
        confirmButton = { TextButton(onClick = { if (text.isNotBlank()) onConfirm(text) }) { Text(stringResource(R.string.confirm)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

