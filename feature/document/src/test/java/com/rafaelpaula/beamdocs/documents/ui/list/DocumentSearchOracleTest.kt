package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.lifecycle.SavedStateHandle
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchStateHolder
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/**
 * P5-AC1 before / after oracle: on a fixed synthetic corpus, which documents Search finds, their
 * order and the folder-name ranking. The expected table was captured from the code at 833a5320,
 * before the match owner existed; the match must not change a single line of it.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DocumentSearchOracleTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `found documents, their order and the folder ranking are those of the base`() = runTest(dispatcher) {
        val actual = mutableListOf<String>()
        val folderNames = OracleFolders.associate { it.id to it.name }
        val models = OracleDocuments.map { it.toUiModel().copy(folderName = folderNames[it.folderId]) }
        for (query in OracleQueries) {
            val found = models.filter { DocumentSearchMatcher.matchesSearchQuery(it, query, it.categoryLabel?.toString()) }
            actual += "matcher|$query|${found.map { it.id }}"
        }

        val viewModel = endWithTest(
            createDocumentsViewModel(
                dispatcher = dispatcher,
                repository = FakeDocumentsRepository(OracleDocuments),
                foldersRepository = FakeFoldersRepository(MutableStateFlow(OracleFolders))
            )
        )
        backgroundScope.launch(dispatcher) { viewModel.uiState.collect { } }
        for (query in OracleQueries) {
            viewModel.setSearchQuery(query)
            advanceTimeBy(301L)
            runCurrent()
            val state = viewModel.uiState.value as DocumentsUiState.Success
            val searchIds = state.searchResultItems.filterIsInstance<DocumentListItem.Document>().map { it.document.id }
            actual += "start|$query|${state.documents.map { it.id }}|$searchIds"
        }

        val holder = FolderHubSearchStateHolder(
            savedStateHandle = SavedStateHandle(),
            foldersRepository = FakeFoldersRepository(MutableStateFlow(OracleFolders)),
            documentsRepository = FakeDocumentsRepository(OracleDocuments),
            stringResourceProvider = FakeStringResourceProvider(),
            dispatchers = CoroutineDispatchers(dispatcher, dispatcher, dispatcher),
            dateContextSource = DocumentListDateContextSource(
                systemTimeChanges = { emptyFlow() },
                clock = Clock.fixed(Instant.parse("2026-09-15T10:00:00Z"), ZoneOffset.UTC)
            )
        )
        backgroundScope.launch(dispatcher) { holder.searchUiState.collect { } }
        for (query in OracleQueries + OracleFolderQueries) {
            holder.setQuery(query)
            runCurrent()
            advanceTimeBy(201L)
            runCurrent()
            val state = holder.searchUiState.value
            actual += "hub|$query|${state.folderResults.map { it.id }}|${state.documentResults.map { it.id }}"
        }

        val expected = OracleQueries.mapIndexed { i, q -> "matcher|$q|${MatcherFound[i]}" } +
            OracleQueries.mapIndexed { i, q -> "start|$q|${StartFound[i]}|${StartFound[i]}" } +
            (OracleQueries + OracleFolderQueries).mapIndexed { i, q -> "hub|$q|${HubFound[i]}" }
        assertEquals(expected.joinToString("\n"), actual.joinToString("\n"))
    }
}

private val OracleFolders = listOf(
    FolderItem(id = 10L, name = "Mieszkanie", createdAt = 1L),
    FolderItem(id = 11L, name = "Rachunki", createdAt = 2L),
    FolderItem(id = 12L, name = "Praca", createdAt = 3L),
    FolderItem(id = 13L, name = "rachunek", createdAt = 4L),
    FolderItem(id = 14L, name = "Rachunki domowe", createdAt = 5L),
    FolderItem(id = 15L, name = "Archiwum rachunków", createdAt = 6L),
    FolderItem(id = 16L, name = "Prąd", createdAt = 7L)
)

private fun oracleDocument(id: Long, fileName: String, text: String?, folderId: Long? = null, createdAt: Long = id) =
    DocumentItem(
        id = id,
        fileName = fileName,
        fileUri = "secure/document-$id.bdpdf",
        thumbnailUri = null,
        createdAt = createdAt,
        pageCount = 1,
        extractedText = text,
        ocrStatus = if (text == null) OcrStatus.NONE else OcrStatus.DONE,
        folderId = folderId
    )

private val OracleDocuments = listOf(
    oracleDocument(1L, "Umowa najmu.pdf", "Kaucja wynosi 2000 zł.\nUmowa zawarta w Krakowie", folderId = 10L, createdAt = 50L),
    oracleDocument(2L, "Rachunek za prąd.pdf", "Żółć i ŁÓDŹ\n\nfaktura   VAT", folderId = 11L, createdAt = 40L),
    oracleDocument(3L, "Invoice July.pdf", null, createdAt = 60L),
    oracleDocument(4L, "ΟΔΟΣ Report.pdf", "Η ΟΔΟΣ ΣΟΦΟΣ", createdAt = 10L),
    oracleDocument(5L, "Scan 5.pdf", "Straße cafe\u0301 e\u0301clair \uD83D\uDE00 emoji İstanbul", folderId = 12L, createdAt = 30L),
    oracleDocument(6L, "Kaucja zwrot.pdf", "umowa kaucja umowa", folderId = 10L, createdAt = 20L),
    oracleDocument(7L, "Pusty.pdf", "", folderId = 16L, createdAt = 70L)
)

private val OracleQueries = listOf(
    "umowa", "kaucja", "umowa kaucja", "zolc", "ŻÓŁĆ", "lodz", "l", "οδος", "σοφος", "istanbul", "cafe",
    "eclair", "rachun", "mieszkanie", "praca", "prad", "a", "zz", "straße", "faktura vat", "\uD83D\uDE00",
    "umowa   mieszkanie", "  kaucja  "
)

private val OracleFolderQueries = listOf("rach", "rachunek", "pra", "r", "RACHUNKI")

/** Captured at 833a5320 (tmp/codex-szukaj-b-match/a/oracle-capture.log), one entry per query in order. */
private val MatcherFound = listOf(
    "[1, 6]", "[1, 6]", "[1, 6]", "[2]", "[2]", "[2]", "[1, 2, 3, 5]", "[4]", "[4]", "[5]", "[5]", "[5]", "[2]",
    "[1, 6]", "[5]", "[2, 7]", "[1, 2, 5, 6, 7]", "[]", "[5]", "[2]", "[5]", "[1, 6]", "[1, 6]"
)

private val StartFound = listOf(
    "[1, 6]", "[1, 6]", "[1, 6]", "[2]", "[2]", "[2]", "[3, 1, 2, 5]", "[4]", "[4]", "[5]", "[5]", "[5]", "[2]",
    "[1, 6]", "[5]", "[7, 2]", "[7, 1, 2, 5, 6]", "[]", "[5]", "[2]", "[5]", "[1, 6]", "[1, 6]"
)

/** Folder results, then document results. */
private val HubFound = listOf(
    "[]|[1, 6]", "[]|[1, 6]", "[]|[1, 6]", "[]|[2]", "[]|[2]", "[]|[2]", "[]|[]", "[]|[4]", "[]|[4]", "[]|[5]",
    "[]|[5]", "[]|[5]", "[13, 11, 14, 15]|[2]", "[10]|[1, 6]", "[12]|[5]", "[16]|[2, 7]",
    "[15, 10, 12, 16, 13, 11, 14]|[]", "[]|[]", "[]|[5]", "[]|[2]", "[]|[5]", "[]|[1, 6]", "[]|[1, 6]",
    "[13, 11, 14, 15]|[2]", "[13]|[2]", "[12, 16]|[2, 5, 7]", "[13, 11, 14, 15, 12, 16]|[]", "[11, 14]|[2]"
)
