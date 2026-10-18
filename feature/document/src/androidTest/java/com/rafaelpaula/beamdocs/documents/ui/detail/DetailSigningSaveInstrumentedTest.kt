package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ComposableTarget
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailContentActions
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailContentHolders
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailContentState
import com.rafaelpaula.beamdocs.documents.ui.detail.content.rememberInPlaceSigningSession
import com.rafaelpaula.beamdocs.documents.ui.viewer.rememberDocumentViewerState
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerUiState
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningSession
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * The real Detail signing host: editing ends with a save only when the session reports one that
 * succeeded, and that save stays on the same document.
 */
class DetailSigningSaveInstrumentedTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val signing = DocumentDetailSigningState().apply { signingMode = true }
    private val savedDocuments = mutableListOf<Long>()
    private val signingUi = RecordingSigningUi()

    @Test
    fun aSessionThatHasNotSavedKeepsEditing() {
        setHost()

        composeRule.runOnIdle {
            assertTrue("editing while nothing was saved", signing.signingMode)
            assertTrue(savedDocuments.isEmpty())
        }
    }

    @Test
    fun aSuccessfulSaveLeavesEditingOnTheSameDocument() {
        setHost()

        composeRule.runOnIdle { signingUi.onRevisionSaved(DocumentId) }

        composeRule.runOnIdle {
            assertFalse("editing after a save", signing.signingMode)
            assertEquals(listOf(DocumentId), savedDocuments)
        }
    }

    @Test
    fun leavingWithoutSavingReportsNoSave() {
        setHost()

        composeRule.runOnIdle { signingUi.onExit() }

        composeRule.runOnIdle {
            assertFalse(signing.signingMode)
            assertTrue(savedDocuments.isEmpty())
        }
    }

    private fun setHost() {
        composeRule.setContent {
            val holders = DocumentDetailContentHolders(
                viewerState = rememberDocumentViewerState(),
                signing = signing,
                overlays = remember { DocumentDetailOverlayState() },
                snackbarHostState = remember { SnackbarHostState() }
            )
            rememberInPlaceSigningSession(
                state = contentState,
                holders = holders,
                signingUi = signingUi,
                actions = DocumentDetailContentActions(
                    onSharePress = {},
                    onRevisionSaved = { savedDocuments += it },
                    onAction = {}
                )
            )
        }
        composeRule.waitForIdle()
    }

    /** Records the callbacks the host hands the session, so a test can play the session's part. */
    private class RecordingSigningUi : InPlaceSigningUi {
        var onExit: () -> Unit = {}
        var onRevisionSaved: (Long) -> Unit = {}

        @Composable
        @ComposableTarget("androidx.compose.ui.UiComposable")
        override fun rememberSession(
            documentId: Long,
            currentPageIndex: Int?,
            snackbarHostState: SnackbarHostState,
            onExit: () -> Unit,
            onRevisionSaved: (Long) -> Unit
        ): InPlaceSigningSession {
            this.onExit = onExit
            this.onRevisionSaved = onRevisionSaved
            return LoadedSession
        }

        @Composable
        @ComposableTarget("androidx.compose.ui.UiComposable")
        override fun PageOverlay(session: InPlaceSigningSession, pageIndex: Int, onChangeSignature: () -> Unit) = Unit

        @Composable
        @ComposableTarget("androidx.compose.ui.UiComposable")
        override fun SourceSheetContent(session: InPlaceSigningSession, modifier: Modifier) = Unit

        @Composable
        @ComposableTarget("androidx.compose.ui.UiComposable")
        override fun ActionBar(session: InPlaceSigningSession, modifier: Modifier) = Unit
    }

    private object LoadedSession : InPlaceSigningSession {
        override val isLoading: Boolean = false
        override val hasSignature: Boolean = true
        override val isUnavailable: Boolean = false
        override fun onPageChanged(pageIndex: Int) = Unit
    }

    private companion object {
        const val DocumentId = 1L

        val contentState = DocumentDetailContentState(
            document = DocumentDetailUiModel(
                id = DocumentId,
                fileName = "Synthetic.pdf",
                displayName = "Synthetic",
                formattedDate = "14 Sep 2026, 12:00",
                pageCount = 1,
                thumbnailUri = null,
                fileUri = "",
                ocrStatus = OcrStatus.DONE,
                extractedText = null
            ),
            previewPdfState = PdfViewerUiState(pageCount = 1),
            ocrText = null,
            isPreparingShare = false,
            isSmartSuggestionHandled = true,
            detailChromeVisible = true,
            detailChromeAlpha = 1f
        )
    }
}
