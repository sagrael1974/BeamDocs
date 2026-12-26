package com.rafaelpaula.beamdocs.signatures.ui

import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The text panel's own field (`wypelnij-b-okna`, criterion 2): it opens with the cursor at the end, the
 * keyboard's Done applies, an empty text cannot be applied and a rotation keeps what was typed. Its
 * height is what the page loses while typing, so it has a limit at normal text size.
 */
@RunWith(AndroidJUnit4::class)
class SigningTextDraftPanelInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val restoration = StateRestorationTester(composeRule)
    private var applied by mutableIntStateOf(0)

    @Test
    fun theFieldOpensWithTheCursorAtTheEnd() {
        show("Anna")

        assertEquals(TextRange(4), selection())
        field().performTextInput("B")
        assertEquals("AnnaB", typed())
    }

    @Test
    fun theLabelIsStillAnnouncedWithTheField() {
        show("Anna")

        val texts = field().fetchSemanticsNode().config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }
        assertEquals(listOf(string(R.string.stamp_dialog_field)), texts)
    }

    @Test
    fun theKeyboardsDoneAppliesAndAnEmptyTextDoesNot() {
        show("Anna")
        done().assertIsEnabled()

        field().performTextClearance()
        done().assertIsNotEnabled()
        field().performImeAction()
        composeRule.runOnIdle { assertEquals("applied an empty text", 0, applied) }

        field().performTextInput("Ewa")
        field().performImeAction()
        composeRule.runOnIdle { assertEquals(1, applied) }
    }

    @Test
    fun aRotationKeepsTheText() {
        show("Anna")
        field().performTextInput(" B")

        restoration.emulateSavedInstanceStateRestore()

        assertEquals("Anna B", typed())
        assertEquals(TextRange(6), selection())
    }

    /** It was 146 dp before Redesign B, measured on the same emulator; the limit is 24 dp more. */
    @Test
    fun thePanelLeavesThePageItsRoom() {
        show("Anna")

        val height = composeRule.onNodeWithTag(SigningTextDraftPanelTag).getUnclippedBoundsInRoot().height
        Log.i("OknaB", "text panel height $height")
        assertTrue("panel $height", height <= 170.dp)
    }

    private fun show(initial: String) {
        restoration.setContent {
            // The session holds the text in the app and survives a rotation there.
            var text by rememberSaveable { mutableStateOf(initial) }
            ScannerAppTheme {
                BeamScreenTheme(BeamScreen.Detail) {
                    CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1f)) {
                        Box(Modifier.width(372.dp)) {
                            SigningTextDraftPanel(
                                draft = SigningTextDraft(SigningTextDraft.Target.Existing(2L), TextStampKind.Text, text),
                                actions = SigningTextDraftActions(
                                    onOpen = {},
                                    onTextChange = { text = it },
                                    onMove = {},
                                    onApply = { applied++ },
                                    onCancel = {}
                                )
                            )
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun string(id: Int): String = composeRule.activity.getString(id)
    private fun field() = composeRule.onNode(hasSetTextAction())
    private fun done() = composeRule.onNode(hasText(string(R.string.fill_sign_done)) and hasClickAction())
    private fun typed(): String = field().fetchSemanticsNode().config[SemanticsProperties.EditableText].text
    private fun selection(): TextRange = field().fetchSemanticsNode().config[SemanticsProperties.TextSelectionRange]
}
