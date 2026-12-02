package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.lifecycle.viewModelScope
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/**
 * App Flow, Start / Home Route, "Return to Start": a change saved while Start was away is in the
 * preview when Start comes back, once its reads finished - on the first value, without loading and
 * without the content from before the change.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomePreviewReturnTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `a document deleted while Start was away is gone on return`() = runTest(dispatcher) {
        AWAY_MILLIS.forEach { away ->
            val repository = FakeDocumentsRepository(listOf(scan(3L), import(2L), import(1L)))
            val returned = returnAfterChange(repository, away) { repository.delete(2L) }

            assertEquals(listOf(3L, 1L), returned.documents.map { it.id })
            assertEquals(2, returned.homeViewCounts.all)
        }
    }

    @Test
    fun `the latest scan deleted while Start was away is no longer the latest scan`() = runTest(dispatcher) {
        AWAY_MILLIS.forEach { away ->
            val repository = FakeDocumentsRepository(listOf(scan(2L), import(1L)))
            val returned = returnAfterChange(repository, away, expectLatestScan = true) { repository.delete(2L) }

            assertNull(returned.homeLatestScan)
            assertEquals(listOf(1L), returned.documents.map { it.id })
        }
    }

    @Test
    fun `a document moved out of unfiled while Start was away leaves the unfiled count`() = runTest(dispatcher) {
        AWAY_MILLIS.forEach { away ->
            val repository = FakeDocumentsRepository(listOf(import(2L, folderId = 7L), import(1L)))
            val returned = returnAfterChange(repository, away) {
                repository.moveDocumentsToFolder(listOf(1L), 7L)
            }

            assertEquals(0, returned.homeViewCounts.unfiled)
        }
    }

    @Test
    fun `cards and a count that arrives later are consistent on return`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(listOf(import(2L, folderId = 7L), import(1L)))
        val unfiled = MutableStateFlow(1)
        repository.unfiledCountSource = unfiled
        val returned = returnAfterChange(repository, awayMillis = 6_000) {
            repository.moveDocumentsToFolder(listOf(1L), 7L)
            runCurrent()
            // The cards are mapped; the count read is still behind them.
            unfiled.value = 0
        }

        assertEquals(listOf(7L, 7L), returned.documents.map { it.folderId })
        assertEquals(0, returned.homeViewCounts.unfiled)
    }

    @Test
    fun `a reminder deleted while Start was away leaves no reminder summary`() = runTest(dispatcher) {
        AWAY_MILLIS.forEach { away ->
            val repository = FakeDocumentsRepository(listOf(import(1L)))
            val reminders = FakeDocumentRemindersRepository(listOf(reminder(documentId = 1L)))
            val returned = returnAfterChange(repository, away, reminders, expectReminder = true) {
                reminders.reminders.value = emptyList()
            }

            assertNull(returned.reminderSummary)
        }
    }

    @Test
    fun `a document committed while Start was away is the first card`() = runTest(dispatcher) {
        AWAY_MILLIS.forEach { away ->
            val repository = FakeDocumentsRepository(listOf(import(1L))).apply { recentByDateAdded = true }
            val returned = returnAfterChange(repository, away) {
                repository.documents.value = repository.documents.value + import(2L).copy(isPending = true)
                runCurrent()
                // A pending document is neither a card nor counted.
                val pending = viewModelUnderTest.homeUiState.value as DocumentsUiState.Success
                assertEquals(listOf(1L), pending.documents.map { it.id })
                assertEquals(1, pending.homeViewCounts.all)
                repository.documents.value = repository.documents.value.map { it.copy(isPending = false) }
            }

            assertEquals(listOf(2L, 1L), returned.documents.map { it.id })
            assertEquals(2, returned.homeViewCounts.all)
        }
    }

    @Test
    fun `deleting the last document while Start was away returns to the empty Start`() = runTest(dispatcher) {
        AWAY_MILLIS.forEach { away ->
            val repository = FakeDocumentsRepository(listOf(import(1L)))
            val viewModel = endWithTest(createDocumentsViewModel(dispatcher = dispatcher, repository = repository))
            leaveStartAfterResult(viewModel)
            advanceTimeBy(away)
            runCurrent()

            repository.delete(1L)
            runCurrent()

            val empty = DocumentsUiState.Empty(DocumentsResultIdentity.HomePreview)
            assertEquals(empty, viewModel.homeUiState.value)
            assertEquals(empty, viewModel.homeUiState.first())
        }
    }

    @Test
    fun `nothing reads the preview before Start first collects it`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(listOf(import(1L)))
        val viewModel = endWithTest(createDocumentsViewModel(dispatcher = dispatcher, repository = repository))
        viewModel.prewarmFullLibraryState()
        runCurrent()

        assertEquals(emptyList<Int>(), repository.recentDocumentLimits)
        assertEquals(DocumentsUiState.Loading, viewModel.homeUiState.value)
    }

    @Test
    fun `a short and a long absence keep the one subscription of the preview sources`() = runTest(dispatcher) {
        (listOf(1_000L) + AWAY_MILLIS).forEach { away ->
            val repository = FakeDocumentsRepository(listOf(import(2L), import(1L)))
            val viewModel = endWithTest(createDocumentsViewModel(dispatcher = dispatcher, repository = repository))
            leaveStartAfterResult(viewModel)
            advanceTimeBy(away)
            runCurrent()

            val first = viewModel.homeUiState.first() as DocumentsUiState.Success
            val start = backgroundScope.launch { viewModel.homeUiState.collect {} }
            runCurrent()

            assertEquals(listOf(2L, 1L), first.documents.map { it.id })
            assertEquals(listOf(HOME_RECENT_PREVIEW_LIMIT, RECENT_LIMIT), repository.recentDocumentLimits)
            start.cancel()
        }
    }

    @Test
    fun `a cleared view model reads nothing more`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(listOf(import(2L), import(1L)))
        val viewModel = endWithTest(createDocumentsViewModel(dispatcher = dispatcher, repository = repository))
        val shown = leaveStartAfterResult(viewModel)

        viewModel.viewModelScope.cancel()
        runCurrent()
        repository.delete(2L)
        advanceTimeBy(DAY_MILLIS)
        runCurrent()

        assertEquals(shown, viewModel.homeUiState.value)
        assertEquals(listOf(HOME_RECENT_PREVIEW_LIMIT, RECENT_LIMIT), repository.recentDocumentLimits)
    }

    private lateinit var viewModelUnderTest: DocumentsViewModel

    /**
     * One ViewModel per call: Start shows the preview, leaves, stays away [awayMillis], [change]
     * is saved and read with no collector, and Start comes back. Returns Start's first value, after
     * checking it is the value the state already held.
     */
    private suspend fun TestScope.returnAfterChange(
        repository: FakeDocumentsRepository,
        awayMillis: Long,
        reminders: FakeDocumentRemindersRepository = FakeDocumentRemindersRepository(),
        expectLatestScan: Boolean = false,
        expectReminder: Boolean = false,
        change: suspend TestScope.() -> Unit
    ): DocumentsUiState.Success {
        val viewModel = endWithTest(
            createDocumentsViewModel(dispatcher = dispatcher, repository = repository, remindersRepository = reminders)
        )
        viewModelUnderTest = viewModel
        val shown = leaveStartAfterResult(viewModel) as DocumentsUiState.Success
        if (expectLatestScan) assertNotNull(shown.homeLatestScan)
        if (expectReminder) assertNotNull(shown.reminderSummary)
        advanceTimeBy(awayMillis)
        runCurrent()

        change()
        runCurrent()

        val held = viewModel.homeUiState.value
        val first = viewModel.homeUiState.first()
        assertEquals(held, first)
        return first as DocumentsUiState.Success
    }

    /** Start collects until the preview has a result, then leaves; returns that result. */
    private fun TestScope.leaveStartAfterResult(viewModel: DocumentsViewModel): DocumentsUiState {
        val start: Job = backgroundScope.launch { viewModel.homeUiState.collect {} }
        runCurrent()
        val shown = viewModel.homeUiState.value
        check(shown !is DocumentsUiState.Loading) { "Start had no result" }
        start.cancel()
        runCurrent()
        return shown
    }

    private fun FakeDocumentsRepository.delete(id: Long) {
        documents.value = documents.value.filterNot { it.id == id }
    }

    private fun scan(id: Long): DocumentItem =
        viewModelTestDocument(id = id, thumbnailRef = null).copy(sourceType = SOURCE_TYPE_SCAN)

    private fun import(id: Long, folderId: Long? = null): DocumentItem =
        viewModelTestDocument(id = id, thumbnailRef = null, folderId = folderId).copy(sourceType = SOURCE_TYPE_IMPORT)

    private fun reminder(documentId: Long): DocumentReminder =
        DocumentReminder(
            reminderId = "reminder-$documentId",
            documentId = documentId,
            title = "Reminder",
            dueDate = LocalDate.now().plusDays(2).toString(),
            reminderOption = DocumentReminderOption.ONE_DAY,
            source = DocumentReminderSource.MANUAL,
            isPending = false,
            createdAt = 1L,
            updatedAt = 1L
        )

    private companion object {
        /** Past the five seconds the preview used to keep reading for, and well past them. */
        val AWAY_MILLIS = listOf(5_001L, 60_000L)
        const val DAY_MILLIS = 24L * 60 * 60 * 1000
    }
}
