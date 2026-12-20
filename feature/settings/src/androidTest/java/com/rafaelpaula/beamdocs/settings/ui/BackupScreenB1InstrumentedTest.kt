package com.rafaelpaula.beamdocs.settings.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.toSize
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.settings.BackupFolderAccessState
import com.rafaelpaula.beamdocs.core.settings.BackupLastOutcomeState
import com.rafaelpaula.beamdocs.core.settings.BackupSettings
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.settings.ui.content.formatBackupTimestamp
import java.io.File
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * B1 (`kopia-b-screen`): the backup screen as the board, one word per thing, on the real screen
 * over fake state ([SettingsBScene]). AC1 the order of both cards, AC3 a running PDF save is never
 * dated, AC4 the nothing-found sentence names the restore button the screen shows, AC6 nothing cut
 * at 150 / 200 % on 360 dp (the detector's self-test is `SettingsBInstrumentedTest
 * #ac5DetectorSeesEllipsisAndClip`), AC7 captures pulled by the worker and never committed.
 * Synthetic state only; the log carries counts and positions, never a text of the user.
 */
@RunWith(AndroidJUnit4::class)
class BackupScreenB1InstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = SettingsBScene(composeRule)
    private val density get() = composeRule.density.density

    /** B1-AC1: card 1 then card 2, top to bottom, in Polish at 412 dp with the AC7 state. */
    @Test fun ac1OrderOnTheScreen() {
        scene.localeTag = "pl"
        scene.widthDp = 412
        scene.fixture.settings = ac7State()
        scene.show { scene.Backup() }
        list().performScrollToIndex(0)
        composeRule.waitForIdle()

        val texts = listOf(
            R.string.backup_beamdocs_title,
            R.string.backup_beamdocs_desc,
            R.string.backup_shared_folder_title,
            R.string.backup_android_folder_note,
            R.string.backup_beamdocs_last_title,
            R.string.backup_beamdocs_create_action,
            R.string.backup_beamdocs_restore_action,
            R.string.backup_advanced_section,
            R.string.backup_pdf_copies_title,
            R.string.backup_pdf_copies_desc,
            R.string.backup_pdf_auto_title
        ).map { scene.string(it) }
        val boxes = texts.map(::textBox)
        boxes.forEachIndexed { i, box -> Log.i(TAG, "ac1 item $i top ${box.top / density} dp bottom ${box.bottom / density} dp") }
        (1 until texts.size).forEach { i ->
            assertTrue(
                "'${texts[i - 1]}' must stand above '${texts[i]}': bottom ${boxes[i - 1].bottom}, next top ${boxes[i].top}",
                boxes[i - 1].bottom <= boxes[i].top + 1f
            )
        }
        val title = boxes[0]
        val badge = textBox(scene.string(R.string.backup_beamdocs_recommended))
        assertTrue("the badge sits on the title row: $badge vs $title", badge.left >= title.right - 1f && badge.center.y in title.top..title.bottom)
        // The folder action belongs to the folder row: above the note.
        val folder = boxes[2]
        val note = boxes[3]
        val action = clickableBox(scene.string(R.string.backup_change_folder))
        Log.i(TAG, "ac1 folder action ${action.left / density},${action.top / density} dp, name right ${folder.right / density} bottom ${folder.bottom / density} dp")
        assertTrue("the folder action sits in the folder row: $action, name $folder, note $note", action.bottom <= note.top + 1f)
        // B2: beside the name as on the board: to the end side of it, in the same row band.
        assertTrue("the folder action sits beside the name at 412 dp 100 %: $action, name $folder", besideName(action, folder))
    }

    /**
     * B2: at 100 % on 412 and 360 dp, in Polish and German, the folder action sits beside the name or
     * under it, never over it, and the name is never broken inside a word to make room for it.
     * Measured on D2: Polish beside at 412 dp, German under (its one-word name does not fit beside).
     */
    @Test fun ac1FolderActionBesideOrUnderAt100() {
        scene.fixture.settings = ac7State()
        scene.localeTag = "pl"
        scene.widthDp = 412
        scene.show { scene.Backup() }
        val wrong = mutableListOf<String>()
        listOf("pl", "de").forEach { tag ->
            listOf(412, 360).forEach { width ->
                scene.update { scene.localeTag = tag; scene.widthDp = width }
                list().performScrollToIndex(0)
                composeRule.waitForIdle()
                val nameNode = composeRule.onAllNodes(hasText(scene.string(R.string.backup_shared_folder_title)) and HasTextLayout, useUnmergedTree = true)
                    .onFirst().fetchSemanticsNode()
                val name = nameNode.box()
                val action = clickableBox(scene.string(R.string.backup_change_folder))
                val beside = besideName(action, name)
                val under = action.top >= name.bottom - 1f
                val broken = nameNode.brokenInsideAWord()
                Log.i(TAG, "ac1 placement $tag $width dp: ${if (beside) "beside" else if (under) "under" else "OVER"}, name ${name.width / density} x ${name.height / density} dp, broken word $broken, action ${action.width / density} dp")
                if (!(beside || under) || broken) wrong += "$tag $width dp beside $beside under $under broken $broken"
            }
        }
        assertTrue("folder action placement at 100 %: $wrong", wrong.isEmpty())
    }

    /** B1-AC3, on the screen: a running save shows the running text alone, even with a stored time. */
    @Test fun ac3ARunningSaveIsNeverDated() {
        scene.fixture.settings = configuredBackupSettings().copy(
            lastOutcome = BackupLastOutcomeState.COMPLETED,
            lastExportedCount = 5,
            lastOutcomeAt = AT
        )
        scene.fixture.isBackupRunning = true
        scene.show { scene.Backup() }
        listOf("pl" to "Zapisuję PDF-y", "en" to "Saving PDFs", "de" to "PDFs werden gespeichert", "fr" to "Enregistrement des PDF")
            .forEach { (tag, running) ->
                // The date formatter reads the JVM locale; it follows the language shown (B2), restored after.
                withDefaultLocale(tag) {
                    scene.update { scene.localeTag = tag }
                    list().performScrollToIndex(1)
                    composeRule.waitForIdle()
                    val values = composeRule.onAllNodes(HasTextLayout, useUnmergedTree = true).fetchSemanticsNodes().map { it.textValue() }
                    val dated = formatBackupTimestamp(AT)
                    assertTrue("$tag: the running text '$running' is shown alone: $values", values.contains(running))
                    assertTrue("$tag: a running save is dated", values.none { it.contains(dated) })
                }
            }
    }

    /**
     * B1-AC4: the nothing-found sentence, shown through the screen's own snackbar host as the route
     * shows every backup message, is whole at 100 and 200 % and names the restore button by the label
     * the screen shows in the same language. Picker and no-picker paths end in the same message
     * (AutoRestoreCoordinatorTest); the screen cannot tell them apart.
     */
    @Test fun ac4NothingFoundNamesTheRestoreButtonAndIsWhole() {
        val host = SnackbarHostState()
        lateinit var scope: CoroutineScope
        scene.widthDp = 360
        scene.show {
            scope = rememberCoroutineScope()
            BackupSettingsScreen(binding = scene.fixture.binding(), snackbarHostState = host, onNavigateBack = {})
        }
        var checked = 0
        listOf("pl", "en", "de", "fr").forEach { tag ->
            listOf(1f, 2f).forEach { scale ->
                scene.update { scene.localeTag = tag; scene.fontScale = scale }
                val sentence = scene.string(R.string.restore_auto_no_manifest)
                val label = scene.string(R.string.backup_beamdocs_restore_action)
                assertTrue("$tag: the sentence names '$label'", sentence.contains(label))
                list().performScrollToNode(hasText(label) and hasClickAction())
                composeRule.onNode(hasText(label) and hasClickAction()).assertIsDisplayed()

                composeRule.runOnIdle { scope.launch { host.showSnackbar(sentence, duration = SnackbarDuration.Indefinite) } }
                composeRule.waitForIdle()
                val node = composeRule.onNode(hasText(sentence) and HasTextLayout, useUnmergedTree = true)
                node.assertIsDisplayed()
                assertEquals("$tag x$scale: the sentence is cut", null, node.fetchSemanticsNode().textCut())
                composeRule.runOnIdle { host.currentSnackbarData?.dismiss() }
                composeRule.waitForIdle()
                checked++
            }
        }
        Log.i(TAG, "ac4 checked $checked")
        assertEquals(8, checked)
    }

    /**
     * B1-AC6: Polish and German at 150 and 200 % on 360 dp, light and dark, collapsed and expanded,
     * with the longest state: no text is cut, every control is at least 48 dp tall (a button grows
     * with its label), and the folder action never overlaps the name: beside it, or under it when it
     * does not fit (always under at 200 %).
     */
    @Test fun ac6NothingCutAt150And200On360dp() {
        scene.widthDp = 360
        scene.fixture.settings = longestState()
        scene.show { scene.Backup() }
        val cut = mutableListOf<String>()
        val small = mutableListOf<String>()
        val placement = mutableListOf<String>()
        var checked = 0
        var configs = 0
        listOf(false, true).forEach { expanded ->
            if (expanded) {
                scene.update { scene.localeTag = "pl"; scene.fontScale = 1f }
                list().performScrollToNode(hasText(scene.string(R.string.backup_pdf_copies_title)))
                toggle().performClick()
                composeRule.waitForIdle()
            }
            listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { mode ->
                listOf("pl", "de").forEach { tag ->
                    listOf(1.5f, 2f).forEach { scale ->
                        scene.update { scene.mode = mode; scene.localeTag = tag; scene.fontScale = scale }
                        configs++
                        val label = "${if (expanded) "expanded" else "collapsed"} $mode $tag x$scale"
                        repeat(BACKUP_LIST_ITEMS) { index ->
                            list().performScrollToIndex(index)
                            composeRule.waitForIdle()
                            composeRule.onAllNodes(HasTextLayout, useUnmergedTree = true).fetchSemanticsNodes().forEach { node ->
                                checked++
                                node.textCut()?.let { cut += "$label '${node.textValue().take(40)}' ${it.substringAfter("': ")}" }
                            }
                            // Labelled controls only: the top bar's icon button is P3's (out of scope here).
                            composeRule.onAllNodes(hasClickAction()).fetchSemanticsNodes().filter { it.textValue().isNotEmpty() }.forEach { node ->
                                val heightDp = node.size.height / density
                                if (heightDp < 47.5f) small += "$label '${node.textValue().take(30)}' ${"%.1f".format(heightDp)} dp"
                            }
                            if (index == 0) {
                                val name = textBox(scene.string(R.string.backup_shared_folder_title))
                                val action = clickableBox(scene.string(R.string.backup_choose_folder_again))
                                val beside = action.left >= name.right - 1f
                                val under = action.top >= name.bottom - 1f
                                if (!(beside || under) || (scale >= 2f && !under)) placement += "$label action $action name $name"
                            }
                        }
                    }
                }
            }
        }
        cut.forEach { Log.i(TAG, "ac6 cut: $it") }
        Log.i(TAG, "ac6 configs $configs, texts checked $checked, cut ${cut.size}, small ${small.size}, placement ${placement.size}")
        assertEquals(16, configs)
        assertTrue("${cut.size} texts cut: ${cut.take(3)}", cut.isEmpty())
        assertTrue("${small.size} controls under 48 dp: ${small.distinct().take(3)}", small.isEmpty())
        assertTrue("folder action placement: ${placement.take(3)}", placement.isEmpty())
    }

    /** B1-AC7: the real screen at 412 dp in Polish, light and dark, collapsed and expanded. Never committed. */
    @Test fun ac7Captures() = withDefaultLocale("pl") {
        // Polish dates beside the Polish texts: the formatter reads the JVM locale (B2).
        scene.localeTag = "pl"
        scene.widthDp = 412
        scene.fixture.settings = ac7State()
        scene.show { scene.Backup() }
        val directory = File(composeRule.activity.getExternalFilesDir(null), "kopia-b-b1").apply { mkdirs() }
        listOf(false, true).forEach { expanded ->
            if (expanded) {
                list().performScrollToNode(hasText(scene.string(R.string.backup_pdf_copies_title)))
                toggle().performClick()
                list().performScrollToIndex(1)
                composeRule.waitForIdle()
            }
            listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { mode ->
                scene.update { scene.mode = mode }
                val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
                val name = "backup-${if (expanded) "expanded" else "collapsed"}-${mode.name.lowercase()}.png"
                File(directory, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }

    private fun <T> withDefaultLocale(tag: String, block: () -> T): T {
        val saved = Locale.getDefault()
        Locale.setDefault(Locale.forLanguageTag(tag))
        try {
            return block()
        } finally {
            Locale.setDefault(saved)
        }
    }

    /** To the end side of the name and overlapping its row band. */
    private fun besideName(action: Rect, name: Rect): Boolean =
        action.left >= name.right - 1f && action.top < name.bottom && action.bottom > name.top

    /** A line of this text ends between two letters: a word was broken to fit. */
    private fun SemanticsNode.brokenInsideAWord(): Boolean {
        val results = mutableListOf<TextLayoutResult>()
        config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        val layout = results.first()
        val text = layout.layoutInput.text.text
        return (0 until layout.lineCount - 1).any { line ->
            val end = layout.getLineEnd(line)
            end in 1 until text.length && text[end - 1].isLetter() && text[end].isLetter()
        }
    }

    private fun toggle(): SemanticsNodeInteraction =
        composeRule.onNode(hasText(scene.string(R.string.backup_pdf_copies_title)) and hasClickAction())

    private fun list(): SemanticsNodeInteraction = composeRule.onNode(hasScrollToIndexAction())

    private fun SemanticsNode.box(): Rect = Rect(positionInRoot, size.toSize())

    /** The unclipped box of the first text node reading [text]. */
    private fun textBox(text: String): Rect =
        composeRule.onAllNodes(hasText(text) and HasTextLayout, useUnmergedTree = true).onFirst().fetchSemanticsNode().box()

    private fun clickableBox(text: String): Rect = composeRule.onNode(hasText(text) and hasClickAction()).fetchSemanticsNode().box()

    private companion object {
        const val TAG = "BackupScreenB1"
        const val AT = 1_764_000_000_000L

        /** AC7: folder chosen, one finished backup of 64 documents, PDF files off. */
        fun ac7State(): BackupSettings = configuredBackupSettings().copy(
            encryptedLastOutcome = BackupLastOutcomeState.COMPLETED,
            encryptedLastOutcomeAt = AT,
            encryptedLastExportedCount = 64
        )

        /** The longest lines: a lost folder under a switched-on save, a dated save with issues, a backup without the signature. */
        fun longestState(): BackupSettings = backupSettingsWithIssues().copy(
            autoBackupEnabled = true,
            folderAccessState = BackupFolderAccessState.ACCESS_LOST,
            lastOutcomeAt = AT,
            encryptedLastOutcome = BackupLastOutcomeState.COMPLETED_WITH_ISSUES,
            encryptedLastOutcomeAt = AT,
            encryptedLastExportedCount = 64,
            encryptedLastSkippedCount = 3,
            encryptedLastSignatureSkipped = true
        )
    }
}
