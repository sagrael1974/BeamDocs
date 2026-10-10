package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardCallbacks
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardPresentation
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.HomeDocumentCard
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderStatus
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The card menu used to offer "add" whether or not the document already had a due date, so the one
 * entry point promised something the sheet behind it would not do. These tests pin the two states
 * apart: nothing scheduled offers adding, a scheduled date offers editing and removing it.
 */
@RunWith(AndroidJUnit4::class)
class DocumentCardReminderMenuInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val addLabel: String
        get() = composeRule.activity.getString(R.string.reminder_sheet_title)

    private val editLabel: String
        get() = composeRule.activity.getString(R.string.reminder_edit_title)

    private val deleteLabel: String
        get() = composeRule.activity.getString(R.string.reminder_delete)

    @Test
    fun withoutAReminderTheMenuOffersAddingOne() {
        val actions = mutableListOf<DocumentsAction>()
        composeRule.setContent { CardScene(reminder = null, onAction = actions::add) }

        openMenu()

        composeRule.onNodeWithText(addLabel).assertIsDisplayed()
        composeRule.onNodeWithText(editLabel).assertDoesNotExist()
        composeRule.onNodeWithText(deleteLabel).assertDoesNotExist()

        composeRule.onNodeWithText(addLabel).performClick()
        assertEquals(listOf(DocumentsAction.AddReminderClick(DOCUMENT_ID, thumbnailUri = null)), actions)
    }

    @Test
    fun withAReminderTheMenuOffersEditingAndRemovingIt() {
        val actions = mutableListOf<DocumentsAction>()
        composeRule.setContent { CardScene(reminder = reminder(), onAction = actions::add) }

        openMenu()

        composeRule.onNodeWithText(editLabel).assertIsDisplayed()
        composeRule.onNodeWithText(deleteLabel).assertIsDisplayed()
        composeRule.onNodeWithText(addLabel).assertDoesNotExist()

        composeRule.onNodeWithText(editLabel).performClick()
        assertEquals(listOf(DocumentsAction.AddReminderClick(DOCUMENT_ID, thumbnailUri = null)), actions)
    }

    /** Removing is a request, not the deletion: the route still has to confirm it. */
    @Test
    fun removingAReminderAsksTheRouteToConfirm() {
        val actions = mutableListOf<DocumentsAction>()
        val reminder = reminder()
        composeRule.setContent { CardScene(reminder = reminder, onAction = actions::add) }

        openMenu()
        composeRule.onNodeWithText(deleteLabel).performClick()

        assertEquals(listOf(DocumentsAction.DeleteReminderClick(reminder)), actions)
    }

    /**
     * The due-date screen is not `DocumentsRoute`: it has no move sheet, no share
     * plumbing and no delete dialog. Every entry the menu offers there has to be one
     * that screen can actually carry out.
     */
    @Test
    fun onTheRemindersScreenTheMenuOffersOnlyTheDueDateActions() {
        composeRule.setContent {
            CardScene(
                reminder = reminder(),
                onAction = {},
                presentation = DocumentCardPresentation.RemindersList
            )
        }

        openMenu()

        composeRule.onNodeWithText(editLabel).assertIsDisplayed()
        composeRule.onNodeWithText(deleteLabel).assertIsDisplayed()
        listOf(
            R.string.action_sign_now,
            R.string.detail_action_move_short,
            R.string.action_add_to_favorites,
            R.string.action_share,
            R.string.action_delete
        ).forEach { labelRes ->
            composeRule
                .onNodeWithText(composeRule.activity.getString(labelRes))
                .assertDoesNotExist()
        }
    }

    private fun openMenu() {
        composeRule
            .onNodeWithContentDescription(
                composeRule.activity.getString(R.string.cd_document_options),
                useUnmergedTree = true
            )
            .performClick()
    }

    @Composable
    private fun CardScene(
        reminder: DocumentReminderUiModel?,
        onAction: (DocumentsAction) -> Unit,
        presentation: DocumentCardPresentation = DocumentCardPresentation.Standard
    ) {
        ScannerAppTheme {
            HomeDocumentCard(
                document = document(),
                callbacks = DocumentCardCallbacks(
                    onClick = {},
                    onLongClick = {},
                    onAction = onAction
                ),
                reminder = reminder,
                presentation = presentation
            )
        }
    }

    private fun reminder() = DocumentReminderUiModel(
        reminderId = "reminder-1",
        documentId = DOCUMENT_ID,
        title = "invoice",
        documentName = "invoice",
        dueDateIso = "2026-09-30",
        formattedDueDate = "30. Sep 2026",
        compactDueDate = "30.09",
        status = ReminderStatus.UPCOMING
    )

    private fun document() = DocumentUiModel(
        id = DOCUMENT_ID,
        fileName = "invoice.pdf",
        displayName = "invoice",
        formattedDate = "1. Jan 2026",
        pageCount = 3,
        thumbnailUri = null,
        fileUri = "file:///invoice.pdf",
        formattedSize = "1 MB",
        ocrStatus = OcrStatus.DONE,
        extractedText = null,
        folderName = "Taxes",
        folderId = 7L
    )

    private companion object {
        const val DOCUMENT_ID = 1L
    }
}
