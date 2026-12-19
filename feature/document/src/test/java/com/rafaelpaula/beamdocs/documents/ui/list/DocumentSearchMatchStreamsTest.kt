package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.lifecycle.SavedStateHandle
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchStateHolder
import com.rafaelpaula.beamdocs.documents.ui.list.folders.DocumentSearchStatus
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchUiState
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.cancel
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * P5-AC4 (JVM): the match travels beside the documents on both streams, only for the current
 * Search session, query revision and result scope, and is never stale. Synthetic documents only.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DocumentSearchMatchStreamsTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    // Start, folder and nested search: DocumentsListStreams through the ViewModel.

    @Test
    fun `start publishes matches for the found documents only, tagged with the current search`() = runTest(dispatcher) {
        val start = startWith(doc(1L, "Alfa", "kaucja wynosi"), doc(2L, "Beta", "nic"), doc(3L, "Gamma", "zwrot kaucja"))
        typeIn(start, "kaucja")

        val state = start.success()
        assertEquals(listOf(1L, 3L), state.documents.map { it.id }.sorted())
        val matches = start.currentMatches()
        assertEquals(setOf(1L, 3L), matches.keys)
        assertEquals(listOf(DocumentSearchRange(0, 6)), matches.getValue(1L).textLine!!.highlights)
        assertEquals(listOf(DocumentSearchRange(6, 12)), matches.getValue(3L).textLine!!.highlights)
    }

    @Test
    fun `start never publishes a match of a query the field has left`() = runTest(dispatcher) {
        val start = startWith(doc(1L, "Alfa", "kaucja wynosi"))
        typeIn(start, "kaucja")

        // B typed; A's result recomputed late (the text changes) while the debounce still holds A.
        start.viewModel.setSearchQuery("wynosi")
        advanceTimeBy(100L)
        start.repository.documents.value = listOf(doc(1L, "Alfa", "nowa kaucja wynosi"))
        runCurrent()
        assertNull(start.success().searchMatches)
        assertEquals(emptyMap<Long, DocumentSearchMatch>(), start.currentMatches())

        advanceTimeBy(301L)
        runCurrent()
        assertEquals(listOf(DocumentSearchRange(12, 18)), start.currentMatches().getValue(1L).textLine!!.highlights)

        // Cleared: the same late recompute under the old query publishes no match either.
        start.viewModel.setSearchQuery("")
        advanceTimeBy(100L)
        start.repository.documents.value = listOf(doc(1L, "Alfa", "kaucja wynosi"))
        runCurrent()
        assertNull(start.success().searchMatches)
        advanceTimeBy(301L)
        runCurrent()
        assertNull(start.success().searchMatches)
    }

    @Test
    fun `start gives fresh positions when the recognised text changes under the same query`() = runTest(dispatcher) {
        val start = startWith(doc(1L, "Alfa", "kaucja"))
        typeIn(start, "kaucja")
        assertEquals(listOf(DocumentSearchRange(0, 6)), start.currentMatches().getValue(1L).textLine!!.highlights)

        start.repository.documents.value = listOf(doc(1L, "Alfa", "zwrot kaucja"))
        runCurrent()
        assertEquals(listOf(DocumentSearchRange(6, 12)), start.currentMatches().getValue(1L).textLine!!.highlights)
    }

    @Test
    fun `start close and reopen with the same query hides the old line until the new result`() = runTest(dispatcher) {
        val start = startWith(doc(1L, "Alfa", "kaucja"))
        typeIn(start, "kaucja")
        val before = start.viewModel.searchRevision.value

        start.viewModel.setSearchQuery("")
        start.viewModel.setSearchQuery("kaucja")
        runCurrent()
        assertTrue(start.viewModel.searchRevision.value.session > before.session)
        assertEquals(emptyMap<Long, DocumentSearchMatch>(), start.currentMatches())

        advanceTimeBy(301L)
        runCurrent()
        assertEquals(setOf(1L), start.currentMatches().keys)
    }

    @Test
    fun `start shows no match for the same query in another folder scope`() = runTest(dispatcher) {
        val start = startWith(doc(1L, "Alfa", "kaucja"))
        typeIn(start, "kaucja")
        val identity = start.success().identity as DocumentsResultIdentity.Library
        val otherFolder = identity.copy(folder = FolderFilter.Folder(id = 99L, name = ""))

        assertEquals(
            emptyMap<Long, DocumentSearchMatch>(),
            start.success().searchMatchesFor(otherFolder, start.viewModel.searchRevision.value)
        )
        assertEquals(setOf(1L), start.currentMatches().keys)
    }

    @Test
    fun `start read failure shows today's error and no match`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(listOf(doc(1L, "Alfa", "kaucja")))
        var failing = false
        repository.librarySource = repository.documents.map { if (failing) throw IOException("synthetic") else it }
        val start = startWith(repository)
        typeIn(start, "kaucja")
        assertEquals(setOf(1L), start.currentMatches().keys)

        failing = true
        repository.documents.value = listOf(doc(1L, "Alfa", "zwrot kaucja"))
        runCurrent()

        val state = start.viewModel.uiState.value
        assertTrue(state is DocumentsUiState.Error)
        assertEquals(emptyMap<Long, DocumentSearchMatch>(), state.searchMatchesFor(start.identity(), start.viewModel.searchRevision.value))
    }

    @Test
    fun `start cancelled while the query is held publishes neither a match nor an error`() = runTest(dispatcher) {
        val start = startWith(doc(1L, "Alfa", "kaucja"))
        start.viewModel.setSearchQuery("kaucja")
        advanceTimeBy(100L)
        start.viewModel.viewModelScope.cancel()
        advanceTimeBy(6_000L)
        runCurrent()

        val state = start.viewModel.uiState.value
        assertTrue(state !is DocumentsUiState.Error)
        assertNull((state as? DocumentsUiState.Success)?.searchMatches)
    }

    // Dokumenty: FolderHubSearchStateHolder.

    @Test
    fun `dokumenty publishes matches for found documents only, after the debounce`() = runTest(dispatcher) {
        val hub = hubWith(doc(1L, "Alfa", "kaucja"), doc(2L, "Beta", "nic"))
        hub.holder.setQuery("kaucja")
        runCurrent()
        assertNull(hub.holder.searchUiState.value.documentMatches)

        advanceTimeBy(201L)
        runCurrent()
        assertEquals(setOf(1L), hub.current().keys)
    }

    @Test
    fun `dokumenty never publishes a held match of a query changed or cleared`() = runTest(dispatcher) {
        val hub = hubWith(doc(1L, "Alfa", "kaucja wynosi"))
        hub.holder.setQuery("kaucja")
        runCurrent()
        advanceTimeBy(100L)
        hub.holder.setQuery("wynosi")
        runCurrent()
        advanceTimeBy(201L)
        runCurrent()
        hub.holder.setQuery("kaucja")
        runCurrent()
        advanceTimeBy(100L)
        hub.holder.setQuery("")
        runCurrent()
        advanceTimeBy(500L)
        runCurrent()

        val published = hub.states.mapNotNull { it.documentMatches?.tag?.search?.query }
        assertEquals(listOf("wynosi"), published.distinct())
        assertEquals(emptyMap<Long, DocumentSearchMatch>(), hub.current())
    }

    @Test
    fun `dokumenty hides the completed match in the frame the query changes or reopens`() = runTest(dispatcher) {
        val hub = hubWith(doc(1L, "Alfa", "kaucja"))
        hub.holder.setQuery("kaucja")
        advanceTimeBy(201L)
        runCurrent()
        assertEquals(setOf(1L), hub.current().keys)

        hub.holder.setQuery("kauc")
        assertEquals(emptyMap<Long, DocumentSearchMatch>(), hub.current())

        hub.holder.setQuery("")
        hub.holder.setQuery("kaucja")
        // Same text as the held result, but a new session: nothing until its own result.
        assertEquals(emptyMap<Long, DocumentSearchMatch>(), hub.current())
        runCurrent()
        advanceTimeBy(201L)
        runCurrent()
        assertEquals(setOf(1L), hub.current().keys)
    }

    @Test
    fun `dokumenty gives fresh positions when the recognised text changes under the same query`() = runTest(dispatcher) {
        val hub = hubWith(doc(1L, "Alfa", "kaucja"))
        hub.holder.setQuery("kaucja")
        advanceTimeBy(201L)
        runCurrent()
        assertEquals(listOf(DocumentSearchRange(0, 6)), hub.current().getValue(1L).textLine!!.highlights)

        hub.repository.documents.value = listOf(doc(1L, "Alfa", "zwrot kaucja"))
        runCurrent()
        advanceTimeBy(201L)
        runCurrent()
        assertEquals(listOf(DocumentSearchRange(6, 12)), hub.current().getValue(1L).textLine!!.highlights)
    }

    /**
     * Observed at 833a5320 (measured first, P5 brief SR-20): a failing library read in Dokumenty's
     * Search is not caught; the failure escapes `viewModelScope` uncaught and the last completed
     * result stays. P5 keeps that and only withdraws the result's match before the failure passes on.
     */
    @Test
    fun `dokumenty read failure keeps today's uncaught failure and withdraws the match`() {
        var state: FolderHubSearchUiState? = null
        var matches: Map<Long, DocumentSearchMatch>? = null
        val outcome = runCatching {
            runTest(dispatcher) {
                val repository = FakeDocumentsRepository(listOf(doc(1L, "Alfa", "kaucja")))
                var failing = false
                repository.librarySource = repository.documents.map { if (failing) throw IOException("synthetic") else it }
                val hub = hubWith(repository)
                hub.holder.setQuery("kaucja")
                advanceTimeBy(201L)
                runCurrent()
                assertEquals(setOf(1L), hub.current().keys)
                failing = true
                repository.documents.value = listOf(doc(1L, "Alfa", "zwrot kaucja"))
                runCurrent()
                advanceTimeBy(201L)
                runCurrent()
                state = hub.holder.searchUiState.value
                matches = hub.current()
            }
        }
        assertTrue(outcome.exceptionOrNull() is IOException)
        assertEquals(DocumentSearchStatus.Completed, state?.documentSearchStatus)
        assertEquals(listOf(1L), state?.documentResults?.map { it.id })
        assertNull(state?.documentMatches)
        assertEquals(emptyMap<Long, DocumentSearchMatch>(), matches)
    }

    /**
     * P5-AC5 saved state: Dokumenty's Search keeps only its query in the saved state; the recognised
     * text and the drawn line never reach it. The sentinel is an invented token in the text only.
     */
    @Test
    fun `dokumenty saved state holds no recognised text while a line is shown`() = runTest(dispatcher) {
        val handle = SavedStateHandle()
        val hub = hubWith(
            FakeDocumentsRepository(listOf(doc(1L, "Alfa", "przed ZZSENTINEL7741 kaucja po"))),
            handle
        )
        hub.holder.setQuery("kaucja")
        advanceTimeBy(201L)
        runCurrent()
        assertTrue(hub.current().getValue(1L).textLine != null)

        val saved = handle.keys().map { key -> "$key=${handle.get<Any?>(key)}" }
        assertTrue("the query is saved", saved.any { it.contains("kaucja") })
        saved.forEach { entry -> assertTrue("saved state holds the text", !entry.contains("ZZSENTINEL7741")) }
    }

    private class Start(val viewModel: DocumentsViewModel, val repository: FakeDocumentsRepository) {
        fun success(): DocumentsUiState.Success = viewModel.uiState.value as DocumentsUiState.Success
        fun identity(): DocumentsResultIdentity? = (viewModel.uiState.value as? DocumentsUiState.Success)?.identity
            ?: lastIdentity
        var lastIdentity: DocumentsResultIdentity? = null
        fun currentMatches(): Map<Long, DocumentSearchMatch> =
            viewModel.uiState.value.searchMatchesFor(identity(), viewModel.searchRevision.value)
    }

    private fun TestScope.startWith(vararg documents: DocumentItem): Start =
        startWith(FakeDocumentsRepository(documents.toList()))

    private fun TestScope.startWith(repository: FakeDocumentsRepository): Start {
        val viewModel = endWithTest(createDocumentsViewModel(dispatcher, repository))
        backgroundScope.launch(dispatcher) { viewModel.uiState.collect { } }
        runCurrent()
        return Start(viewModel, repository)
    }

    private fun TestScope.typeIn(start: Start, query: String) {
        start.viewModel.setSearchQuery(query)
        advanceTimeBy(301L)
        runCurrent()
        start.lastIdentity = start.success().identity
    }

    private class Hub(
        val holder: FolderHubSearchStateHolder,
        val repository: FakeDocumentsRepository,
        val states: List<FolderHubSearchUiState>
    ) {
        fun current(): Map<Long, DocumentSearchMatch> =
            holder.searchUiState.value.matchesFor(holder.searchRevision.value)
    }

    private fun TestScope.hubWith(vararg documents: DocumentItem): Hub = hubWith(FakeDocumentsRepository(documents.toList()))

    private fun TestScope.hubWith(
        repository: FakeDocumentsRepository,
        savedStateHandle: SavedStateHandle = SavedStateHandle()
    ): Hub {
        val holder = FolderHubSearchStateHolder(
            savedStateHandle = savedStateHandle,
            foldersRepository = FakeFoldersRepository(),
            documentsRepository = repository,
            stringResourceProvider = FakeStringResourceProvider(),
            dispatchers = CoroutineDispatchers(dispatcher, dispatcher, dispatcher),
            dateContextSource = DocumentListDateContextSource(
                systemTimeChanges = { emptyFlow() },
                clock = Clock.fixed(Instant.parse("2026-09-15T10:00:00Z"), ZoneOffset.UTC)
            )
        )
        val states = mutableListOf<FolderHubSearchUiState>()
        backgroundScope.launch(dispatcher) { holder.searchUiState.collect { states += it } }
        runCurrent()
        return Hub(holder, repository, states)
    }

    private fun doc(id: Long, name: String, text: String) = DocumentItem(
        id = id,
        fileName = "$name.pdf",
        fileUri = "secure/document-$id.bdpdf",
        thumbnailUri = null,
        createdAt = id,
        pageCount = 1,
        extractedText = text,
        ocrStatus = OcrStatus.DONE
    )
}
