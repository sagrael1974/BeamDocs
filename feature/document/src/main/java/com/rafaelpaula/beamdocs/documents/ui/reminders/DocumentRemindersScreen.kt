package com.rafaelpaula.beamdocs.documents.ui.reminders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import com.rafaelpaula.beamdocs.core.ui.components.BeamDestructiveConfirmDialog
import com.rafaelpaula.beamdocs.core.ui.components.BeamSubsectionHeader
import com.rafaelpaula.beamdocs.core.ui.components.BeamTopLevelHeader
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsAction
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsEvent
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsUiState
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsViewModel
import kotlinx.coroutines.flow.collectLatest

@Composable
fun DocumentRemindersRoute(
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    hostSnackbar: Boolean = true,
    onNavigateToDetail: (Long) -> Unit,
    onBack: () -> Unit,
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
        snackbarHostState = snackbarHostState,
        hostSnackbar = hostSnackbar,
        onBack = onBack,
        onReminderClick = { onNavigateToDetail(it.documentId) },
        onDeleteReminder = { viewModel.onAction(DocumentsAction.DeleteReminder(it.reminderId)) }
    )
}

@Composable
private fun DocumentRemindersScreen(
    uiState: DocumentsUiState,
    snackbarHostState: SnackbarHostState,
    hostSnackbar: Boolean,
    onBack: () -> Unit,
    onReminderClick: (DocumentReminderUiModel) -> Unit,
    onDeleteReminder: (DocumentReminderUiModel) -> Unit
) {
    var reminderToDelete by remember { mutableStateOf<DocumentReminderUiModel?>(null) }

    Scaffold(
        snackbarHost = {
            if (hostSnackbar) {
                SnackbarHost(snackbarHostState)
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        when (uiState) {
            DocumentsUiState.Loading -> {
                EmptyReminderListContent(
                    padding = padding,
                    loading = true,
                    onBack = onBack
                )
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
                EmptyReminderListContent(
                    padding = padding,
                    loading = false,
                    onBack = onBack
                )
            }
            is DocumentsUiState.Success -> {
                val groups = groupedReminders(uiState.allReminders)
                if (groups.isEmpty()) {
                    EmptyReminderListContent(
                        padding = padding,
                        loading = false,
                        onBack = onBack
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding),
                        contentPadding = PaddingValues(BeamUi.space16),
                        verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
                    ) {
                        item {
                            RemindersHeader(onBack = onBack)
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
        BeamDestructiveConfirmDialog(
            title = stringResource(R.string.reminder_delete_title),
            message = stringResource(R.string.reminder_delete_body, reminder.title),
            confirmLabel = stringResource(R.string.reminder_delete),
            onConfirm = {
                onDeleteReminder(reminder)
                reminderToDelete = null
            },
            onDismiss = { reminderToDelete = null }
        )
    }
}

@Composable
private fun EmptyReminderListContent(
    padding: PaddingValues,
    loading: Boolean,
    onBack: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding),
        contentPadding = PaddingValues(BeamUi.space16),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
    ) {
        item {
            RemindersHeader(onBack = onBack)
        }
        item {
            if (loading) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else {
                EmptyReminderList()
            }
        }
    }
}

@Composable
private fun RemindersHeader(onBack: () -> Unit) {
    BeamTopLevelHeader(
        title = stringResource(R.string.reminders_screen_title),
        navigationIcon = {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(BeamUi.minTouchTarget)
            ) {
                Icon(
                    imageVector = BeamIcons.Back,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(BeamUi.iconMd)
                )
            }
        }
    )
}

@Composable
private fun ReminderGroupSection(
    group: ReminderGroupUiModel,
    onReminderClick: (DocumentReminderUiModel) -> Unit,
    onDeleteClick: (DocumentReminderUiModel) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        BeamSubsectionHeader(
            title = stringResource(group.group.titleRes),
            modifier = Modifier.padding(horizontal = BeamUi.space4)
        )
        Spacer(Modifier.height(BeamUi.space8))
        group.reminders.forEachIndexed { index, reminder ->
            ReminderListRow(
                reminder = reminder,
                onClick = { onReminderClick(reminder) },
                showDelete = true,
                onDeleteClick = { onDeleteClick(reminder) },
                last = index == group.reminders.lastIndex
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
