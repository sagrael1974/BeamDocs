package com.rafaelpaula.beamdocs.documents.ui.viewer

import androidx.activity.ComponentActivity
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentViewerUiState
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentViewerEvent.CollapseOcr
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentViewerEvent.ShowOcr
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DocumentViewerInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun ocrPanelRendersAndCollapses() {
        composeRule.setContent { DocumentViewerTestScene() }

        composeRule.onNodeWithTag(WorkspaceActionTag).performTouchInput { click() }
        composeRule.mainClock.advanceTimeBy(1_000L)

        composeRule.onNodeWithTag(OcrPanelFocusTag)
            .assertExists()

        composeRule.onAllNodesWithTag(WorkspaceActionTag)
            .assertCountEquals(0)

        composeRule.onNodeWithTag(OcrPanelActionTag).performTouchInput { click() }
        composeRule.mainClock.advanceTimeBy(1_000L)

        composeRule.onNodeWithTag(WorkspaceActionTag)
            .assertExists()
    }
}

@Composable
private fun DocumentViewerTestScene() {
    val viewerState = rememberDocumentViewerState()
    val ocrActionFocusRequester = remember { FocusRequester() }
    val ocrPanelFocusRequester = remember { FocusRequester() }
    DocumentViewer(
        state = DocumentViewerUiState(panelPosition = viewerState.panelPosition),
        viewerState = viewerState,
        ocrActionFocusRequester = ocrActionFocusRequester,
        ocrPanel = { _, _, dragHandleModifier ->
            Surface(
                modifier = Modifier
                    .then(dragHandleModifier)
                    .focusRequester(ocrPanelFocusRequester)
                    .focusable()
                    .testTag(OcrPanelFocusTag)
            ) {
                Button(
                    onClick = { viewerState.onEvent(CollapseOcr) },
                    modifier = Modifier.testTag(OcrPanelActionTag)
                ) {
                    Text("Close OCR")
                }
            }
        },
        content = { isOcrPanelOpen ->
            Button(
                onClick = { viewerState.onEvent(ShowOcr) },
                modifier = Modifier
                    .focusRequester(ocrActionFocusRequester)
                    .then(
                        if (isOcrPanelOpen) {
                            Modifier
                        } else {
                            Modifier.testTag(WorkspaceActionTag)
                        }
                    )
            ) {
                Text("Open OCR")
            }
        }
    )
}

private const val WorkspaceActionTag = "workspace_action"
private const val OcrPanelActionTag = "ocr_panel_action"
private const val OcrPanelFocusTag = "ocr_panel_focus"
