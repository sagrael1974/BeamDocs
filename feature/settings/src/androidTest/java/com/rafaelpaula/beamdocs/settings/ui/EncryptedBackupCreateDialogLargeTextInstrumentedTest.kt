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
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performScrollTo
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.settings.ui.components.EncryptedBackupCreateDialog
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.io.File
import java.util.Locale

/**
 * BK2c: the create dialog at twice the font size, once per shipped language. The scope note and the
 * "Include saved signature" switch must be reachable and uncut. Each dialog is saved as
 * `files/bk2c/<language>.png` for the screenshot review (PL and DE in the PR).
 */
@RunWith(Parameterized::class)
class EncryptedBackupCreateDialogLargeTextInstrumentedTest(private val languageTag: String) {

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
    fun theScopeNoteAndTheSignatureSwitchStayReachableAndUncut() {
        // A dialog is its own window and reads its density from the activity's resources.
        composeRule.runOnUiThread {
            val resources = composeRule.activity.resources
            originalConfiguration = Configuration(resources.configuration)
            val large = Configuration(resources.configuration).apply { fontScale = LARGE_FONT_SCALE }
            @Suppress("DEPRECATION")
            resources.updateConfiguration(large, resources.displayMetrics)
        }
        composeRule.setContent {
            SettingsTestScene(locale = locale, fontScale = LARGE_FONT_SCALE) {
                EncryptedBackupCreateDialog(hasSavedSignature = true, isRunning = false, onConfirm = { _, _ -> }, onDismiss = {})
            }
        }
        composeRule.waitForIdle()

        val note = string(R.string.encrypted_backup_scope_note)
        composeRule.onNode(hasText(note)).performScrollTo().assertIsDisplayed()
        val node = composeRule.onNode(hasText(note) and HasTextLayout, useUnmergedTree = true).fetchSemanticsNode()
        assertNull("[$languageTag] cut: ${node.textCut()}", node.textCut())
        val layouts = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        assertEquals("[$languageTag] the dialog must lay text out at 2x", LARGE_FONT_SCALE, layouts.single().layoutInput.density.fontScale)

        val switch = composeRule.onNode(hasText(string(R.string.encrypted_backup_include_signature)) and isToggleable())
        switch.performScrollTo().assertIsDisplayed().assertIsOff()
        val label = composeRule.onNode(hasText(string(R.string.encrypted_backup_include_signature)) and HasTextLayout, useUnmergedTree = true)
            .fetchSemanticsNode()
        assertNull("[$languageTag] switch label cut: ${label.textCut()}", label.textCut())
        composeRule.onNode(hasText(string(R.string.encrypted_backup_create_action))).assertIsDisplayed()
        saveScreenshot()
    }

    private fun saveScreenshot() {
        val bitmap = composeRule.onNode(isDialog()).captureToImage().asAndroidBitmap()
        val directory = File(composeRule.activity.getExternalFilesDir(null), "bk2c").apply { mkdirs() }
        val file = File(directory, "$languageTag.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        Log.i(TAG, "[$languageTag] saved ${file.absolutePath} ${bitmap.width}x${bitmap.height}")
    }

    private fun string(id: Int): String = resources.getString(id)

    companion object {
        const val TAG = "Bk2cDialogLargeText"
        private const val LARGE_FONT_SCALE = 2f

        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun languages(): List<String> = listOf("en", "de", "es", "fr", "it", "nl", "pl", "pt")
    }
}
