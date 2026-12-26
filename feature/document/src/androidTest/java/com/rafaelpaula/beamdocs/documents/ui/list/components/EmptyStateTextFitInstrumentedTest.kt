package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * `puste-stany-b`, criterion 4: every title and action label of the shared empty state, in the
 * narrowest column it gets on a 360 dp phone (Terminy: 16 dp page and 32 dp block padding a side).
 * No word breaks at 100% in the eight languages; at 200% (Polish, German) none breaks and no text is cut.
 */
@RunWith(AndroidJUnit4::class)
class EmptyStateTextFitInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var language by mutableStateOf("en")
    private var scale by mutableFloatStateOf(1f)
    private var title by mutableStateOf(TITLES.first())

    @Test
    fun noTitleOrLabelBreaksInsideAWordOrIsCut() {
        composeRule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.Locales(LocaleList(language))) {
                DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(scale)) {
                    ScannerAppTheme {
                        BeamScreenTheme(BeamScreen.Folders) {
                            EmptyStateBlock(title = stringResource(title), modifier = Modifier.width(COLUMN)) {
                                LABELS.forEach { EmptyStateTonalAction(label = stringResource(it), onClick = {}) }
                                PRIMARY_LABELS.forEach {
                                    EmptyStatePrimaryAction(label = stringResource(it), icon = BeamIcons.Scan, onClick = {})
                                }
                            }
                        }
                    }
                }
            }
        }
        val cells = LANGUAGES.map { it to 1f } + listOf("pl" to 2f, "de" to 2f)
        val failures = mutableListOf<String>()
        cells.forEach { (tag, fontScale) ->
            TITLES.forEach { id ->
                composeRule.runOnIdle { language = tag; scale = fontScale; title = id }
                composeRule.waitForIdle()
                val nodes = composeRule.onAllNodes(HAS_TEXT, useUnmergedTree = true).fetchSemanticsNodes()
                assertEquals("$tag: texts", 1 + LABELS.size + PRIMARY_LABELS.size, nodes.size)
                nodes.forEach { node -> failures += problems(node).map { "$tag ${(fontScale * 100).toInt()}%: $it" } }
            }
        }
        assertEquals(emptyList<String>(), failures.distinct())
    }

    private fun problems(node: SemanticsNode): List<String> {
        val text = node.config[SemanticsProperties.Text].joinToString("")
        val layout = mutableListOf<TextLayoutResult>()
            .also { node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(it) }
            .single()
        val broken = (0 until layout.lineCount - 1).map { layout.getLineEnd(it) }
            .filterNot { text[it - 1].isWhitespace() || text[it - 1] == '-' }
        val cut = layout.multiParagraph.height > node.size.height + 1f
        return listOfNotNull(
            "\"$text\" breaks inside a word at $broken".takeIf { broken.isNotEmpty() },
            "\"$text\" is cut".takeIf { cut }
        )
    }

    private companion object {
        val COLUMN = (360 - 2 * 16 - 2 * 32).dp
        val LANGUAGES = listOf("en", "de", "es", "fr", "it", "nl", "pl", "pt")
        val HAS_TEXT = SemanticsMatcher.keyIsDefined(SemanticsProperties.Text)
        val TITLES = FilteredEmptyMessage.entries.map { it.titleRes }.filter { it != R.string.search_empty_for_query } + listOf(
            R.string.folders_empty_no_documents_title,
            R.string.documents_filter_empty_title,
            R.string.reminders_empty
        )
        val LABELS = listOf(
            R.string.empty_folder_view_all_documents,
            R.string.documents_filter_show_all,
            R.string.view_all,
            R.string.clear_search,
            R.string.import_pdf
        )
        val PRIMARY_LABELS = listOf(R.string.scan_paper_document, R.string.folders_empty_create_first_folder)
    }
}
