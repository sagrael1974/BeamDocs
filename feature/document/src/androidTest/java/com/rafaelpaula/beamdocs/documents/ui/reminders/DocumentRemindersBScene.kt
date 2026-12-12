package com.rafaelpaula.beamdocs.documents.ui.reminders

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.Locales
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsViewModel
import com.rafaelpaula.beamdocs.documents.ui.list.FakeDocumentRemindersRepository
import com.rafaelpaula.beamdocs.documents.ui.list.FakeDocumentsRepository
import com.rafaelpaula.beamdocs.documents.ui.list.FakeFoldersRepository
import com.rafaelpaula.beamdocs.documents.ui.list.StartReturnRule
import com.rafaelpaula.beamdocs.documents.ui.list.createDocumentsViewModel
import com.rafaelpaula.beamdocs.documents.ui.list.viewModelTestDocument
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import java.time.LocalDate
import java.util.Locale
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler

/**
 * Terminy as the app hosts it (`terminy-b`): the production `DocumentRemindersRoute` inside
 * `BeamScreenTheme(BeamScreen.Reminders)`, called as `Routes.DUE_DATES` calls it (`hostSnackbar = false`,
 * one shared snackbar host standing for the shell's), over the real [DocumentsViewModel] and the
 * in-memory fakes. Locale, font scale, mode and width come from the composition, never from the
 * emulator. Synthetic documents and folders only; nothing is logged.
 */
internal class DocumentRemindersBScene(private val rule: StartReturnRule) {
    val scheduler = TestCoroutineScheduler()
    val snackbar = SnackbarHostState()
    lateinit var repository: FakeDocumentsRepository
        private set
    lateinit var reminders: FakeDocumentRemindersRepository
        private set
    lateinit var viewModel: DocumentsViewModel
        private set

    var mode by mutableStateOf(ThemeMode.LIGHT)
    /** The device locale by default: popups and dialogs read the system locale, not the composition override. */
    var localeTag by mutableStateOf("en-US")
    var fontScale by mutableFloatStateOf(1f)

    /** The scene's width in dp; null fills the window. */
    var widthDp by mutableStateOf<Int?>(null)

    /** Every snackbar message the shared host showed, in order, however briefly. */
    val shown = mutableListOf<String>()
    val opened = mutableListOf<Pair<Long, String?>>()
    val edited = mutableListOf<Pair<Long, String?>>()
    var browseClicks = 0
        private set

    /** The B section style's family as the composition under the wrapper reads it. */
    var sectionFamily: FontFamily? = null
        private set

    /** The role `BeamDropdownMenu` and `BeamDialogFrame` read for their container, as read around the route. */
    var floating: Color = Color.Unspecified
        private set

    fun show(
        items: List<DocumentItem>,
        folders: List<FolderItem> = emptyList(),
        saved: List<DocumentReminder> = emptyList(),
        librarySource: Flow<List<DocumentItem>>? = null
    ) {
        repository = FakeDocumentsRepository(items).also { it.librarySource = librarySource }
        reminders = FakeDocumentRemindersRepository(saved)
        rule.runOnUiThread {
            viewModel = createDocumentsViewModel(
                dispatcher = StandardTestDispatcher(scheduler),
                repository = repository,
                remindersRepository = reminders,
                foldersRepository = FakeFoldersRepository(MutableStateFlow(folders))
            )
        }
        rule.setContent { Host() }
        settle()
    }

    @Composable
    private fun Host() {
        DeviceConfigurationOverride(DeviceConfigurationOverride.Locales(LocaleList(localeTag))) {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(fontScale)) {
                ScannerAppTheme(themeMode = mode) {
                    val size = widthDp?.let { Modifier.size(width = it.dp, height = SCENE_HEIGHT) } ?: Modifier.fillMaxSize()
                    Box(modifier = size) {
                        BeamScreenTheme(BeamScreen.Reminders) {
                            val section = BeamType.sectionHeader
                            val raised = BeamSurface.surfaceFloating
                            SideEffect {
                                sectionFamily = section.fontFamily
                                floating = raised
                            }
                            com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentRemindersRoute(
                                snackbarHostState = snackbar,
                                hostSnackbar = false,
                                onNavigateToDetail = { id, thumbnail -> opened += id to thumbnail },
                                onNavigateToDocumentReminder = { id, thumbnail -> edited += id to thumbnail },
                                onNavigateToDocumentList = { browseClicks += 1 },
                                viewModel = viewModel
                            )
                        }
                        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
                        LaunchedEffect(snackbar) {
                            snapshotFlow { snackbar.currentSnackbarData?.visuals?.message }
                                .filterNotNull()
                                .collect { shown += it }
                        }
                    }
                }
            }
        }
    }

    fun tearDown() {
        if (::viewModel.isInitialized) rule.runOnUiThread { viewModel.viewModelScope.cancel() }
    }

    /** Runs the streams' held work and lets the main thread deliver it, a few rounds deep. */
    fun settle() {
        repeat(SETTLE_ROUNDS) {
            scheduler.advanceTimeBy(SETTLE_STEP_MILLIS)
            scheduler.runCurrent()
            rule.waitForIdle()
        }
    }

    fun update(block: () -> Unit) {
        rule.runOnIdle(block)
        settle()
    }

    /** Strings of the scene's own locale, which the activity's resources do not follow. */
    fun string(id: Int, vararg args: Any): String {
        val configuration = Configuration(rule.activity.resources.configuration)
            .apply { setLocale(Locale.forLanguageTag(localeTag)) }
        return rule.activity.createConfigurationContext(configuration).resources.getString(id, *args)
    }

    companion object {
        val SCENE_HEIGHT = 892.dp
        private const val SETTLE_ROUNDS = 4
        private const val SETTLE_STEP_MILLIS = 400L

        /** The board's synthetic folders. */
        val BOARD_FOLDERS = listOf(
            FolderItem(1L, "Finanse", 1L), FolderItem(2L, "Zdrowie", 2L), FolderItem(3L, "Auto", 3L),
            FolderItem(4L, "Dom", 4L), FolderItem(5L, "Gwarancje", 5L)
        )

        fun document(id: Long, title: String, folderId: Long?, ocr: OcrStatus = OcrStatus.DONE): DocumentItem =
            viewModelTestDocument(id = id, thumbnailRef = null, folderId = folderId)
                .copy(fileName = "$title.pdf", ocrStatus = ocr)

        /** A committed reminder due [offsetDays] from today, its saved title a snapshot different from the name. */
        fun reminder(documentId: Long, offsetDays: Long): DocumentReminder = DocumentReminder(
            reminderId = "reminder-$documentId",
            documentId = documentId,
            title = "Snapshot $documentId",
            dueDate = LocalDate.now().plusDays(offsetDays).toString(),
            reminderOption = DocumentReminderOption.NONE,
            source = DocumentReminderSource.MANUAL,
            createdAt = documentId,
            updatedAt = documentId
        )

        /** The board's content: 1 overdue, 3 upcoming, 1 later, in the folders Finanse, Zdrowie, Auto, Dom, Gwarancje. */
        fun boardItems(): List<DocumentItem> = listOf(
            document(1L, "Faktura za prad", 1L), document(2L, "Wizyta kontrolna", 2L),
            document(3L, "Przeglad techniczny", 3L), document(4L, "Umowa najmu", 4L),
            document(5L, "Karta gwarancyjna", 5L)
        )

        fun boardReminders(): List<DocumentReminder> =
            listOf(reminder(1L, -1), reminder(2L, 1), reminder(3L, 3), reminder(4L, 5), reminder(5L, 30))
    }
}
