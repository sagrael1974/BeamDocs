package com.rafaelpaula.beamdocs.documents.ui.list

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.scanner.ui.ScanUiState
import com.rafaelpaula.beamdocs.scanner.ui.ScanViewModel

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

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (isPro) {
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                                shape = RoundedCornerShape(4.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                            ) {
                                Text(
                                    text = "PRO",
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { onAction(DocumentsAction.SettingsClick) }) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = stringResource(R.string.settings),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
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
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.size(72.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = null,
                        modifier = Modifier.size(32.dp)
                    )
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
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Integrated Search Bar
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { onAction(DocumentsAction.SearchQueryChanged(it)) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                placeholder = { Text(stringResource(R.string.search_documents_pro)) },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                                shape = RoundedCornerShape(16.dp),
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent
                                ),
                                singleLine = true
                            )

                            // Folders Section (Preview)
                            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(R.string.folders),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    IconButton(onClick = { /* New Folder Logic */ }) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    item { 
                                        FilterChip(
                                            selected = true, 
                                            onClick = {}, 
                                            label = { Text(stringResource(R.string.all_documents)) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                                                selectedLabelColor = MaterialTheme.colorScheme.primary
                                            ),
                                            border = FilterChipDefaults.filterChipBorder(
                                                enabled = true,
                                                selected = true,
                                                selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                            )
                                        ) 
                                    }
                                    item { FilterChip(selected = false, onClick = {}, label = { Text("Rechnungen") }, enabled = false) }
                                    item { FilterChip(selected = false, onClick = {}, label = { Text("Verträge") }, enabled = false) }
                                    item { FilterChip(selected = false, onClick = {}, label = { Text("Steuer") }, enabled = false) }
                                }
                            }

                            DocumentsList(
                                documents = state.documents,
                                isPro = isPro,
                                onAction = onAction,
                                onSortClick = { showSortDialog = true }
                            )

                            if (state.documents.size <= 2) {
                                Text(
                                    text = "Scanne weitere Dokumente oder erstelle Ordner.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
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
    isPro: Boolean,
    onAction: (DocumentsAction) -> Unit,
    onSortClick: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 140.dp, top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Document List Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.documents_header),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                IconButton(onClick = onSortClick) {
                    Icon(
                        imageVector = Icons.Default.FilterList,
                        contentDescription = stringResource(R.string.sort_title),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        items(documents, key = { it.id }) { doc ->
            DocumentCard(
                document = doc,
                onClick = { onAction(DocumentsAction.DocumentClick(doc.id)) },
                onDeleteClick = { onAction(DocumentsAction.DeleteClick(doc.id)) },
                onShareClick = { onAction(DocumentsAction.ShareClick(doc)) },
                modifier = Modifier.padding(horizontal = 16.dp).animateItem()
            )
        }
        
        // Search Hint (subtle)
        val isProcessingAny = documents.any { it.ocrStatus == OcrStatus.PENDING || it.ocrStatus == OcrStatus.PROCESSING }
        if (isProcessingAny) {
            item {
                Text(
                    text = stringResource(R.string.ocr_search_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                    textAlign = TextAlign.Center
                )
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
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f)),
        border = androidx.compose.foundation.BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.1f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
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
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface
                )
                
                Text(
                    text = "${document.formattedDate} • ${pluralStringResource(R.plurals.page_count, document.pageCount, document.pageCount)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Defensive Folder Chip
                document.folderName?.let { folder ->
                    Spacer(Modifier.height(4.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = folder,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // OCR Status Badge
                val (badgeColor, badgeText, badgeIcon, isAnimated) = when (document.ocrStatus) {
                    OcrStatus.PENDING, OcrStatus.PROCESSING -> {
                        val text = if (document.ocrStatus == OcrStatus.PENDING) 
                            stringResource(R.string.ocr_status_pending) 
                        else 
                            stringResource(R.string.ocr_status_running)
                        
                        listOf(
                            MaterialTheme.colorScheme.primary,
                            text,
                            Icons.Default.Sync,
                            true
                        )
                    }
                    OcrStatus.DONE -> listOf(
                        Color(0xFF2E7D32), // Dark Green
                        stringResource(R.string.ocr_status_done),
                        Icons.Default.CheckCircle,
                        false
                    )
                    OcrStatus.FAILED -> listOf(
                        MaterialTheme.colorScheme.error,
                        stringResource(R.string.ocr_status_failed_short),
                        Icons.Default.Error,
                        false
                    )
                    else -> listOf(null, null, null, false)
                }

                if (badgeColor != null && badgeText != null && badgeIcon != null) {
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        color = (badgeColor as Color).copy(alpha = 0.08f),
                        shape = RoundedCornerShape(4.dp),
                        border = androidx.compose.foundation.BorderStroke(0.5.dp, (badgeColor as Color).copy(alpha = 0.1f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            if (isAnimated as Boolean) {
                                val infiniteTransition = rememberInfiniteTransition(label = "ocr_sync")
                                val rotation by infiniteTransition.animateFloat(
                                    initialValue = 0f,
                                    targetValue = 360f,
                                    animationSpec = infiniteRepeatable(
                                        animation = tween(1500, easing = LinearEasing),
                                        repeatMode = RepeatMode.Restart
                                    ),
                                    label = "ocr_rotation"
                                )
                                Icon(
                                    imageVector = badgeIcon as androidx.compose.ui.graphics.vector.ImageVector,
                                    contentDescription = null,
                                    modifier = Modifier.size(10.dp).graphicsLayer { rotationZ = rotation },
                                    tint = badgeColor as Color
                                )
                            } else {
                                Icon(
                                    imageVector = badgeIcon as androidx.compose.ui.graphics.vector.ImageVector,
                                    contentDescription = null,
                                    modifier = Modifier.size(10.dp),
                                    tint = badgeColor as Color
                                )
                            }
                            
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = badgeText as String,
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 9.sp,
                                color = badgeColor as Color,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
            
            var showMenu by remember { mutableStateOf(false) }
            Box {
                IconButton(onClick = { showMenu = true }) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
private fun ThumbnailBox(
    thumbnailUri: String?, 
    size: androidx.compose.ui.unit.Dp = 64.dp,
    width: androidx.compose.ui.unit.Dp? = null,
    height: androidx.compose.ui.unit.Dp? = null
) {
    Box(
        modifier = Modifier
            .then(if (width != null && height != null) Modifier.size(width, height) else Modifier.size(size))
            .clip(RoundedCornerShape(8.dp))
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
            Icon(Icons.Default.Description, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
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
        SortOrder.PAGE_COUNT_DESC -> stringResource(R.plurals.page_count, 99) // Placeholder logic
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
