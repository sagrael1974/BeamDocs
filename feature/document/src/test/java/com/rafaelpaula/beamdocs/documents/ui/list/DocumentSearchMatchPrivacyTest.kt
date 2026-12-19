package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.folders.DocumentSearchStatus
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubCreatedFolderEvent
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchInput
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchUiState
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardStatus
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * P5-AC5 (JVM part): no type added or changed for the Search match prints the recognised text, the
 * line, the title or the query. The sentinel is an invented token.
 */
class DocumentSearchMatchPrivacyTest {

    @Test
    fun `no match or state type prints the recognised text, the title or the query`() {
        val document = DocumentItem(
            id = 1L,
            fileName = "$Sentinel title.pdf",
            fileUri = "secure/document-1.bdpdf",
            thumbnailUri = null,
            createdAt = 1L,
            pageCount = 1,
            extractedText = "przed $Sentinel po",
            ocrStatus = OcrStatus.DONE
        ).toUiModel().copy(folderName = Sentinel, category = Sentinel, suggestedName = Sentinel)
        val search = DocumentSearchRevision.restored("${Sentinel.lowercase()} przed")
        val identity = DocumentsResultIdentity.Library(
            topLevelMode = DocumentsTopLevelMode.Home,
            folder = FolderFilter.All,
            quickFilter = null,
            categoryFilter = Sentinel,
            searchQuery = Sentinel,
            sortOrder = SortOrder.DATE_DESC
        )
        val tag = DocumentSearchMatchTag(identity, search)
        val matches = DocumentSearchMatches.of(listOf(document), tag)
        val match = matches.forSearch(identity, search).getValue(1L)
        val line = assertNotNullValue(match.textLine)
        val success = DocumentsUiState.Success(
            documents = listOf(document),
            searchResultItems = listOf(DocumentListItem.Document(document)),
            identity = identity,
            searchMatches = matches
        )
        val hubState = FolderHubSearchUiState(
            rawQuery = Sentinel,
            normalizedQuery = Sentinel.lowercase(),
            documentResults = listOf(document),
            documentSearchStatus = DocumentSearchStatus.Completed,
            createFolderName = Sentinel,
            documentMatches = DocumentSearchMatches.of(
                listOf(document),
                DocumentSearchMatchTag(DocumentsResultIdentity.DokumentySearch, search)
            )
        )

        val folder = FolderItem(id = 7L, name = Sentinel, createdAt = 1L)
        val createdFolder = FolderHubCreatedFolderEvent(folder = folder, version = 1)
        val searchBinding = FolderHubSearchBinding(
            query = Sentinel,
            uiState = hubState,
            createdFromSearch = createdFolder,
            tabReselectionVersion = 0,
            onQueryChange = {},
            searchRevision = search
        )
        val screenBinding = DocumentsScreenBinding(
            topLevelMode = DocumentsTopLevelMode.Home,
            forceDocumentList = false,
            sortOrder = SortOrder.DATE_DESC,
            folders = listOf(folder),
            filters = DocumentsFilterBinding(
                searchQuery = Sentinel,
                documentListFilter = null,
                currentFilter = FolderFilter.All,
                categoryFilter = Sentinel,
                quickFilter = null,
                sortOrder = SortOrder.DATE_DESC
            ),
            importAction = DocumentsImportAction(enabled = true, onClick = {}),
            folderSearch = searchBinding,
            callbacks = DocumentsListCallbacks(
                onAction = {},
                onDocumentPressStart = {},
                thumbnails = ThumbnailCallbacks(),
                onDocumentMenuExpandedChange = {}
            ),
            canNavigateBackFromDocumentList = false,
            onNavigateBack = {},
            searchMatches = mapOf(1L to match)
        )
        val listItem = DocumentListItem.Document(document)
        val printed = listOf(
            match, line, line.droppingWordsBeforeMatch(1), matches, tag, search, identity, success, hubState,
            NormalizedTextIndex.of(document.extractedText!!),
            document, listItem,
            DocumentListData(documents = listOf(document), items = listOf(listItem), searchMatches = mapOf(1L to match)),
            screenBinding, searchBinding,
            FolderHubSearchInput(
                query = Sentinel,
                uiState = hubState,
                isActive = true,
                createdFolder = createdFolder,
                tabReselectionVersion = 0,
                matches = mapOf(1L to match)
            ),
            DocumentCardStatus(searchMatch = match)
        ).map { it.toString() }
        printed.forEachIndexed { index, text ->
            assertFalse("toString #$index prints the sentinel", text.contains(Sentinel, ignoreCase = true))
        }
    }

    private fun <T> assertNotNullValue(value: T?): T {
        assertNotNull(value)
        return value!!
    }

    private companion object {
        const val Sentinel = "ZZSENTINEL7741"
    }
}
