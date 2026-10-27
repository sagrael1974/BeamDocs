package com.rafaelpaula.beamdocs.settings.ui

import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Bitmap
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import com.rafaelpaula.beamdocs.backup.domain.AutoRestorePreview
import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreResult
import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreSelectedRef
import com.rafaelpaula.beamdocs.backup.domain.RestoreBackupSourceType
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.settings.ui.components.AutoRestorePreviewSheet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.io.File
import java.util.Locale

/**
 * The auto-restore result at twice the font size, once per shipped language. A restore whose PDFs
 * all came back but lost a folder or an OCR request must say so under the counters, uncut and
 * reachable, also next to skipped or failed entries; a complete restore shows no such line.
 *
 * Each mixed-result sheet is saved as `files/c0-5/<language>.png` for the per-language report.
 */
@RunWith(Parameterized::class)
class AutoRestoreResultLargeTextInstrumentedTest(private val languageTag: String) {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val locale: Locale = Locale.forLanguageTag(languageTag)
    private val resources: Resources by lazy { localizedContext(composeRule.activity, locale).resources }

    private var originalConfiguration: Configuration? = null

    @After
    fun restoreFontScale() {
        val original = originalConfiguration ?: return
        composeRule.runOnUiThread {
            val resources = composeRule.activity.resources
            @Suppress("DEPRECATION")
            resources.updateConfiguration(original, resources.displayMetrics)
        }
    }

    @Test
    fun mixedResultShowsTheFollowUpWarningUncut() {
        show(AutoRestoreResult(restored = 4, skipped = 1, failed = 1, followUpFailed = 2))
        val warning = string(R.string.restore_auto_follow_up_issues)

        reveal(warning)
        val node = composeRule.onNode(hasText(warning) and HasTextLayout, useUnmergedTree = true)
            .fetchSemanticsNode()
        assertNull("[$languageTag] cut: ${node.textCut()}", node.textCut())
        val layouts = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        assertEquals(
            "[$languageTag] the sheet window must lay the warning out at twice the font size",
            LARGE_FONT_SCALE,
            layouts.single().layoutInput.density.fontScale
        )
        composeRule.onNode(hasText(string(R.string.restore_auto_result_summary, 4, 1, 1)))
            .assertIsDisplayed()
        saveScreenshot()
    }

    @Test
    fun completeResultShowsNoFollowUpWarning() {
        show(AutoRestoreResult(restored = 4, skipped = 0, failed = 0))

        reveal(string(R.string.restore_auto_result_summary, 4, 0, 0))
        assertEquals(
            "[$languageTag] a complete restore has no follow-up warning",
            0,
            composeRule.onAllNodes(hasText(string(R.string.restore_auto_follow_up_issues)))
                .fetchSemanticsNodes().size
        )
    }

    private fun show(result: AutoRestoreResult) {
        val ref = TestSelectedRef(entryCount = 6)
        val state = AutoRestoreUiState(
            previews = listOf(
                AutoRestorePreview(
                    selectedRef = ref,
                    restorableCount = 6,
                    missingCount = 0,
                    invalidCount = 0,
                    conflictCount = 0,
                    folderNames = listOf("Receipts")
                )
            ),
            selectedRef = ref,
            lastResult = result
        )
        // A modal sheet is its own window and reads its density from the activity's resources,
        // not from the composition, so the font scale has to reach the activity itself.
        composeRule.runOnUiThread {
            val resources = composeRule.activity.resources
            originalConfiguration = Configuration(resources.configuration)
            val large = Configuration(resources.configuration).apply { fontScale = LARGE_FONT_SCALE }
            @Suppress("DEPRECATION")
            resources.updateConfiguration(large, resources.displayMetrics)
        }
        composeRule.setContent {
            SettingsTestScene(locale = locale, fontScale = LARGE_FONT_SCALE) {
                AutoRestorePreviewSheet(state = state, onSelected = {}, onRunRestore = {}, onDismiss = {})
            }
        }
        composeRule.waitForIdle()
    }

    /**
     * At twice the font size the sheet opens half expanded and its window reaches below the screen,
     * so scrolling the column alone can leave a line under the edge. A user drags the sheet up
     * first; so does the test, then scrolls the line into view and expects it on screen.
     */
    private fun reveal(text: String) {
        repeat(EXPAND_SWIPES) {
            composeRule.onNode(hasScrollAction()).performTouchInput { swipeUp() }
            composeRule.waitForIdle()
        }
        composeRule.onNode(hasText(text)).performScrollTo().assertIsDisplayed()
    }

    /** The sheet draws in its own dialog window; capturing a root would read the empty activity. */
    private fun saveScreenshot() {
        val bitmap = composeRule.onNode(isDialog()).captureToImage().asAndroidBitmap()
        val directory = File(composeRule.activity.getExternalFilesDir(null), "c0-5").apply { mkdirs() }
        val file = File(directory, "$languageTag.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        Log.i(TAG, "[$languageTag] saved ${file.absolutePath} ${bitmap.width}x${bitmap.height}")
    }

    private fun string(id: Int, vararg args: Any): String = resources.getString(id, *args)

    private data class TestSelectedRef(
        override val entryCount: Int,
        override val sourceLabel: String = "Manual",
        override val sourceType: RestoreBackupSourceType = RestoreBackupSourceType.MANUAL,
        override val manifestIdentity: String = "manifest",
        override val backupUpdatedAt: Long = 1L
    ) : AutoRestoreSelectedRef

    companion object {
        const val TAG = "AutoRestoreLargeText"
        private const val LARGE_FONT_SCALE = 2f
        private const val EXPAND_SWIPES = 2

        /** Every shipped `values-*` directory; English is the default `values`. */
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun languages(): List<String> = listOf("en", "de", "es", "fr", "it", "nl", "pl", "pt")
    }
}
