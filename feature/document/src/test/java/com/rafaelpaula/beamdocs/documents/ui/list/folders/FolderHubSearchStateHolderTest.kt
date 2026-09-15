package com.rafaelpaula.beamdocs.documents.ui.list.folders

import androidx.lifecycle.SavedStateHandle
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.platform.StringResourceProvider
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.FoldersRepository
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListDateContextSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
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
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class FolderHubSearchStateHolderTest {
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
    fun `one character query searches folders only and keeps document search below minimum`() = runTest(dispatcher) {
        val holder = createHolder(
            folders = listOf(
                folder(id = 10L, name = "Rachunki"),
                folder(id = 11L, name = "Praca")
            ),
            documents = listOf(document(id = 1L, fileName = "Invoice One.pdf"))
        )
        val collection = keepSearchActive(holder)

        holder.setQuery("r")
        runCurrent()

        val state = holder.searchUiState.value
        assertEquals(DocumentSearchStatus.BelowMinimumQueryLength, state.documentSearchStatus)
        assertEquals("r", state.normalizedQuery)
        assertEquals(listOf(10L, 11L), state.folderResults.map { it.id })
        assertEquals(emptyList<Long>(), state.documentResults.map { it.id })

        collection.cancel()
    }

    @Test
    fun `document search completes only after debounce`() = runTest(dispatcher) {
        val holder = createHolder(
            folders = listOf(folder(id = 10L, name = "Invoices")),
            documents = listOf(
                document(id = 1L, fileName = "Invoice July.pdf"),
                document(id = 2L, fileName = "Receipt July.pdf")
            )
        )
        val collection = keepSearchActive(holder)

        holder.setQuery("in")
        runCurrent()

        assertEquals(DocumentSearchStatus.Searching, holder.searchUiState.value.documentSearchStatus)
        assertEquals(listOf(10L), holder.searchUiState.value.folderResults.map { it.id })
        assertEquals(emptyList<Long>(), holder.searchUiState.value.documentResults.map { it.id })

        advanceTimeBy(199L)
        runCurrent()

        assertEquals(DocumentSearchStatus.Searching, holder.searchUiState.value.documentSearchStatus)

        advanceTimeBy(1L)
        runCurrent()

        val state = holder.searchUiState.value
        assertEquals(DocumentSearchStatus.Completed, state.documentSearchStatus)
        assertEquals(listOf(1L), state.documentResults.map { it.id })

        collection.cancel()
    }

    @Test
    fun `folder results rank exact before starts with before contains with stable name and id ties`() = runTest(dispatcher) {
        val holder = createHolder(
            folders = listOf(
                folder(id = 5L, name = "Archive Rent"),
                folder(id = 4L, name = "rent"),
                folder(id = 3L, name = "Rental"),
                folder(id = 2L, name = "Renter"),
                folder(id = 1L, name = "Alpha")
            )
        )
        val collection = keepSearchActive(holder)

        holder.setQuery("rent")
        advanceTimeBy(200L)
        runCurrent()

        assertEquals(listOf(4L, 3L, 2L, 5L), holder.searchUiState.value.folderResults.map { it.id })

        collection.cancel()
    }

    @Test
    fun `newer query cancels older debounced document search`() = runTest(dispatcher) {
        val holder = createHolder(
            documents = listOf(
                document(id = 1L, fileName = "Invoice July.pdf"),
                document(id = 2L, fileName = "Rent Contract.pdf")
            )
        )
        val collection = keepSearchActive(holder)

        holder.setQuery("invoice")
        runCurrent()
        advanceTimeBy(100L)
        holder.setQuery("rent")
        runCurrent()
        advanceTimeBy(200L)
        runCurrent()

        val state = holder.searchUiState.value
        assertEquals("rent", state.rawQuery)
        assertEquals(DocumentSearchStatus.Completed, state.documentSearchStatus)
        assertEquals(listOf(2L), state.documentResults.map { it.id })

        collection.cancel()
    }

    @Test
    fun `folder and document matching use normalized local query`() = runTest(dispatcher) {
        val holder = createHolder(
            folders = listOf(folder(id = 10L, name = "Rachunki")),
            documents = listOf(document(id = 1L, fileName = "Rachunek za prąd.pdf"))
        )
        val collection = keepSearchActive(holder)

        holder.setQuery("prad")
        advanceTimeBy(200L)
        runCurrent()

        val state = holder.searchUiState.value
        assertEquals("prad", state.normalizedQuery)
        assertEquals(listOf(1L), state.documentResults.map { it.id })

        holder.setQuery("ł")
        runCurrent()

        assertEquals("l", holder.searchUiState.value.normalizedQuery)
        assertEquals(DocumentSearchStatus.BelowMinimumQueryLength, holder.searchUiState.value.documentSearchStatus)

        collection.cancel()
    }

    private fun TestScope.keepSearchActive(holder: FolderHubSearchStateHolder): Job =
        backgroundScope.launch(dispatcher) {
            holder.searchUiState.collect { }
        }

    private fun createHolder(
        folders: List<FolderItem> = emptyList(),
        documents: List<DocumentItem> = emptyList()
    ): FolderHubSearchStateHolder {
        val documentsRepository = documentsRepository(*documents.toTypedArray())
        val foldersRepository = mock<FoldersRepository>()
        whenever(foldersRepository.getFolders()).thenReturn(MutableStateFlow(folders))
        return FolderHubSearchStateHolder(
            savedStateHandle = SavedStateHandle(),
            foldersRepository = foldersRepository,
            documentsRepository = documentsRepository,
            stringResourceProvider = FakeStringResourceProvider,
            dispatchers = CoroutineDispatchers(
                main = dispatcher,
                io = dispatcher,
                default = dispatcher
            ),
            dateContextSource = DocumentListDateContextSource(
                systemTimeChanges = { emptyFlow() },
                clock = java.time.Clock.fixed(java.time.Instant.parse("2026-09-15T10:00:00Z"), java.time.ZoneOffset.UTC)
            )
        )
    }

    private fun documentsRepository(vararg documents: DocumentItem): DocumentsRepository {
        val repository = mock<DocumentsRepository>()
        whenever(repository.getDocuments()).thenReturn(MutableStateFlow(documents.toList()))
        return repository
    }

    private fun folder(id: Long, name: String): FolderItem =
        FolderItem(
            id = id,
            name = name,
            createdAt = id
        )

    private fun document(id: Long, fileName: String): DocumentItem =
        DocumentItem(
            id = id,
            fileName = fileName,
            fileUri = "secure/document-$id.bdpdf",
            thumbnailUri = null,
            createdAt = id,
            pageCount = 1,
            ocrStatus = OcrStatus.DONE
        )

    private object FakeStringResourceProvider : StringResourceProvider {
        override fun getString(resId: Int): String = resId.toString()
        override fun getString(resId: Int, vararg formatArgs: Any): String = resId.toString()
    }
}
