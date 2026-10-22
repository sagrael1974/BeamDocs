package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ListMotionTimelineTest {

    @Test
    fun `an event carries only the allowed fields and no private value`() {
        val timeline = ListMotionTimeline()
        val event = timeline.observe(
            frame(
                key = pageKey(
                    folder = listMotionFolderOf(FolderFilter.Folder(PRIVATE_FOLDER_ID, "PrivateFolder")),
                    category = "PrivateCategory",
                    query = "privatequery"
                ),
                documents = listOf(document(id = PRIVATE_DOCUMENT_ID, folderId = PRIVATE_FOLDER_ID))
            )
        )

        assertNotNull(event)
        val logLine = event!!.toPrivacyMetadata().asLogString()
        val fields = logLine.split(',').associate { entry ->
            entry.substringBefore('=') to entry.substringAfter('=')
        }

        assertEquals(ALLOWED_FIELDS, fields.keys)
        assertEquals("f1", fields["folder"])
        listOf(
            PRIVATE_FOLDER_ID.toString(),
            PRIVATE_DOCUMENT_ID.toString(),
            "PrivateTitle",
            "PrivateFolder",
            "PrivateCategory",
            "privatequery",
            "/tmp/"
        ).forEach { secret ->
            assertFalse("log line leaks $secret", logLine.contains(secret))
        }
    }

    @Test
    fun `a folder entered with the previous view's rows is reported as not matching`() {
        val timeline = ListMotionTimeline()
        val unfiltered = listOf(document(id = 1L, folderId = null), document(id = 2L, folderId = 7L))
        timeline.observe(frame(key = pageKey(folder = FolderFilter.All), documents = unfiltered))

        val stale = timeline.observe(
            frame(key = pageKey(folder = FolderFilter.Folder(7L, "")), documents = unfiltered)
        )!!
        val settled = timeline.observe(
            frame(key = pageKey(folder = FolderFilter.Folder(7L, "")), documents = listOf(unfiltered[1]))
        )!!

        assertTrue(stale.requestChanged)
        assertTrue(stale.firstResultForRequest)
        assertFalse(stale.rowsMatchRequest)
        assertFalse(settled.requestChanged)
        assertFalse(settled.firstResultForRequest)
        assertTrue(settled.rowsMatchRequest)
        assertTrue(settled.rowSetChanged)
    }

    @Test
    fun `favorites rows must all be favorites`() {
        val timeline = ListMotionTimeline()

        val event = timeline.observe(
            frame(
                key = pageKey(surface = ListMotionSurface.Favorites, mode = DocumentsTopLevelMode.Favorites),
                documents = listOf(document(id = 1L, isFavorite = true), document(id = 2L, isFavorite = false))
            )
        )!!

        assertFalse(event.rowsMatchRequest)
    }

    @Test
    fun `an unchanged frame is not an event`() {
        val timeline = ListMotionTimeline()
        timeline.observe(frame(documents = listOf(document(id = 1L))))

        assertNull(timeline.observe(frame(documents = listOf(document(id = 1L)))))
    }

    @Test
    fun `a changed row under the same key is a content change, not a new request`() {
        val timeline = ListMotionTimeline()
        timeline.observe(frame(documents = listOf(document(id = 1L))))

        val event = timeline.observe(
            frame(documents = listOf(document(id = 1L).copy(thumbnailGeneration = 1)))
        )!!

        assertFalse(event.requestChanged)
        assertFalse(event.rowSetChanged)
        assertTrue(event.rowContentChanged)
        assertFalse(event.itemStructureChanged)
    }

    @Test
    fun `the first result follows loading and a heading above the rows counts as leading`() {
        val timeline = ListMotionTimeline()
        val loading = timeline.observe(frame(content = DocumentsContentState.Loading))!!
        val loaded = timeline.observe(
            frame(
                documents = listOf(document(id = 1L)),
                itemKeys = listOf("date-heading", DocumentListItem.Document(document(id = 1L)).key)
            )
        )!!

        assertFalse(loading.firstResultForRequest)
        assertTrue(loaded.firstResultForRequest)
        assertEquals(1, loaded.headerItemCount)
        assertEquals(1, loaded.leadingItemCount)
        assertTrue(loaded.itemStructureChanged)
    }

    @Test
    fun `renaming the open folder is not a new request`() {
        val timeline = ListMotionTimeline()
        timeline.observe(frame(key = pageKey(folder = listMotionFolderOf(FolderFilter.Folder(5L, "Old")))))

        val renamed = timeline.observe(
            frame(
                key = pageKey(folder = listMotionFolderOf(FolderFilter.Folder(5L, "New"))),
                documents = listOf(document(id = 1L, folderId = 5L))
            )
        )!!

        assertFalse(renamed.requestChanged)
    }

    @Test
    fun `folder keys are opaque and stable within one timeline`() {
        val timeline = ListMotionTimeline()

        val first = timeline.observe(frame(key = pageKey(folder = FolderFilter.Folder(40L, ""))))!!
        val second = timeline.observe(frame(key = pageKey(folder = FolderFilter.Folder(90L, ""))))!!
        val back = timeline.observe(frame(key = pageKey(folder = FolderFilter.Folder(40L, ""))))!!

        assertEquals("f1", first.folderKey)
        assertEquals("f2", second.folderKey)
        assertEquals("f1", back.folderKey)
    }

    private fun pageKey(
        surface: ListMotionSurface = ListMotionSurface.List,
        mode: DocumentsTopLevelMode = DocumentsTopLevelMode.Folders,
        folder: FolderFilter = FolderFilter.All,
        category: String? = null,
        query: String = ""
    ) = ListMotionPageKey(
        surface = surface,
        mode = mode,
        folderFilter = folder,
        quickFilter = null,
        categoryFilter = category,
        searchQuery = query,
        sortOrder = SortOrder.DATE_DESC
    )

    private fun frame(
        key: ListMotionPageKey = pageKey(),
        content: DocumentsContentState = DocumentsContentState.Success,
        documents: List<DocumentUiModel> = emptyList(),
        itemKeys: List<String> = documents.map { DocumentListItem.Document(it).key }
    ) = ListMotionFrame(
        pageKey = key,
        homeStream = false,
        content = content,
        documents = documents,
        itemKeys = itemKeys,
        reminderCount = 0,
        folderCount = 2
    )

    private fun document(id: Long, folderId: Long? = null, isFavorite: Boolean = false): DocumentUiModel =
        DocumentUiModel(
            id = id,
            fileName = "PrivateTitle $id.pdf",
            displayName = "PrivateTitle $id",
            formattedDate = "today",
            pageCount = 1,
            thumbnailUri = null,
            fileUri = "/tmp/document_$id.pdf",
            formattedSize = "1 KB",
            ocrStatus = OcrStatus.DONE,
            extractedText = null,
            folderId = folderId,
            isFavorite = isFavorite
        )

    private companion object {
        const val PRIVATE_FOLDER_ID = 987_654L
        const val PRIVATE_DOCUMENT_ID = 123_457L

        val ALLOWED_FIELDS = setOf(
            "seq", "surface", "mode", "stream", "folder", "quickFilter", "categoryActive",
            "queryActive", "sort", "content", "requestChanged", "firstResult", "rowsMatch", "rows",
            "headers", "leading", "rowSetChanged", "rowContentChanged", "structureChanged",
            "reminders", "folders"
        )
    }
}
