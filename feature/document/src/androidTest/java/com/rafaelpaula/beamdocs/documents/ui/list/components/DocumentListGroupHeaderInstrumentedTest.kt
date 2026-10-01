package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDayFormat
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListItem
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListRelativeDay
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A screen reader hears the day and its weekday as `Heute, Donnerstag`, never the slash. */
@RunWith(AndroidJUnit4::class)
class DocumentListGroupHeaderInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun todayHeadingIsSpokenWithoutTheSlash() {
        val day = LocalDate.of(2026, 10, 1)
        composeRule.setContent {
            ScannerAppTheme {
                DocumentListGroupHeader(header = DocumentListItem.DateAddedHeader(day, DocumentListRelativeDay.Today))
            }
        }
        val activity = composeRule.activity
        val locale = activity.resources.configuration.locales[0]
        val spoken = activity.getString(R.string.document_list_today) + ", " + DocumentDayFormat.weekday(day, locale)

        composeRule.onNodeWithContentDescription(spoken)
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    }
}
