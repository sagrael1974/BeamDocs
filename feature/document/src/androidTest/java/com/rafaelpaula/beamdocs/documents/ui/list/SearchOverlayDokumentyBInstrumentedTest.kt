package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Szukaj in B over Dokumenty (P2-AC4, SR-09): what the overlay draws per state, through the hosted
 * route over the in-memory fakes. A "Brak wyników" block and its "Utwórz folder" button belong to
 * the query they were computed for: after a newer keystroke whose result is still held in
 * computation, both are gone. Synthetic names only.
 */
@RunWith(AndroidJUnit4::class)
class SearchOverlayDokumentyBInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = DocumentsHostedRouteScene(composeRule)

    @After
    fun tearDown() = scene.tearDown()

    @Test
    fun everyStateDrawsWhatTheStateTableSays() {
        scene.start(folders = FOLDERS, documents = DOCUMENTS, folderSearch = true)
        composeRule.onNodeWithContentDescription(scene.string(R.string.folder_search_placeholder)).performClick()
        scene.settle()

        type("   ")
        assertState("blank", folders = emptyList(), count = null, block = false, create = false)

        type("a")
        assertState("one character", folders = listOf(ALPHA), count = null, block = false, create = false)

        type("Synthetic")
        assertState("folders only", folders = listOf(ALPHA), count = null, block = false, create = false)

        type("Document 2")
        assertState("documents only", folders = emptyList(), count = 1, block = false, create = false)

        type("Document")
        assertState("both", folders = listOf(BOX), count = DOCUMENTS.size, block = false, create = false)

        type(NO_HIT)
        assertState("none, valid name", folders = emptyList(), count = null, block = true, create = true)

        type(TOO_LONG)
        assertState("none, invalid name", folders = emptyList(), count = null, block = true, create = false, query = TOO_LONG)
    }

    @Test
    fun aNoResultsBlockLeavesWithANewerQueryHeldInComputation() {
        scene.start(folders = FOLDERS, documents = DOCUMENTS, folderSearch = true)
        composeRule.onNodeWithContentDescription(scene.string(R.string.folder_search_placeholder)).performClick()
        scene.settle()
        type(NO_HIT)
        assertState("completed no-hit", folders = emptyList(), count = null, block = true, create = true)

        // The newer query has hits, but its result is not computed yet: neither the old block nor its button.
        field().performTextReplacement("Document")
        composeRule.waitForIdle()
        assertEquals("old block while held", 0, inOverlay(hasText(headline(NO_HIT), substring = true)))
        assertEquals("old button while held", 0, inOverlay(hasText(create(NO_HIT), substring = true)))
        assertEquals("no block for the held query", 0, inOverlay(hasText(headline("Document"), substring = true)))

        scene.settle()
        assertState("result arrived", folders = listOf(BOX), count = DOCUMENTS.size, block = false, create = false)
    }

    private fun type(query: String) {
        field().performTextReplacement(query)
        scene.settle()
    }

    private fun assertState(
        label: String,
        folders: List<String>,
        count: Int?,
        block: Boolean,
        create: Boolean,
        query: String = NO_HIT
    ) {
        FOLDERS.map { it.name }.forEach { name ->
            assertEquals("$label: folder row $name", if (name in folders) 1 else 0, inOverlay(hasText(name)))
        }
        listOf(1, DOCUMENTS.size).forEach { n ->
            assertEquals("$label: count line $n", if (n == count) 1 else 0, inOverlay(hasText(countLine(n))))
        }
        assertEquals("$label: no-results block", if (block) 1 else 0, inOverlay(hasText(headline(query), substring = true)))
        assertEquals("$label: create button", if (create) 1 else 0, inOverlay(hasText(create(query), substring = true)))
    }

    private fun inOverlay(matcher: SemanticsMatcher): Int =
        scene.count(matcher and hasAnyAncestor(hasTestTag(DocumentListTestTags.SearchOverlay)))

    private fun field(): SemanticsNodeInteraction =
        composeRule.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag(DocumentListTestTags.SearchField)))

    private fun countLine(n: Int): String = composeRule.activity.resources.getQuantityString(R.plurals.folder_document_count, n, n)

    private fun headline(query: String): String = scene.string(R.string.search_empty_for_query).substringBefore("%1\$s") + query

    private fun create(query: String): String = composeRule.activity.getString(R.string.folders_search_create_folder_from_query, query)

    private companion object {
        const val ALPHA = "Synthetic Alpha"
        const val BOX = "Document Box"
        const val NO_HIT = "zzq"

        /** 33 characters: over the 32-character folder name limit, so no folder can be made from it. */
        val TOO_LONG = "zzq".repeat(11)
        val FOLDERS = listOf(FolderItem(7L, ALPHA, 1L), FolderItem(8L, BOX, 2L))

        /** "Document 1" .. "Document 3", unfiled. */
        val DOCUMENTS = (1L..3L).map { viewModelTestDocument(id = it, thumbnailRef = null) }
    }
}
