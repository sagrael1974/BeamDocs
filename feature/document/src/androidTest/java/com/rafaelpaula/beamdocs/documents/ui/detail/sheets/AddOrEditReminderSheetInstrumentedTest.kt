package com.rafaelpaula.beamdocs.documents.ui.detail.sheets

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailReminderStatus
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailReminderUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.labelRes
import com.rafaelpaula.beamdocs.documents.ui.detail.hostedDocument
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** What the reminder sheet does without a date, with a passed option, and on Save, Delete and Cancel. */
@RunWith(AndroidJUnit4::class)
class AddOrEditReminderSheetInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val saved = mutableListOf<DetailReminderDraft>()
    private val deleted = mutableListOf<DocumentDetailReminderUiModel>()
    private var dismisses = 0

    @Test
    fun withoutADateSaveIsDisabledAndNoOptionIsOffered() {
        host(reminder = null)
        button(R.string.reminder_save).assertIsDisplayed().assertIsNotEnabled()
        composeRule.onNode(hasText(string(R.string.reminder_options_require_date))).performScrollTo().assertIsDisplayed()
        DocumentReminderOption.entries.forEach { assertAbsent(it.labelRes()) }
        assertAbsent(R.string.reminder_delete)
        button(R.string.cancel).performClick()
        composeRule.runOnIdle { assertCalls(dismisses = 1) }
    }

    @Test
    fun theDateRowAndTheTimeRowEachOpenTheirPicker() {
        host(reminder = null)
        listOf(R.string.reminder_due_date_label, R.string.reminder_time_label).forEach { row ->
            assertAbsent(R.string.confirm)
            button(row).performScrollTo().performClick()
            composeRule.onNode(hasText(string(R.string.confirm))).assertHasClickAction()
            composeRule.onAllNodes(hasText(string(R.string.cancel)) and hasClickAction()).onLast().performClick()
            composeRule.waitForIdle()
        }
        composeRule.runOnIdle { assertCalls() }
    }

    @Test
    fun aPassedOptionStaysVisibleAndDisabledAndSaveHandsOverTheDraft() {
        val reminder = reminder()
        host(reminder)
        listOf(DocumentReminderOption.THREE_DAYS, DocumentReminderOption.SEVEN_DAYS).forEach { passed ->
            composeRule.onNode(
                hasText(string(passed.labelRes())) and hasText(string(R.string.reminder_option_unavailable)) and hasClickAction()
            ).performScrollTo().assertIsDisplayed().assertIsNotEnabled()
        }
        button(DocumentReminderOption.NONE.labelRes()).performScrollTo().assertIsEnabled().performClick()
        button(R.string.reminder_save).assertIsDisplayed().assertIsEnabled().performClick()
        composeRule.runOnIdle {
            assertCalls(
                saved = listOf(
                    DetailReminderDraft(
                        existingReminderId = reminder.reminderId,
                        dueDate = reminder.dueDateIso,
                        reminderTime = "10:30",
                        reminderOption = DocumentReminderOption.NONE,
                        source = DocumentReminderSource.MANUAL
                    )
                )
            )
        }
    }

    @Test
    fun deleteHandsOverTheReminderOnce() {
        val reminder = reminder()
        host(reminder)
        button(R.string.reminder_delete).performScrollTo().assertIsDisplayed().performClick()
        composeRule.runOnIdle { assertCalls(deleted = listOf(reminder)) }
    }

    private fun assertCalls(
        saved: List<DetailReminderDraft> = emptyList(),
        deleted: List<DocumentDetailReminderUiModel> = emptyList(),
        dismisses: Int = 0
    ) {
        assertEquals("saved", saved, this.saved)
        assertEquals("deleted", deleted, this.deleted)
        assertEquals("dismisses", dismisses, this.dismisses)
    }

    /** Due in two days: the same-day moment is ahead, the three- and seven-day moments have passed. */
    private fun reminder() = DocumentDetailReminderUiModel(
        reminderId = "reminder-1",
        dueDateIso = LocalDate.now().plusDays(2).toString(),
        formattedDueDate = "",
        reminderTimeIso = "10:30",
        reminderOption = DocumentReminderOption.SAME_DAY,
        source = DocumentReminderSource.MANUAL,
        createdAt = 1L,
        status = DocumentDetailReminderStatus.Scheduled
    )

    private fun button(id: Int): SemanticsNodeInteraction = composeRule.onNode(hasText(string(id)) and hasClickAction())

    private fun assertAbsent(id: Int) =
        assertEquals(string(id), 0, composeRule.onAllNodes(hasText(string(id))).fetchSemanticsNodes().size)

    private fun string(id: Int): String = composeRule.activity.getString(id)

    private fun host(reminder: DocumentDetailReminderUiModel?) {
        composeRule.setContent {
            ScannerAppTheme {
                BeamScreenTheme(BeamScreen.Detail) {
                    AddOrEditReminderSheet(
                        document = hostedDocument().copy(reminder = reminder),
                        onDismiss = { dismisses++ },
                        onDelete = { deleted += it },
                        onSave = { saved += it }
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }
}
