package com.rafaelpaula.beamdocs.settings.ui

import android.content.res.Configuration
import android.content.res.Resources
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.AnnotatedString
import com.rafaelpaula.beamdocs.core.ui.R
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * B4-AC8 at large text: on a 360 dp wide window the password dialogs' message scrolls together with
 * the fields, so the field, the wrong-password text, the create hint and the mismatch text can each be
 * scrolled fully into view, and a wrong-password text that appears is brought into view on its own.
 *
 * "Fully shown" compares a node's own size with its clipped bounds: the clip is the dialog's scrolling
 * column, so a check against the dialog window alone misses a cut, and `hasVisualOverflow` is not
 * usable for wrap-content text.
 */
@RunWith(Parameterized::class)
class EncryptedBackupPasswordDialogLargeTextScrollInstrumentedTest(
    private val languageTag: String,
    private val fontScale: Float
) {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val locale: Locale = Locale.forLanguageTag(languageTag)
    private val resources: Resources by lazy { localizedContext(composeRule.activity, locale).resources }
    private var originalConfiguration: Configuration? = null
    private val case get() = "[$languageTag ${(fontScale * 100).roundToInt()} %]"

    @After
    fun restoreConfiguration() {
        val original = originalConfiguration ?: return
        composeRule.runOnUiThread {
            val resources = composeRule.activity.resources
            @Suppress("DEPRECATION")
            resources.updateConfiguration(original, resources.displayMetrics)
        }
    }

    @Test
    fun theFieldAndTheWrongPasswordTextCanEachBeScrolledFullyIntoView() {
        val host = show(PasswordDialogHost(restore = true))
        host.passwordWrong = true
        composeRule.waitForIdle()

        field().performScrollTo()
        composeRule.waitForIdle()
        assertFullyShown("field", field().fetchSemanticsNode())

        errorText().performScrollTo()
        composeRule.waitForIdle()
        assertFullyShown("wrong-password text", errorText().fetchSemanticsNode())
    }

    @Test
    fun anAppearingWrongPasswordTextIsBroughtIntoViewWithoutFocus() {
        val host = show(PasswordDialogHost(restore = true))
        host.passwordWrong = true
        composeRule.waitForIdle()

        // No scroll gesture by the test: the dialog brings the text into view itself.
        assertFullyShown("wrong-password text", errorText().fetchSemanticsNode())
        field().assertIsNotFocused()
    }

    @Test
    fun whileRestoringTheFieldCanBeScrolledIntoViewAndTitleAndButtonsStayShown() {
        assumeTrue(languageTag == "de" && fontScale == LARGEST)
        val host = show(PasswordDialogHost(restore = true))
        // The busy spinner never idles: drive the clock.
        composeRule.mainClock.autoAdvance = false
        host.running = true
        composeRule.mainClock.advanceTimeBy(FRAMES_MS)
        try {
            // performScrollTo awaits an animated scroll, which a paused clock never finishes: send the
            // same scroll as a ScrollBy action and let the paused clock run it.
            val viewport = composeRule.onNode(hasScrollAction() and InDialog).fetchSemanticsNode().boundsInRoot
            val box = field().fetchSemanticsNode()
            val below = box.positionInRoot.y + box.size.height - viewport.bottom
            composeRule.onNode(hasScrollAction() and InDialog).performSemanticsAction(SemanticsActions.ScrollBy) {
                it(0f, below)
            }
            composeRule.mainClock.advanceTimeBy(FRAMES_MS)
            assertFullyShown("busy field", field().fetchSemanticsNode())
            assertFullyShown("title", node(hasText(string(R.string.encrypted_restore_password_title))))
            assertFullyShown("cancel", node(hasText(string(R.string.cancel)) and hasClickAction()))
            assertFullyShown("confirm", node(hasText(string(R.string.encrypted_restore_action)) and hasClickAction()))
        } finally {
            // A failure must not leave the endless spinner for the rule's teardown to wait on.
            host.running = false
            composeRule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun theCreateDialogsFieldsHintAndMismatchCanEachBeScrolledFullyIntoView() {
        assumeTrue(languageTag == "de" && fontScale == LARGEST)
        show(PasswordDialogHost())
        val fields = composeRule.onAllNodes(IsTextField and InDialog)
        fields[0].performSemanticsAction(SemanticsActions.SetText) { it(AnnotatedString("Synthetic-Marker-0001")) }
        fields[1].performSemanticsAction(SemanticsActions.SetText) { it(AnnotatedString("Synthetic-Marker-0002")) }
        composeRule.waitForIdle()

        val targets = listOf(
            "password field" to fields[0],
            "confirmation field" to fields[1],
            "length hint" to text(R.string.encrypted_backup_password_hint),
            "mismatch text" to text(R.string.encrypted_backup_password_mismatch)
        )
        targets.forEach { (what, target) ->
            target.performScrollTo()
            composeRule.waitForIdle()
            assertFullyShown(what, target.fetchSemanticsNode())
        }
    }

    /** Puts the activity at 360 dp wide, [fontScale] and [locale]; the dialog window reads them. */
    private fun show(host: PasswordDialogHost): PasswordDialogHost {
        composeRule.runOnUiThread {
            val resources = composeRule.activity.resources
            originalConfiguration = Configuration(resources.configuration)
            val narrow = Configuration(resources.configuration).apply {
                fontScale = this@EncryptedBackupPasswordDialogLargeTextScrollInstrumentedTest.fontScale
                densityDpi = (resources.displayMetrics.widthPixels * BASELINE_DPI / WIDTH_DP).roundToInt()
                screenWidthDp = WIDTH_DP
                setLocale(locale)
            }
            @Suppress("DEPRECATION")
            resources.updateConfiguration(narrow, resources.displayMetrics)
        }
        composeRule.setContent {
            SettingsTestScene(locale = locale, fontScale = fontScale) { host.Content() }
        }
        if (composeRule.mainClock.autoAdvance) composeRule.waitForIdle()
        val dialog = composeRule.onNode(isDialog()).fetchSemanticsNode()
        val widthDp = dialog.size.width / composeRule.activity.resources.displayMetrics.density
        Log.i(TAG, "$case dialog width ${"%.1f".format(widthDp)} dp")
        assertEquals("$case dialog width in dp", WIDTH_DP.toFloat(), widthDp, 1f)
        return host
    }

    private fun assertFullyShown(what: String, node: SemanticsNode) {
        val window = composeRule.onNode(isDialog()).fetchSemanticsNode().boundsInRoot
        val visible = node.boundsInRoot
        val detail = "$case $what: size ${node.size}, visible $visible, window $window"
        Log.i(TAG, detail)
        assertTrue(
            "$detail: not fully shown",
            abs(visible.height - node.size.height) <= SLACK_PX &&
                abs(visible.width - node.size.width) <= SLACK_PX &&
                visible.top >= window.top - SLACK_PX &&
                visible.bottom <= window.bottom + SLACK_PX
        )
    }

    private fun field(): SemanticsNodeInteraction = composeRule.onNode(IsTextField and InDialog)

    private fun errorText(): SemanticsNodeInteraction = text(R.string.encrypted_restore_wrong_password)

    private fun text(id: Int): SemanticsNodeInteraction =
        composeRule.onNode(hasText(string(id)) and HasTextLayout and InDialog, useUnmergedTree = true)

    private fun node(matcher: androidx.compose.ui.test.SemanticsMatcher): SemanticsNode =
        composeRule.onNode(matcher and InDialog).fetchSemanticsNode()

    private fun string(id: Int): String = resources.getString(id)

    companion object {
        const val TAG = "B4LargeTextScroll"
        private const val WIDTH_DP = 360
        private const val BASELINE_DPI = 160f
        private const val LARGEST = 2f
        private const val SLACK_PX = 1f
        private const val FRAMES_MS = 800L

        @JvmStatic
        @Parameterized.Parameters(name = "{0}_{1}")
        fun cases(): List<Array<Any>> = listOf(
            arrayOf("de", 2f),
            arrayOf("pl", 2f),
            arrayOf("de", 1.5f)
        )
    }
}
