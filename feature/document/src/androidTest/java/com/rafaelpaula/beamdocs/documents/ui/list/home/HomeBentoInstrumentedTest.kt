package com.rafaelpaula.beamdocs.documents.ui.list.home

import android.content.Context
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListItem
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListRelativeDay
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListTestTags
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderStatus
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderSummary
import java.time.LocalDate
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Start's bento tiles (step 2 slice 2.2), synthetic data only. AC2: each tile's tap reaches its one
 * entry and `Na tym telefonie` has no action; AC3: the due-date tile writes and speaks the most urgent
 * date in the document card's words; the two new plurals read whole in Polish and German.
 */
@RunWith(AndroidJUnit4::class)
class HomeBentoInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val events = mutableListOf<String>()

    @Test
    fun eachTileReachesItsOwnEntryAndTheTotalHasNoAction() {
        composeRule.setContent { Scene(data()) }

        composeRule.onNodeWithTag(DocumentListTestTags.HomeTileLastScan).performClick()
        composeRule.onNodeWithTag(DocumentListTestTags.HomeTileDueDates).performClick()
        composeRule.onNodeWithTag(DocumentListTestTags.HomeTileUnfiled).performClick()
        composeRule.onNodeWithTag(DocumentListTestTags.HomeTileOnThisPhone)
            .assertHasNoClickAction()
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Role))

        composeRule.runOnIdle { assertEquals(listOf("scan:40", "due", "unfiled"), events) }
    }

    @Test
    fun inertTilesTakeNoTap() {
        composeRule.setContent { Scene(data(), interactive = false) }

        listOf(DocumentListTestTags.HomeTileLastScan, DocumentListTestTags.HomeTileDueDates, DocumentListTestTags.HomeTileUnfiled)
            .forEach { composeRule.onNodeWithTag(it).assertHasNoClickAction() }
    }

    @Test
    fun dueTileWritesAndSpeaksTheMostUrgentDateInTheCardsWords() {
        val cases = listOf(
            reminder(ReminderStatus.OVERDUE, "28.11", "28 Nov 2026"),
            reminder(ReminderStatus.TODAY, "30.11", "30 Nov 2026"),
            reminder(ReminderStatus.TOMORROW, "01.12", "1 Dec 2026"),
            reminder(ReminderStatus.LATER, "03.01.27", "3 Jan 2027")
        )
        var current by androidx.compose.runtime.mutableStateOf(cases.first())
        composeRule.setContent { Scene(data(dueDates = ReminderSummary(count = 3, mostUrgent = current))) }
        val title = string(R.string.home_tile_due_dates)
        val count = composeRule.activity.resources.getQuantityString(R.plurals.cd_home_reminders_bar_count, 3, 3)
        cases.forEach { reminder ->
            composeRule.runOnIdle { current = reminder }
            val (visible, spoken) = when (reminder.status) {
                ReminderStatus.OVERDUE -> {
                    val label = string(R.string.reminder_status_overdue)
                    "$label · ${reminder.compactDueDate}" to "$label, ${reminder.formattedDueDate}"
                }
                ReminderStatus.TODAY -> string(R.string.reminder_status_today) to reminder.formattedDueDate
                ReminderStatus.TOMORROW -> string(R.string.reminder_status_tomorrow) to reminder.formattedDueDate
                else -> reminder.compactDueDate to reminder.formattedDueDate
            }
            val tile = composeRule.onNodeWithTag(DocumentListTestTags.HomeTileDueDates)
            tile.assertHasClickAction()
            tile.assert(
                SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("$title, $count, $spoken"))
            )
            // Overdue reads on its own line under the count; every other date follows the count.
            val line = if (reminder.status == ReminderStatus.OVERDUE) visible else "3 $visible"
            composeRule.onNodeWithText(line, useUnmergedTree = true).assertExists()
        }
    }

    @Test
    fun theNewPluralsReadWholeWithTheNumberOnceInPolishAndGerman() {
        val expected = mapOf(
            Locale.forLanguageTag("pl") to listOf(
                1 to ("1 dokument" to "1 dokument bez folderu"),
                2 to ("2 dokumenty" to "2 dokumenty bez folderu"),
                5 to ("5 dokumentów" to "5 dokumentów bez folderu")
            ),
            Locale.GERMAN to listOf(
                1 to ("1 Dokument" to "1 Dokument ohne Ordner"),
                2 to ("2 Dokumente" to "2 Dokumente ohne Ordner"),
                5 to ("5 Dokumente" to "5 Dokumente ohne Ordner")
            )
        )
        var locale by androidx.compose.runtime.mutableStateOf(Locale.forLanguageTag("pl"))
        var n by androidx.compose.runtime.mutableStateOf(1)
        composeRule.setContent {
            val context = localized(composeRule.activity, locale)
            CompositionLocalProvider(
                LocalContext provides context,
                LocalConfiguration provides context.resources.configuration
            ) {
                Scene(data(latestScan = null, dueDates = null, documentCount = n, unfiledCount = n))
            }
        }
        expected.forEach { (chosen, cases) ->
            cases.forEach { (count, labels) ->
                composeRule.runOnIdle { locale = chosen; n = count }
                val phoneTitle = localized(composeRule.activity, chosen).getString(R.string.home_tile_on_this_phone)
                composeRule.onNodeWithTag(DocumentListTestTags.HomeTileOnThisPhone).assert(
                    SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("$phoneTitle, ${labels.first}"))
                )
                composeRule.onNodeWithTag(DocumentListTestTags.HomeTileUnfiled, useUnmergedTree = false)
                    .assert(hasText(labels.second))
                // The count and its noun are one bold span inside the one sentence.
                val sentence = composeRule.onNodeWithText(labels.second, useUnmergedTree = true)
                    .fetchSemanticsNode().config[SemanticsProperties.Text].single()
                val bold = sentence.spanStyles.single { it.item.fontWeight == androidx.compose.ui.text.font.FontWeight.Bold }
                assertEquals("$chosen $count bold span", labels.first, sentence.text.substring(bold.start, bold.end))
            }
        }
    }

    @Composable
    private fun Scene(data: HomeBentoData, interactive: Boolean = true) {
        ScannerAppTheme {
            HomeBento(
                data = data,
                actions = HomeBentoActions(
                    interactive = interactive,
                    onLatestScanClick = { events += "scan:${it.document.id}" },
                    onDueDatesClick = { events += "due" },
                    onUnfiledClick = { events += "unfiled" }
                ),
                modifier = Modifier.width(360.dp)
            )
        }
    }

    private fun string(id: Int): String = composeRule.activity.getString(id)

    private fun localized(base: Context, locale: Locale): Context =
        base.createConfigurationContext(Configuration(base.resources.configuration).apply { setLocale(locale) })

    private fun data(
        latestScan: HomeLatestScan? = HomeLatestScan(
            document = DocumentUiModel(
                id = 40L,
                fileName = "scan.pdf",
                displayName = "Synthetic scan",
                formattedDate = "",
                pageCount = 2,
                thumbnailUri = null,
                fileUri = "",
                formattedSize = "",
                ocrStatus = OcrStatus.NONE,
                extractedText = null
            ),
            day = DocumentListItem.DateAddedHeader(LocalDate.of(2026, 11, 30), DocumentListRelativeDay.Today)
        ),
        dueDates: ReminderSummary? = ReminderSummary(count = 2, mostUrgent = reminder(ReminderStatus.TODAY, "30.11", "30 Nov 2026")),
        documentCount: Int = 12,
        unfiledCount: Int = 3
    ) = HomeBentoData(latestScan, dueDates, documentCount, unfiledCount)

    private fun reminder(status: ReminderStatus, compact: String, formatted: String) = DocumentReminderUiModel(
        reminderId = "r-$status",
        documentId = 1L,
        title = "Synthetic reminder",
        documentName = "",
        dueDateIso = "2026-11-30",
        formattedDueDate = formatted,
        compactDueDate = compact,
        status = status
    )
}
