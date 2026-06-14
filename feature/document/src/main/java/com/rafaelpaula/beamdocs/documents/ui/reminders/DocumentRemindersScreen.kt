package com.rafaelpaula.beamdocs.documents.ui.reminders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamTopLevelHeader
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsAction
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsEvent
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsUiState
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsViewModel
import kotlinx.coroutines.flow.collectLatest

@Composable
fun DocumentRemindersRoute(
    showBackButton: Boolean = true,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    hostSnackbar: Boolean = true,
    onNavigateBack: () -> Unit,
    onNavigateToDetail: (Long) -> Unit,
    viewModel: DocumentsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            when (event) {
                DocumentsEvent.ReminderDeleted ->
                    snackbarHostState.showSnackbar(
                        message = context.getString(R.string.reminder_deleted)
                    )
                is DocumentsEvent.Error ->
                    snackbarHostState.showSnackbar(
                        message = context.getString(event.messageRes)
                    )
                else -> Unit
            }
        }
    }

    DocumentRemindersScreen(
        uiState = uiState,
        showBackButton = showBackButton,
        snackbarHostState = snackbarHostState,
        hostSnackbar = hostSnackbar,
        onBack = onNavigateBack,
        onReminderClick = { onNavigateToDetail(it.documentId) },
        onDeleteReminder = { viewModel.onAction(DocumentsAction.DeleteReminder(it.reminderId)) }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DocumentRemindersScreen(
    uiState: DocumentsUiState,
    showBackButton: Boolean,
    snackbarHostState: SnackbarHostState,
    hostSnackbar: Boolean,
    onBack: () -> Unit,
    onReminderClick: (DocumentReminderUiModel) -> Unit,
    onDeleteReminder: (DocumentReminderUiModel) -> Unit
) {
    var reminderToDelete by remember { mutableStateOf<DocumentReminderUiModel?>(null) }

    Scaffold(
        topBar = {
            if (showBackButton) {
                TopAppBar(
                    title = { Text(stringResource(R.string.reminders_screen_title)) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.back)
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            }
        },
        snackbarHost = {
            if (hostSnackbar) {
                SnackbarHost(snackbarHostState)
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        when (uiState) {
            DocumentsUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            is DocumentsUiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(BeamUi.space32),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(uiState.messageRes),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            DocumentsUiState.Empty -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(BeamUi.space16),
                    verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
                ) {
                    if (!showBackButton) {
                        item {
                            BeamTopLevelHeader(
                                title = stringResource(R.string.reminders_screen_title),
                                summary = null
                            )
                        }
                    }
                    item {
                        EmptyReminderList()
                    }
                }
            }
            is DocumentsUiState.Success -> {
                val groups = groupedReminders(uiState.allReminders)
                if (groups.isEmpty()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding),
                        contentPadding = PaddingValues(BeamUi.space16),
                        verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
                    ) {
                        if (!showBackButton) {
                            item {
                                BeamTopLevelHeader(
                                    title = stringResource(R.string.reminders_screen_title),
                                    summary = null
                                )
                            }
                        }
                        item {
                            EmptyReminderList()
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding),
                        contentPadding = PaddingValues(BeamUi.space16),
                        verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
                    ) {
                        if (!showBackButton) {
                            item {
                                BeamTopLevelHeader(
                                    title = stringResource(R.string.reminders_screen_title),
                                    summary = null
                                )
                            }
                        }
                        groups.forEach { group ->
                            item(key = group.group.name) {
                                ReminderGroupSection(
                                    group = group,
                                    onReminderClick = onReminderClick,
                                    onDeleteClick = { reminderToDelete = it }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    reminderToDelete?.let { reminder ->
        AlertDialog(
            onDismissRequest = { reminderToDelete = null },
            title = { Text(stringResource(R.string.reminder_delete_title)) },
            text = { Text(stringResource(R.string.reminder_delete_body, reminder.title)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteReminder(reminder)
                        reminderToDelete = null
                    }
                ) {
                    Text(
                        text = stringResource(R.string.reminder_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { reminderToDelete = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun ReminderGroupSection(
    group: ReminderGroupUiModel,
    onReminderClick: (DocumentReminderUiModel) -> Unit,
    onDeleteClick: (DocumentReminderUiModel) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
    ) {
        Text(
            text = stringResource(group.group.titleRes),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = BeamUi.space4)
        )
        group.reminders.forEach { reminder ->
            ReminderListRow(
                reminder = reminder,
                onClick = { onReminderClick(reminder) },
                showDelete = true,
                onDeleteClick = { onDeleteClick(reminder) }
            )
        }
    }
}

@Composable
private fun EmptyReminderList(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(BeamUi.space32),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = stringResource(R.string.reminders_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
