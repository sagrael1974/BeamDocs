package com.rafaelpaula.beamdocs.documents.ui.reminders

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamDestructiveConfirmDialog
import com.rafaelpaula.beamdocs.core.ui.components.BeamSnackbarHost
import com.rafaelpaula.beamdocs.core.ui.components.BeamTopLevelHeader
import com.rafaelpaula.beamdocs.core.ui.components.BeamTopLevelHeaderFrame
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.layout.LocalShellListEndPadding
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsAction
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsEvent
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsUiState
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsViewModel
import com.rafaelpaula.beamdocs.documents.ui.list.ThumbnailCallbacks
import com.rafaelpaula.beamdocs.documents.ui.list.components.EmptyStateBlock
import com.rafaelpaula.beamdocs.documents.ui.list.components.EmptyStateTile
import com.rafaelpaula.beamdocs.documents.ui.list.components.EmptyStateTonalAction
import com.rafaelpaula.beamdocs.documents.ui.list.home.dueTileColors
import kotlinx.coroutines.flow.collectLatest

@Composable
fun DocumentRemindersRoute(
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    hostSnackbar: Boolean = true,
    onNavigateToDetail: (Long, String?) -> Unit,
    onNavigateToDocumentReminder: (Long, String?) -> Unit,
    onNavigateToDocumentList: () -> Unit,
    viewModel: DocumentsViewModel = hiltViewModel()
) {
    val resources by rememberUpdatedState(LocalResources.current)
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            when (event) {
                DocumentsEvent.ReminderDeleted ->
                    snackbarHostState.showSnackbar(
                        message = resources.getString(R.string.reminder_deleted)
                    )
                is DocumentsEvent.Error ->
                    snackbarHostState.showSnackbar(
                        message = resources.getString(event.messageRes)
                    )
                else -> Unit
            }
        }
    }

    DocumentRemindersScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        hostSnackbar = hostSnackbar,
        navigation = ReminderScreenNavigation(
            onOpenDocument = onNavigateToDetail,
            onEditReminder = onNavigateToDocumentReminder,
            onBrowseDocuments = onNavigateToDocumentList
        ),
        thumbnails = ThumbnailCallbacks(
            onRequest = viewModel::requestThumbnail,
            onLoadFailed = viewModel::onThumbnailLoadFailed
        ),
        onDeleteReminder = { viewModel.onAction(DocumentsAction.DeleteReminder(it.reminderId)) }
    )
}

@Composable
private fun DocumentRemindersScreen(
    uiState: DocumentsUiState,
    snackbarHostState: SnackbarHostState,
    hostSnackbar: Boolean,
    navigation: ReminderScreenNavigation,
    thumbnails: ThumbnailCallbacks,
    onDeleteReminder: (DocumentReminderUiModel) -> Unit
) {
    var reminderToDelete by remember { mutableStateOf<DocumentReminderUiModel?>(null) }
    val documentsById = (uiState as? DocumentsUiState.Success)
        ?.reminderDocumentsById
        .orEmpty()

    Scaffold(
        // Terminy is a tab root: the shared top-level header, no back arrow.
        topBar = { DueDatesRootTopBar() },
        snackbarHost = {
            if (hostSnackbar) {
                BeamSnackbarHost(snackbarHostState)
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        when (uiState) {
            DocumentsUiState.Loading -> EmptyReminderListContent(
                padding = padding,
                loading = true,
                navigation = navigation
            )
            is DocumentsUiState.Error -> Box(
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
            is DocumentsUiState.Empty -> EmptyReminderListContent(
                padding = padding,
                loading = false,
                navigation = navigation
            )
            is DocumentsUiState.Success -> ReminderGroupsContent(
                groups = groupedReminders(uiState.allReminders),
                documentsById = documentsById,
                padding = padding,
                navigation = navigation,
                thumbnails = thumbnails,
                onDeleteRequested = { reminderToDelete = it }
            )
        }
    }

    reminderToDelete?.let { reminder ->
        BeamDestructiveConfirmDialog(
            title = stringResource(R.string.reminder_delete_title),
            // The stored reminder title is a snapshot of the document name taken when
            // the due date was saved; the card next to this dialog shows the current
            // one, so name the document the user is actually looking at.
            message = stringResource(
                R.string.reminder_delete_body,
                documentsById[reminder.documentId]?.listTitle ?: reminder.title
            ),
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
private fun DueDatesRootTopBar() {
    BeamTopLevelHeaderFrame {
        BeamTopLevelHeader(
            title = stringResource(R.string.reminders_screen_title),
            modifier = Modifier.padding(
                start = BeamUi.space16,
                end = BeamUi.space16
            )
        )
    }
}

@Composable
private fun ReminderGroupsContent(
    groups: List<ReminderGroupUiModel>,
    documentsById: Map<Long, DocumentUiModel>,
    padding: PaddingValues,
    navigation: ReminderScreenNavigation,
    thumbnails: ThumbnailCallbacks,
    onDeleteRequested: (DocumentReminderUiModel) -> Unit
) {
    if (groups.isEmpty()) {
        EmptyReminderListContent(
            padding = padding,
            loading = false,
            navigation = navigation
        )
        return
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding),
        // The shell's Scan floats above the tabs; the last reminder scrolls fully clear of it.
        contentPadding = PaddingValues(
            start = BeamUi.space16,
            top = BeamUi.space16,
            end = BeamUi.space16,
            bottom = LocalShellListEndPadding.current
        ),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
    ) {
        groups.forEach { group ->
            item(key = group.group.name) {
                ReminderGroupSection(
                    group = group,
                    documentsById = documentsById,
                    navigation = navigation,
                    thumbnails = thumbnails,
                    onDeleteRequested = onDeleteRequested
                )
            }
        }
    }
}

@Composable
private fun EmptyReminderListContent(
    padding: PaddingValues,
    loading: Boolean,
    navigation: ReminderScreenNavigation
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding),
        // The shell's Scan floats above the tabs; the last reminder scrolls fully clear of it.
        contentPadding = PaddingValues(
            start = BeamUi.space16,
            top = BeamUi.space16,
            end = BeamUi.space16,
            bottom = LocalShellListEndPadding.current
        ),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
    ) {
        item {
            if (loading) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else {
                EmptyReminderList(onBrowseDocuments = navigation.onBrowseDocuments)
            }
        }
    }
}

/**
 * The group header carries the status and the card's pill carries the date, so
 * the row itself no longer states either - the old flat row said both, on top of
 * the group heading already saying one of them.
 */
@Composable
private fun ReminderGroupSection(
    group: ReminderGroupUiModel,
    documentsById: Map<Long, DocumentUiModel>,
    navigation: ReminderScreenNavigation,
    thumbnails: ThumbnailCallbacks,
    onDeleteRequested: (DocumentReminderUiModel) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        // The B section style; "Po terminie" reads the overdue role, the other groups the plain text role.
        Text(
            text = stringResource(group.group.titleRes),
            modifier = Modifier
                .padding(horizontal = BeamUi.space4)
                .padding(bottom = BeamUi.space12),
            style = BeamType.sectionHeader,
            color = if (group.group == ReminderGroup.OVERDUE) BeamColors.current.overdueContent else BeamColors.current.text
        )
        // A reminder row is cascade-deleted with its document, so a missing entry
        // is not a state the user can reach. The guard is cheap insurance against
        // a partially mapped stream, not a known case.
        group.reminders
            .mapNotNull { reminder -> documentsById[reminder.documentId]?.let { reminder to it } }
            .forEachIndexed { index, (reminder, document) ->
                ReminderDocumentCard(
                    document = document,
                    reminder = reminder,
                    navigation = navigation,
                    thumbnails = thumbnails,
                    onDeleteRequested = onDeleteRequested,
                    showSeparatorAbove = index > 0
                )
            }
    }
}

@Composable
private fun EmptyReminderList(
    onBrowseDocuments: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val (tile, ink) = dueTileColors(palette)
    EmptyStateBlock(
        title = stringResource(R.string.reminders_empty),
        modifier = modifier.padding(BeamUi.space32),
        art = {
            EmptyStateTile(
                icon = BeamIcons.DueDate,
                container = tile,
                content = ink,
                // Start's due-date tile: on the dark ladder the outline separates it from the page.
                outline = if (palette.isDark) BorderStroke(BeamUi.borderThin, palette.borderSoft) else null
            )
        }
    ) {
        EmptyStateTonalAction(
            label = stringResource(R.string.empty_folder_view_all_documents),
            onClick = onBrowseDocuments
        )
    }
}
