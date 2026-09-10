package com.rafaelpaula.beamdocs.documents.ui.list.home.card

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderStatus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * An overdue pill says so in words. Neither the state nor the date may disappear behind an
 * ellipsis when the card is narrow and the text large; a screen reader hears both.
 */
@RunWith(AndroidJUnit4::class)
class DocumentReminderPillInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun aRoomyCardShowsStateAndDateOnOneLine() {
        composeRule.setContent { PillScene(width = 360.dp, fontScale = 1f) }

        val line = "${overdue()} · $COMPACT_DATE"
        composeRule.onNodeWithText(line, useUnmergedTree = true).assertIsDisplayed()
        assertNoOverflow(composeRule.onNodeWithText(line, useUnmergedTree = true))
    }

    @Test
    fun aNarrowCardWithLargeTextKeepsStateAndDateWhole() {
        composeRule.setContent { PillScene(width = 140.dp, fontScale = 2f) }

        // Substring lookups: stacked, these are two nodes; forced onto one line, both resolve to
        // the single clipped node, so the overflow check - not the lookup - is what fails.
        val state = composeRule.onNodeWithText(overdue(), substring = true, useUnmergedTree = true)
        val date = composeRule.onNodeWithText(COMPACT_DATE, substring = true, useUnmergedTree = true)
        state.assertIsDisplayed()
        date.assertIsDisplayed()
        assertNoOverflow(state)
        assertNoOverflow(date)
    }

    @Test
    fun aScreenReaderHearsTheStateAndTheFullDate() {
        composeRule.setContent { PillScene(width = 360.dp, fontScale = 1f) }

        composeRule
            .onNodeWithContentDescription("${overdue()}, $FULL_DATE", useUnmergedTree = true)
            .assertExists()
    }

    private fun overdue(): String = composeRule.activity.getString(R.string.reminder_status_overdue)

    /**
     * `hasVisualOverflow` is not usable here: a wrap-content `Text` lays its paragraph out at the
     * incoming max width, so `didOverflowWidth` reads true for a line that fits (measured on A065:
     * 291 px of text in a 850 px paragraph). What "cut" means is checked directly instead - no
     * ellipsized line, no line reaching past the laid-out width, nothing clipped vertically.
     */
    private fun assertNoOverflow(node: SemanticsNodeInteraction) {
        val layouts = mutableListOf<TextLayoutResult>()
        node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        val layout = layouts.single()
        val cutLine = (0 until layout.lineCount).firstOrNull { line ->
            layout.isLineEllipsized(line) || layout.getLineRight(line) > layout.size.width + 0.5f
        }
        assertNull("text was cut on line $cutLine of ${layout.layoutInput.text}", cutLine)
        assertFalse("text was cut vertically", layout.didOverflowHeight)
    }

    @Composable
    private fun PillScene(width: Dp, fontScale: Float) {
        val density = LocalDensity.current.density
        ScannerAppTheme {
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                Box(modifier = Modifier.width(width)) {
                    DocumentMetadataIndicators(
                        folderName = "Folder",
                        isUnfiled = false,
                        unfiledNeedsAttention = false,
                        reminder = overdueReminder(),
                        isFavorite = false,
                        isSignedCopy = false
                    )
                }
            }
        }
    }

    private fun overdueReminder() = DocumentReminderUiModel(
        reminderId = "reminder-1",
        documentId = 1L,
        title = "Invoice",
        documentName = "Invoice",
        dueDateIso = "2025-08-30",
        formattedDueDate = FULL_DATE,
        compactDueDate = COMPACT_DATE,
        status = ReminderStatus.OVERDUE
    )

    private companion object {
        const val COMPACT_DATE = "30.08.25"
        const val FULL_DATE = "30 Aug 2025"
    }
}
