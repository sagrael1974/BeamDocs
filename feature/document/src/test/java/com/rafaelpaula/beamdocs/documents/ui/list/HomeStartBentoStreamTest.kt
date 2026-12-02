package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.LatestScanSummary
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_RESTORE
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/**
 * AC2 of step 2 slice 2.2: Start's bento reads whole-library facts, never the six-document preview,
 * and Start stays loading until those reads arrive; a failure of either is the screen's error.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeStartBentoStreamTest {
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
    fun `scan and unfiled document outside the preview and the top ten still fill the bento`() = runTest(dispatcher) {
        // Newest first, as the recent query returns them; only the oldest is a scan and unfiled.
        val documents = (15L downTo 2L).map { doc(it, SOURCE_TYPE_IMPORT, folderId = 7L) } +
            doc(1L, SOURCE_TYPE_SCAN, folderId = null)
        val state = homeSuccess(FakeDocumentsRepository(documents))

        assertEquals((15L downTo 10L).toList(), state.documents.map { it.id })
        assertEquals(1L, state.homeLatestScan?.document?.id)
        assertEquals(1, state.homeViewCounts.unfiled)
        assertEquals(15, state.homeViewCounts.all)
    }

    @Test
    fun `a restored v4 scan counts as the latest scan, a restored import and a restore row do not`() = runTest(dispatcher) {
        val documents = listOf(
            doc(30L, SOURCE_TYPE_RESTORE),
            doc(20L, SOURCE_TYPE_IMPORT),
            doc(10L, SOURCE_TYPE_SCAN)
        )
        val state = homeSuccess(FakeDocumentsRepository(documents))

        assertEquals(10L, state.homeLatestScan?.document?.id)
    }

    @Test
    fun `only imports and restore rows leave no latest scan and every document filed`() = runTest(dispatcher) {
        val documents = listOf(doc(2L, SOURCE_TYPE_IMPORT, folderId = 3L), doc(1L, SOURCE_TYPE_RESTORE, folderId = 3L))
        val state = homeSuccess(FakeDocumentsRepository(documents))

        assertNull(state.homeLatestScan)
        assertEquals(0, state.homeViewCounts.unfiled)
        assertNull(state.reminderSummary)
    }

    @Test
    fun `start stays loading until the latest scan has been read`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(listOf(doc(1L, SOURCE_TYPE_SCAN)))
        val latestScan = MutableSharedFlow<LatestScanSummary?>()
        repository.latestScanSource = latestScan
        val viewModel = endWithTest(createDocumentsViewModel(dispatcher = dispatcher, repository = repository))
        backgroundScope.launch { viewModel.homeUiState.collect {} }
        runCurrent()

        assertEquals(DocumentsUiState.Loading, viewModel.homeUiState.value)

        latestScan.emit(null)
        runCurrent()

        assertEquals(DocumentsResultIdentity.HomePreview, (viewModel.homeUiState.value as DocumentsUiState.Success).identity)
    }

    @Test
    fun `a failed unfiled count is the error state and retry reads again`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(listOf(doc(1L, SOURCE_TYPE_SCAN)))
        repository.unfiledCountSource = flow { throw IllegalStateException("read failed") }
        val viewModel = endWithTest(createDocumentsViewModel(dispatcher = dispatcher, repository = repository))
        backgroundScope.launch { viewModel.homeUiState.collect {} }
        viewModel.homeUiState.filterIsInstance<DocumentsUiState.Error>().first()

        repository.unfiledCountSource = null
        viewModel.onAction(DocumentsAction.RetryClick)
        val state = viewModel.homeUiState.filterIsInstance<DocumentsUiState.Success>().first()

        assertEquals(1, state.homeViewCounts.unfiled)
    }

    @Test
    fun `a failed latest scan read is the error state`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(listOf(doc(1L, SOURCE_TYPE_SCAN)))
        repository.latestScanSource = flow { throw IllegalStateException("read failed") }
        val viewModel = endWithTest(createDocumentsViewModel(dispatcher = dispatcher, repository = repository))

        val state = viewModel.homeUiState.filterIsInstance<DocumentsUiState.Error>().first()

        assertEquals(com.rafaelpaula.beamdocs.core.ui.R.string.error_load_failed, state.messageRes)
    }

    private suspend fun kotlinx.coroutines.test.TestScope.homeSuccess(
        repository: FakeDocumentsRepository
    ): DocumentsUiState.Success {
        val viewModel = endWithTest(createDocumentsViewModel(dispatcher = dispatcher, repository = repository))
        backgroundScope.launch { viewModel.homeUiState.collect {} }
        return viewModel.homeUiState.filterIsInstance<DocumentsUiState.Success>().first()
    }

    private fun doc(id: Long, sourceType: String, folderId: Long? = null): DocumentItem =
        viewModelTestDocument(id = id, thumbnailRef = null, folderId = folderId).copy(sourceType = sourceType)
}
