package com.rafaelpaula.beamdocs.documents.ui.postscan.content

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSheetDecision
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PostScanDraftRestorationInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun manualNameAndFolderSurviveReloadAndRecreation() {
        val document = mutableStateOf(document())
        lateinit var draft: PostScanReviewDraftStates
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent { draft = rememberPostScanReviewDraftStates(document.value) }
        composeRule.runOnIdle {
            draft.name = "My manual name"
            draft.selectedFolderId = 8L
            draft.smartFolderDecision = PostScanSheetDecision.Confirmed
            document.value = document.value.copy(displayName = "Late baseline", suggestedName = "Late OCR")
        }
        composeRule.runOnIdle { assertEquals("My manual name", draft.name) }
        restoration.emulateSavedInstanceStateRestore()
        composeRule.runOnIdle {
            assertEquals("My manual name", draft.name)
            assertEquals(8L, draft.selectedFolderId)
            assertEquals(PostScanSheetDecision.Confirmed, draft.smartFolderDecision)
        }
    }

    @Test
    fun anotherDocumentStartsWithItsOwnFileName() {
        val document = mutableStateOf(document())
        lateinit var draft: PostScanReviewDraftStates
        composeRule.setContent { draft = rememberPostScanReviewDraftStates(document.value) }
        composeRule.runOnIdle { draft.name = "My manual name"; document.value = document().copy(id = 9L) }
        composeRule.runOnIdle { assertEquals("original-uuid", draft.name) }
    }

    private fun document() = DocumentDetailUiModel(id = 7L, fileName = "original-uuid.pdf",
        displayName = "original-uuid", pageCount = 1, formattedDate = "", thumbnailUri = null, fileUri = "", extractedText = null, sourceType = "import", ocrStatus = com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus.PENDING)
}
