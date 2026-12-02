package com.rafaelpaula.beamdocs.documents.ui.list

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * App Flow, "Return to Start", failure: a preview read that failed while Start was away is read once
 * more, by the preview alone, when Start comes back; Start keeps its last result meanwhile, and a
 * read that keeps failing is the error, not a loop.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomePreviewRestartTest {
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
    fun `a failure while Start was away keeps the last result and reads once on return`() = runTest(dispatcher) {
        val failAway = CompletableDeferred<Unit>()
        val releaseRestart = CompletableDeferred<Unit>()
        val reads = scriptedUnfiledCount(
            { emit(1); failAway.await(); throw IllegalStateException("read failed") },
            { releaseRestart.await(); emit(1) }
        )
        val viewModel = viewModelWith(reads)
        val shown = leaveStartAfterResult(viewModel)
        val libraryReads = reads.repository.getDocumentsCallCount

        failAway.complete(Unit)
        runCurrent()
        reads.saveSecondDocument()
        assertEquals(shown, viewModel.homeUiState.value)

        val states = returnToStart(viewModel)
        assertEquals(listOf(shown), states)
        releaseRestart.complete(Unit)
        runCurrent()

        assertEquals(2, reads.subscriptions)
        assertEquals(2, states.size)
        assertEquals(listOf(2L, 1L), (states.last() as DocumentsUiState.Success).documents.map { it.id })
        assertEquals(libraryReads, reads.repository.getDocumentsCallCount)
    }

    @Test
    fun `a read that fails again after the restart is the error and is not read again`() = runTest(dispatcher) {
        val failAway = CompletableDeferred<Unit>()
        val reads = scriptedUnfiledCount(
            { emit(1); failAway.await(); throw IllegalStateException("read failed") },
            { throw IllegalStateException("read failed again") }
        )
        val viewModel = viewModelWith(reads)
        val shown = leaveStartAfterResult(viewModel)
        failAway.complete(Unit)
        runCurrent()
        reads.saveSecondDocument()

        val states = returnToStart(viewModel)
        advanceTimeBy(60_000)
        runCurrent()

        assertEquals(2, reads.subscriptions)
        assertEquals(listOf(shown, DocumentsUiState.Error(com.rafaelpaula.beamdocs.core.ui.R.string.error_load_failed)), states)
    }

    @Test
    fun `leaving Start during the restart cancels it and the next return reads once`() = runTest(dispatcher) {
        val failAway = CompletableDeferred<Unit>()
        val reads = scriptedUnfiledCount(
            { emit(1); failAway.await(); throw IllegalStateException("read failed") },
            { CompletableDeferred<Unit>().await() },
            { emit(1) }
        )
        val viewModel = viewModelWith(reads)
        val shown = leaveStartAfterResult(viewModel)
        failAway.complete(Unit)
        runCurrent()
        reads.saveSecondDocument()

        val firstReturn = backgroundScope.launch { viewModel.homeUiState.collect {} }
        runCurrent()
        assertEquals(2, reads.subscriptions)
        firstReturn.cancel()
        runCurrent()
        assertEquals(shown, viewModel.homeUiState.value)

        val states = returnToStart(viewModel)

        assertEquals(3, reads.subscriptions)
        assertEquals(2, states.size)
        assertEquals(listOf(2L, 1L), (states.last() as DocumentsUiState.Success).documents.map { it.id })
    }

    @Test
    fun `an error seen before leaving is the first value on return and the preview reads again`() =
        runTest(dispatcher) {
            val reads = scriptedUnfiledCount(
                { throw IllegalStateException("read failed") },
                { emit(1) }
            )
            val viewModel = viewModelWith(reads)
            val error = leaveStartAfterResult(viewModel)
            assertTrue(error is DocumentsUiState.Error)

            val states = returnToStart(viewModel)

            assertEquals(2, reads.subscriptions)
            assertEquals(error, states.first())
            assertTrue(states.drop(1).single() is DocumentsUiState.Success)
        }

    @Test
    fun `after a manual retry a failure while away still restarts the preview alone`() = runTest(dispatcher) {
        val failAway = CompletableDeferred<Unit>()
        val reads = scriptedUnfiledCount(
            { throw IllegalStateException("read failed") },
            { emit(1); failAway.await(); throw IllegalStateException("read failed") },
            { emit(1) }
        )
        val viewModel = viewModelWith(reads)
        val start = backgroundScope.launch { viewModel.homeUiState.collect {} }
        runCurrent()
        assertTrue(viewModel.homeUiState.value is DocumentsUiState.Error)
        viewModel.onAction(DocumentsAction.RetryClick)
        runCurrent()
        val retried = viewModel.homeUiState.value
        assertTrue(retried is DocumentsUiState.Success)
        start.cancel()
        runCurrent()
        val libraryReads = reads.repository.getDocumentsCallCount

        failAway.complete(Unit)
        runCurrent()
        reads.saveSecondDocument()
        val states = returnToStart(viewModel)

        assertEquals(3, reads.subscriptions)
        assertEquals(retried, states.first())
        assertEquals(listOf(2L, 1L), (states.drop(1).single() as DocumentsUiState.Success).documents.map { it.id })
        assertEquals(libraryReads, reads.repository.getDocumentsCallCount)
    }

    /** The unfiled count read, one script per subscription; the rest of the preview reads normally. */
    private class ScriptedReads(val repository: FakeDocumentsRepository) {
        var subscriptions = 0

        /** A write while Start is away, after its read failed: only a new read shows it. */
        fun saveSecondDocument() {
            repository.documents.value = listOf(viewModelTestDocument(id = 2L, thumbnailRef = null)) +
                repository.documents.value
        }
    }

    private fun scriptedUnfiledCount(vararg scripts: suspend kotlinx.coroutines.flow.FlowCollector<Int>.() -> Unit): ScriptedReads {
        val reads = ScriptedReads(FakeDocumentsRepository(listOf(viewModelTestDocument(id = 1L, thumbnailRef = null))))
        val source: Flow<Int> = flow {
            val script = scripts[reads.subscriptions]
            reads.subscriptions += 1
            emitAll(flow { script() })
        }
        reads.repository.unfiledCountSource = source
        return reads
    }

    private fun TestScope.viewModelWith(reads: ScriptedReads): DocumentsViewModel =
        endWithTest(createDocumentsViewModel(dispatcher = dispatcher, repository = reads.repository)).also {
            it.prewarmFullLibraryState()
        }

    private fun TestScope.leaveStartAfterResult(viewModel: DocumentsViewModel): DocumentsUiState {
        val start: Job = backgroundScope.launch { viewModel.homeUiState.collect {} }
        runCurrent()
        val shown = viewModel.homeUiState.value
        check(shown !is DocumentsUiState.Loading) { "Start had no result" }
        start.cancel()
        advanceTimeBy(6_000)
        runCurrent()
        return shown
    }

    /** Start collects again; returns every value it sees, the first one included. */
    private fun TestScope.returnToStart(viewModel: DocumentsViewModel): List<DocumentsUiState> {
        val states = mutableListOf<DocumentsUiState>()
        backgroundScope.launch { viewModel.homeUiState.collect { states += it } }
        runCurrent()
        return states
    }
}
