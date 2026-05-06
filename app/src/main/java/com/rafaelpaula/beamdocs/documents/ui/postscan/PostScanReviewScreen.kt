package com.rafaelpaula.beamdocs.documents.ui.postscan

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
import androidx.compose.material.icons.filled.Description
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailAction
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailEvent
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailViewModel
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun PostScanReviewRoute(
    documentId: Long,
    onNavigateBack: () -> Unit,
    onNavigateToDocuments: () -> Unit,
    onNavigateToPaywall: (String) -> Unit,
    viewModel: DocumentDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isPro by viewModel.isPro.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val scanCount by viewModel.scanCount.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(documentId) {
        viewModel.loadDocument(documentId)
    }

    LaunchedEffect(uiState) {
        val doc = (uiState as? DocumentDetailUiState.Success)?.document ?: return@LaunchedEffect
        if (doc.ocrStatus != OcrStatus.DONE && doc.ocrStatus != OcrStatus.FAILED) {
            delay(1500)
            viewModel.loadDocument(documentId)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is DocumentDetailEvent.NavigateBack -> onNavigateBack()
                is DocumentDetailEvent.PostScanReviewSaved,
                is DocumentDetailEvent.SmartSuggestionApplied -> {
                    if (!isPro && scanCount == 3) {
                        onNavigateToPaywall("third_scan_completed")
                    } else {
                        onNavigateToDocuments()
                    }
                }
                is DocumentDetailEvent.ShowError -> snackbarHostState.showSnackbar(event.message)
                else -> Unit
            }
        }
    }

    PostScanReviewScreen(
        uiState = uiState,
        isPro = isPro,
        folders = folders,
        snackbarHostState = snackbarHostState,
        onBack = { viewModel.onAction(DocumentDetailAction.BackClick) },
        onRetryOcr = { viewModel.onAction(DocumentDetailAction.RetryOcr) },
        onSave = { name, folderId ->
            viewModel.onAction(DocumentDetailAction.SavePostScanReview(name, folderId))
        },
        onApplySmartSuggestion = { name, category, folderName ->
            viewModel.onAction(DocumentDetailAction.ApplySmartSuggestion(name, category, folderName))
        },
        onIgnoreSmartSuggestion = {
            viewModel.onAction(DocumentDetailAction.IgnoreSmartSuggestion)
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PostScanReviewScreen(
    uiState: DocumentDetailUiState,
    isPro: Boolean,
    folders: List<FolderItem>,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onRetryOcr: () -> Unit,
    onSave: (String, Long?) -> Unit,
    onApplySmartSuggestion: (String, String?, String?) -> Unit,
    onIgnoreSmartSuggestion: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.post_scan_review_title)) },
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
                    folders = folders,
                    onRetryOcr = onRetryOcr,
                    onSave = onSave,
                    onApplySmartSuggestion = onApplySmartSuggestion,
                    onIgnoreSmartSuggestion = onIgnoreSmartSuggestion
                )
            }
        }
    }
}

@Composable
private fun PostScanReviewContent(
    document: DocumentDetailUiModel,
    isPro: Boolean,
    folders: List<FolderItem>,
    onRetryOcr: () -> Unit,
    onSave: (String, Long?) -> Unit,
    onApplySmartSuggestion: (String, String?, String?) -> Unit,
    onIgnoreSmartSuggestion: () -> Unit
) {
    var name by remember(document.id, document.displayName) { mutableStateOf(document.displayName) }
    var selectedFolderId by remember(document.id, document.folderId) { mutableStateOf(document.folderId) }
    val proposedFolderName = document.preferredFolderName
        ?: document.category?.let { categoryFolderName(it) }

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
            onSelected = { selectedFolderId = it }
        )

        if (isPro) {
            when {
                document.ocrStatus != OcrStatus.DONE && document.ocrStatus != OcrStatus.FAILED ->
                    SmartSuggestionLoadingCard()
                document.ocrStatus == OcrStatus.FAILED ->
                    SmartSuggestionFailedCard(onRetry = onRetryOcr, onIgnore = onIgnoreSmartSuggestion)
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
        }

        Button(
            onClick = { onSave(name, selectedFolderId) },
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
    onSelected: (Long?) -> Unit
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
        }
    }
}

@Composable
private fun OcrStatusPill(status: OcrStatus) {
    val (icon, color, labelRes) = when (status) {
        OcrStatus.NONE -> Triple(Icons.Default.HourglassEmpty, MaterialTheme.colorScheme.outline, R.string.ocr_status_none)
        OcrStatus.PENDING -> Triple(Icons.Default.HourglassEmpty, MaterialTheme.colorScheme.primary, R.string.ocr_status_pending)
        OcrStatus.PROCESSING -> Triple(Icons.Default.Sync, MaterialTheme.colorScheme.primary, R.string.ocr_status_processing)
        OcrStatus.DONE -> Triple(Icons.Default.CheckCircle, Color(0xFF4CAF50), R.string.ocr_status_done)
        OcrStatus.FAILED -> Triple(Icons.Default.Error, MaterialTheme.colorScheme.error, R.string.ocr_status_failed)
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
            Text(
                text = stringResource(R.string.smart_failed_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.error
            )
            Text(
                text = stringResource(R.string.smart_failed_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onRetry, shape = RoundedCornerShape(10.dp)) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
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
