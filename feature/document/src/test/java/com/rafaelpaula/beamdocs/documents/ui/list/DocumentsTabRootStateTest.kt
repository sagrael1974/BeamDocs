package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.runtime.mutableStateOf
import com.rafaelpaula.beamdocs.documents.ui.list.folders.DefaultFolderUiSort
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DocumentsTabRootStateTest {

    @Test
    fun `a new entry opens on wszystkie without a chip`() {
        val state = state()

        assertEquals(DocumentsSegment.All, state.documentsSegment)
        assertNull(state.documentsChip)
    }

    @Test
    fun `tapping the selected chip clears it and another chip replaces it`() {
        val state = state()

        state.toggleDocumentsChip(DocumentsChip.Important)
        assertEquals(DocumentsChip.Important, state.documentsChip)
        state.toggleDocumentsChip(DocumentsChip.Unfiled)
        assertEquals(DocumentsChip.Unfiled, state.documentsChip)
        state.toggleDocumentsChip(DocumentsChip.Unfiled)
        assertNull(state.documentsChip)
        state.toggleDocumentsChip(DocumentsChip.WithDueDate)
        state.clearDocumentsChip()
        assertNull(state.documentsChip)
    }

    @Test
    fun `segment and chip are independent`() {
        val state = state()

        state.toggleDocumentsChip(DocumentsChip.WithDueDate)
        state.selectDocumentsSegment(DocumentsSegment.Folders)
        state.selectDocumentsSegment(DocumentsSegment.All)

        assertEquals(DocumentsChip.WithDueDate, state.documentsChip)
    }

    @Test
    fun `a fresh reselect goes once to the visible root segment`() {
        val state = state(handledReselectVersion = 3)

        state.onTabReselect(version = 4, visibleRootSegment = DocumentsSegment.All)

        assertEquals(DocumentsRootReselect(DocumentsSegment.All, 4), state.rootReselect)
        assertEquals(4, state.handledTabReselectVersion)
    }

    @Test
    fun `a reselect already handled is never replayed`() {
        val state = state(handledReselectVersion = 3)

        state.onTabReselect(version = 3, visibleRootSegment = DocumentsSegment.Folders)
        assertNull(state.rootReselect)

        state.onTabReselect(version = 4, visibleRootSegment = DocumentsSegment.Folders)
        state.onRootLeft()
        // The root comes back (Detail, a drill-down closed): the same version arrives again.
        state.onTabReselect(version = 4, visibleRootSegment = DocumentsSegment.Folders)

        assertNull(state.rootReselect)
    }

    @Test
    fun `a segment switch drops a reselect the other segment had not used`() {
        val state = state()

        state.onTabReselect(version = 1, visibleRootSegment = DocumentsSegment.All)
        state.selectDocumentsSegment(DocumentsSegment.Folders)

        assertNull(state.rootReselect)
    }

    @Test
    fun `a reselect in a drill-down only counts as handled`() {
        val state = state()

        state.onTabReselect(version = 1, visibleRootSegment = null)
        state.onTabReselect(version = 1, visibleRootSegment = DocumentsSegment.Folders)

        assertNull(state.rootReselect)
        assertEquals(1, state.handledTabReselectVersion)
    }

    private fun state(handledReselectVersion: Int = 0): DocumentsScreenState =
        DocumentsScreenState(
            folderSort = DefaultFolderUiSort,
            folderShowFilterKeys = emptyList(),
            searchStates = DocumentsSearchStates(
                home = mutableStateOf(InlineSearchState()),
                favorites = mutableStateOf(InlineSearchState()),
                folders = mutableStateOf(InlineSearchState()),
                listSearchMode = mutableStateOf(false)
            ),
            tabRoot = DocumentsTabRootSavedState(
                segment = mutableStateOf(DocumentsSegment.All),
                chip = mutableStateOf(null),
                handledReselectVersion = mutableStateOf(handledReselectVersion)
            ),
            onFolderSortChange = {},
            onFolderShowFilterKeysChange = {}
        )
}
