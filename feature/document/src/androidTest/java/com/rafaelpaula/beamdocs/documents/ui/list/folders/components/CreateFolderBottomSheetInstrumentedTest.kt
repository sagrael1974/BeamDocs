package com.rafaelpaula.beamdocs.documents.ui.list.folders.components

import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.folders.domain.model.MAX_FOLDER_NAME_LENGTH
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** When the new-folder sheet shows an error, and what it hands over. */
@RunWith(AndroidJUnit4::class)
class CreateFolderBottomSheetInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val confirmed = mutableListOf<String>()
    private var dismisses = 0

    @Test
    fun anEmptyNameShowsItsErrorOnlyOnceTheFieldLosesFocus() {
        host()
        assertErrors()
        field().performClick()
        composeRule.waitForIdle()
        assertErrors()
        // The first Tab may only leave touch mode, in which no button takes the focus.
        repeat(3) {
            if (isFocused()) {
                InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_TAB)
                composeRule.waitForIdle()
            }
        }
        assertFalse("the field kept its focus", isFocused())
        assertErrors(R.string.rename_empty_error)
        confirm().assertIsEnabled()
    }

    @Test
    fun anEmptyNameShowsItsErrorOnSubmitAndIsNotCreated() {
        host()
        field().performTextInput("   ")
        assertErrors()
        confirm().performClick()
        assertErrors(R.string.rename_empty_error)
        composeRule.runOnIdle { assertEquals(emptyList<String>(), confirmed) }
        field().performTextClearance()
        field().performTextInput(" Rachunki ")
        assertErrors()
        confirm().performClick()
        composeRule.runOnIdle {
            assertEquals(listOf("Rachunki"), confirmed)
            assertEquals(0, dismisses)
        }
    }

    @Test
    fun aTooLongNameShowsItsErrorWhileTypingAndCannotBeCreated() {
        host()
        field().performTextInput("a".repeat(MAX_FOLDER_NAME_LENGTH))
        assertErrors()
        confirm().assertIsEnabled()
        field().performTextInput("a")
        assertErrors(R.string.error_folder_name_too_long)
        confirm().assertIsNotEnabled()
        composeRule.onNode(hasText("${MAX_FOLDER_NAME_LENGTH + 1}/$MAX_FOLDER_NAME_LENGTH"), useUnmergedTree = true)
            .assertExists()
        composeRule.onNode(hasText(string(R.string.cancel)) and hasClickAction()).performClick()
        composeRule.runOnIdle {
            assertEquals(1, dismisses)
            assertEquals(emptyList<String>(), confirmed)
        }
    }

    private fun assertErrors(vararg shown: Int) {
        composeRule.waitForIdle()
        val visible = listOf(R.string.rename_empty_error, R.string.error_folder_name_too_long).filter { id ->
            composeRule.onAllNodes(hasText(string(id)), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals("shown errors", shown.map(::string), visible.map(::string))
    }

    private fun field(): SemanticsNodeInteraction = composeRule.onNode(hasSetTextAction())

    private fun isFocused(): Boolean =
        field().fetchSemanticsNode().config.getOrNull(SemanticsProperties.Focused) == true

    private fun confirm(): SemanticsNodeInteraction =
        composeRule.onNode(hasText(string(R.string.smart_create_folder)) and hasClickAction())

    private fun string(id: Int): String = composeRule.activity.getString(id)

    private fun host() {
        composeRule.setContent {
            ScannerAppTheme {
                BeamScreenTheme(BeamScreen.Folders) {
                    CreateFolderBottomSheet(onDismiss = { dismisses++ }, onConfirm = { confirmed += it })
                }
            }
        }
        composeRule.waitForIdle()
    }
}
