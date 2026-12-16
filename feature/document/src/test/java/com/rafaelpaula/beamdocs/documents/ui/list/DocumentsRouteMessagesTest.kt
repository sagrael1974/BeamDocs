package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.core.ui.R
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The move and folder-delete snackbars ask for one plural with the real count, so a locale can
 * pick "1 dokument" / "2 dokumenty" / "5 dokumentów". Before, the count was glued in front of a
 * fixed phrase ("1 dokumenty przeniesione do").
 */
class DocumentsRouteMessagesTest {

    private val requests = mutableListOf<String>()
    private val platform = DocumentsRoutePlatform(
        string = { res -> "string:$res".also { requests += it } },
        formattedString = { res, argument -> "formatted:$res:$argument".also { requests += it } },
        quantityString = { res, count -> "plural:$res:$count".also { requests += it } },
        formattedQuantityString = { res, count, argument ->
            "plural:$res:$count:$argument".also { requests += it }
        },
        startChooser = { false }
    )

    @Test
    fun `a move asks for the moved plural with the count and the folder name`() {
        val message = DocumentsRouteMessages.documentsMoved(platform, count = 1, folderName = "Finanse")

        assertEquals("plural:${R.plurals.documents_moved}:1:Finanse", message)
        assertEquals(listOf(message), requests)
    }

    @Test
    fun `a move to no folder names the unfiled section inside the same plural`() {
        val message = DocumentsRouteMessages.documentsMoved(platform, count = 5, folderName = null)

        val unfiled = "string:${R.string.unfiled_documents}"
        assertEquals("plural:${R.plurals.documents_moved}:5:$unfiled", message)
    }

    @Test
    fun `deleting a folder that kept documents asks for the kept plural with their count`() {
        val message = DocumentsRouteMessages.folderDeleted(platform, keptDocumentCount = 2)

        assertEquals("plural:${R.plurals.folder_deleted_documents_kept}:2", message)
    }

    @Test
    fun `a saved favourite says it was marked, in the past tense`() {
        val message = DocumentsRouteMessages.favoriteChanged(platform, isFavorite = true)

        assertEquals("string:${R.string.favorite_marked_message}", message)
        assertEquals(listOf(message), requests)
    }

    @Test
    fun `a removed favourite says it was removed, in the past tense`() {
        val message = DocumentsRouteMessages.favoriteChanged(platform, isFavorite = false)

        assertEquals("string:${R.string.favorite_unmarked_message}", message)
        assertEquals(listOf(message), requests)
    }

    @Test
    fun `deleting an empty folder says only that the folder was deleted`() {
        val message = DocumentsRouteMessages.folderDeleted(platform, keptDocumentCount = 0)

        assertEquals("string:${R.string.folder_deleted}", message)
        assertEquals(listOf(message), requests)
    }
}
