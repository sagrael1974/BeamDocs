package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * The PDF workspace opens once per Detail entry: only for a loaded document,
 * only once the shell has drawn and the route is in the foreground, and never
 * again on resume, which the viewer restores by itself.
 */
class DetailPdfWorkspaceEntryInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var document by mutableStateOf<DocumentDetailUiModel?>(null)
    private var canAttach by mutableStateOf(false)
    private val openedPages = mutableListOf<Int>()

    @Test
    fun aDocumentLoadedBeforeTheFirstDrawWaitsForIt() {
        setEntry()
        composeRule.runOnIdle { document = document() }
        composeRule.runOnIdle { assertEquals("opens before attach", emptyList<Int>(), openedPages) }

        composeRule.runOnIdle { canAttach = true }

        composeRule.runOnIdle { assertEquals(listOf(0), openedPages) }
    }

    @Test
    fun aDocumentLoadedAfterTheFirstDrawOpensOnce() {
        setEntry()

        composeRule.runOnIdle {
            document = document()
            canAttach = true
        }

        composeRule.runOnIdle { assertEquals(listOf(0), openedPages) }
    }

    @Test
    fun aBackgroundedRouteDoesNotOpen() {
        setEntry()

        composeRule.runOnIdle {
            document = document()
            canAttach = false
        }

        composeRule.runOnIdle { assertEquals(emptyList<Int>(), openedPages) }
    }

    @Test
    fun resumeDoesNotOpenAgain() {
        setEntry()
        composeRule.runOnIdle {
            document = document()
            canAttach = true
        }
        composeRule.runOnIdle { canAttach = false }
        composeRule.runOnIdle { canAttach = true }
        composeRule.runOnIdle { document = document().copy(displayName = "Synthetic renamed") }

        composeRule.runOnIdle { assertEquals(listOf(0), openedPages) }
    }

    @Test
    fun aDocumentOpenedToBeSignedStartsOnItsLastPage() {
        setEntry(opensOnLastPage = true)

        composeRule.runOnIdle {
            document = document(pageCount = 3)
            canAttach = true
        }

        composeRule.runOnIdle { assertEquals(listOf(2), openedPages) }
    }

    @Test
    fun aDocumentWithoutAFileDoesNotOpen() {
        setEntry()

        composeRule.runOnIdle {
            document = document().copy(pdfPath = null)
            canAttach = true
        }

        composeRule.runOnIdle { assertEquals(emptyList<Int>(), openedPages) }
    }

    private fun setEntry(opensOnLastPage: Boolean = false) {
        composeRule.setContent {
            DocumentDetailPdfWorkspaceEntry(
                document = document,
                canAttach = canAttach,
                opensOnLastPage = opensOnLastPage,
                onOpen = { _, _, initialPage, _ -> openedPages += initialPage }
            )
        }
        composeRule.waitForIdle()
    }

    private fun document(pageCount: Int = 1) = DocumentDetailUiModel(
        id = 1L,
        fileName = "Synthetic.pdf",
        displayName = "Synthetic",
        formattedDate = "14 Sep 2026, 12:00",
        pageCount = pageCount,
        thumbnailUri = null,
        fileUri = "",
        ocrStatus = OcrStatus.DONE,
        extractedText = null,
        pdfPath = "synthetic.pdf"
    )
}
