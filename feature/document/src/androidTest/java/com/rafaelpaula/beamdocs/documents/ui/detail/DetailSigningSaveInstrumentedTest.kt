package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ComposableTarget
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import com.rafaelpaula.beamdocs.documents.ui.detail.content.rememberInPlaceSigningSession
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningSession
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningUi
import com.rafaelpaula.beamdocs.signing.ui.SelectionToolbarMode
import com.rafaelpaula.beamdocs.signing.ui.SigningAddKind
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

    /** The viewer moves to the source under the editor and back, so saved elements never show twice. */
    @Test
    fun theViewerFollowsEditingInAndOut() {
        val editing = mutableListOf<Boolean>()
        val entry = DocumentDetailSigningState()
        composeRule.setContent {
            DocumentDetailSigningEntry(
                startSigning = false,
                documentId = DocumentId,
                signing = entry,
                onCollapseOcr = {},
                onConsumed = {},
                onEditingChanged = { editing += it }
            )
        }
        composeRule.runOnIdle { entry.signingMode = true }
        composeRule.runOnIdle { entry.signingMode = false }

        composeRule.runOnIdle { assertEquals(listOf(false, true, false), editing) }
    }

    private fun setHost() {
        composeRule.setContent {
            rememberInPlaceSigningSession(
                documentId = DocumentId,
                visiblePage = 0,
                signing = signing,
                signingUi = signingUi,
                snackbarHostState = remember { SnackbarHostState() },
                onRevisionSaved = { savedDocuments += it }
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
        override fun PageOverlay(session: InPlaceSigningSession, pageIndex: Int, scale: Float) = Unit

        @Composable
        @ComposableTarget("androidx.compose.ui.UiComposable")
        override fun SourceSheetContent(session: InPlaceSigningSession, onSourceChosen: () -> Unit, modifier: Modifier) =
            Unit

        @Composable
        @ComposableTarget("androidx.compose.ui.UiComposable")
        override fun SelectionToolbar(
            session: InPlaceSigningSession,
            mode: SelectionToolbarMode,
            onChangeSignature: () -> Unit,
            modifier: Modifier
        ) =
            Unit

        @Composable
        @ComposableTarget("androidx.compose.ui.UiComposable")
        override fun ContextRow(session: InPlaceSigningSession, modifier: Modifier) = Unit
    }

    private object LoadedSession : InPlaceSigningSession {
        override val isLoading: Boolean = false
        override val isUnavailable: Boolean = false
        override val canSave: Boolean = true
        override val isSaving: Boolean = false
        override val canAddElement: Boolean = true
        override fun onPageChanged(pageIndex: Int) = Unit
        override val armedTool: SigningAddKind? = null
        override val isEditingText: Boolean = false
        override fun armTool(kind: SigningAddKind) = Unit
        override fun save() = Unit
        override fun close() = Unit
    }

    private companion object {
        const val DocumentId = 1L
    }
}
