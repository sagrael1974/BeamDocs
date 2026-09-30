package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.ui.list.home.HomeReminderSummaryBar
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderStatus
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderSummary
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The bar is Home's only entry into the due-date screen, so what it claims has to
 * be true: the first line names the total the full list shows, the second the most
 * urgent due date, and tapping it has to lead somewhere.
 */
@RunWith(AndroidJUnit4::class)
class HomeReminderSummaryBarInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun theBarAnnouncesTheFullCountOnce() {
        composeRule.setContent {
            ScannerAppTheme {
                HomeReminderSummaryBar(
                    summary = ReminderSummary(count = 7, mostUrgent = reminder(ReminderStatus.LATER)),
                    onClick = {}
                )
            }
        }

        val description = description(7, string(R.string.home_reminders_next_date, "31.08"))
        composeRule.onNodeWithContentDescription(description).assertIsDisplayed()
        composeRule.onAllNodes(hasContentDescription(description)).assertCountEquals(1)
    }

    @Test
    fun leadsIntoTheRemindersScreen() {
        var clicks = 0
        composeRule.setContent {
            ScannerAppTheme {
                HomeReminderSummaryBar(
                    summary = ReminderSummary(count = 2, mostUrgent = reminder(ReminderStatus.OVERDUE)),
                    onClick = { clicks++ }
                )
            }
        }

        val title = string(R.string.reminders_screen_title)
        composeRule.onNodeWithContentDescription(title, substring = true).performClick()

        assertEquals(1, clicks)
    }

    @Test
    fun anOverdueDueDateIsNamedInWordsWithItsDate() {
        composeRule.setContent {
            ScannerAppTheme {
                HomeReminderSummaryBar(
                    summary = ReminderSummary(count = 1, mostUrgent = reminder(ReminderStatus.OVERDUE)),
                    onClick = {}
                )
            }
        }

        val overdue = string(R.string.reminder_status_overdue)
        composeRule.onNodeWithContentDescription(description(1, "$overdue · 31.08")).assertIsDisplayed()
    }

    @Test
    fun tomorrowReadsAsAWord() {
        composeRule.setContent {
            ScannerAppTheme {
                HomeReminderSummaryBar(
                    summary = ReminderSummary(count = 1, mostUrgent = reminder(ReminderStatus.TOMORROW)),
                    onClick = {}
                )
            }
        }

        composeRule.onNodeWithContentDescription(
            description(1, string(R.string.home_reminders_next_tomorrow))
        ).assertIsDisplayed()
    }

    @Test
    fun todayReadsAsAWord() {
        composeRule.setContent {
            ScannerAppTheme {
                HomeReminderSummaryBar(
                    summary = ReminderSummary(count = 1, mostUrgent = reminder(ReminderStatus.TODAY)),
                    onClick = {}
                )
            }
        }

        composeRule.onNodeWithContentDescription(
            description(1, string(R.string.home_reminders_next_today))
        ).assertIsDisplayed()
    }

    @Test
    fun aLaterDueDateNamesItsDate() {
        composeRule.setContent {
            ScannerAppTheme {
                HomeReminderSummaryBar(
                    summary = ReminderSummary(count = 1, mostUrgent = reminder(ReminderStatus.LATER)),
                    onClick = {}
                )
            }
        }

        val expected = composeRule.activity.getString(R.string.home_reminders_next_date, "31.08")
        composeRule.onNodeWithContentDescription(description(1, expected)).assertIsDisplayed()
    }

    @Test
    fun largeCountIsAnnouncedWithoutAbbreviation() {
        composeRule.setContent {
            ScannerAppTheme {
                HomeReminderSummaryBar(
                    summary = ReminderSummary(count = 1000, mostUrgent = reminder(ReminderStatus.UPCOMING)),
                    onClick = {}
                )
            }
        }

        composeRule.onNodeWithContentDescription(
            description(1000, string(R.string.home_reminders_next_date, "31.08"))
        ).assertIsDisplayed()
    }

    private fun string(id: Int): String = composeRule.activity.getString(id)

    private fun string(id: Int, value: String): String = composeRule.activity.getString(id, value)

    private fun description(count: Int, dueLine: String): String =
        "${string(R.string.reminders_screen_title)}, " +
            "${composeRule.activity.resources.getQuantityString(
                R.plurals.cd_home_reminders_bar_count, count, count
            )}, " +
            dueLine

    private fun reminder(status: ReminderStatus) = DocumentReminderUiModel(
        reminderId = "reminder-1",
        documentId = 1L,
        title = "Invoice",
        documentName = "Invoice",
        dueDateIso = "2026-08-31",
        formattedDueDate = "31 Aug 2026",
        compactDueDate = "31.08",
        status = status
    )
}
