package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.ui.list.home.HomeReminderSummaryBar
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderStatus
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The bar is Home's only entry into the due-date screen, so what it claims has to
 * be true: the number is the total of active due dates, not the size of the capped
 * home preview list, and tapping it has to lead somewhere.
 */
@RunWith(AndroidJUnit4::class)
class HomeReminderSummaryBarInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun showsTheFullActiveCountNotThePreviewSize() {
        composeRule.setContent {
            ScannerAppTheme {
                HomeReminderSummaryBar(
                    activeCount = 7,
                    nextReminder = reminder(),
                    onClick = {}
                )
            }
        }

        composeRule.onNodeWithText("7").assertIsDisplayed()
    }

    @Test
    fun leadsIntoTheRemindersScreen() {
        var clicks = 0
        composeRule.setContent {
            ScannerAppTheme {
                HomeReminderSummaryBar(
                    activeCount = 2,
                    nextReminder = reminder(),
                    onClick = { clicks++ }
                )
            }
        }

        val title = composeRule.activity.getString(R.string.reminders_screen_title)
        composeRule.onNodeWithContentDescription(title, substring = true).performClick()

        assertEquals(1, clicks)
    }

    @Test
    fun namesTheNextDueDateAndItsStatus() {
        composeRule.setContent {
            ScannerAppTheme {
                HomeReminderSummaryBar(
                    activeCount = 1,
                    nextReminder = reminder(),
                    onClick = {}
                )
            }
        }

        val overdue = composeRule.activity.getString(R.string.reminder_status_overdue)
        composeRule.onNodeWithText("$overdue · 31.08").assertIsDisplayed()
    }

    private fun reminder() = DocumentReminderUiModel(
        reminderId = "reminder-1",
        documentId = 1L,
        title = "Invoice",
        documentName = "Invoice",
        dueDateIso = "2026-08-31",
        formattedDueDate = "31 Aug 2026",
        compactDueDate = "31.08",
        status = ReminderStatus.OVERDUE
    )
}
