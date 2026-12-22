package com.rafaelpaula.beamdocs.settings.ui

import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.WindowInsets
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.toSize
import androidx.core.graphics.Insets
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The top bar of the three Settings subpages (`opcje-b-subpages`, P3-AC1), on the real screens: the
 * back target, the heading, the status-bar inset, and the title that wraps between words and is
 * never cut. Synthetic state only; the log carries sizes and line counts.
 */
@RunWith(AndroidJUnit4::class)
class SubpageTopBarInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = SettingsBScene(composeRule)
    private val density get() = composeRule.density.density
    private var firstRole = TextUnit.Unspecified

    private class Subpage(val name: String, val title: Int, val show: @Composable (SettingsBScene) -> Unit)

    private val backup = Subpage("backup", R.string.settings_data_backup) { it.Backup() }
    private val privacy = Subpage("privacy", R.string.settings_privacy_security_section) { it.Privacy() }
    private val signature = Subpage("signature", R.string.settings_my_signature) { it.Signature() }

    @Test fun backTargetBackup() = backTarget(backup)
    @Test fun backTargetPrivacy() = backTarget(privacy)
    @Test fun backTargetSignature() = backTarget(signature)

    /**
     * The laid-out target as well as the touch bounds: Compose widens a smaller control's touch
     * bounds to 48 dp by itself, so they alone would not see a target that shrank.
     */
    private fun backTarget(subpage: Subpage) {
        open(subpage)
        val node = back()
        val touch = node.touchBoundsInRoot
        val minimum = 48f * density - 0.5f
        Log.i(TAG, "${subpage.name} back laid out ${node.size.width / density} x ${node.size.height / density} dp, touch ${touch.width / density} x ${touch.height / density} dp")
        assertTrue("${subpage.name} back touch bounds $touch", touch.width >= minimum && touch.height >= minimum)
        assertTrue("${subpage.name} back laid out ${node.size}, at least $minimum px", node.size.width >= minimum && node.size.height >= minimum)
        assertTrue("${subpage.name} title is a heading", title(subpage).config.contains(SemanticsProperties.Heading))

        assertEquals("calls before the tap", 0, scene.backCalls)
        composeRule.onNode(hasContentDescription(scene.string(R.string.cd_back)) and hasClickAction()).performClick()
        composeRule.waitForIdle()
        assertEquals("one tap", 1, scene.backCalls)
    }

    @Test fun contentStartsUnderTheStatusBarBackup() = statusBar(backup)
    @Test fun contentStartsUnderTheStatusBarPrivacy() = statusBar(privacy)
    @Test fun contentStartsUnderTheStatusBarSignature() = statusBar(signature)

    /** The inset is injected: a headless test image may have no system bars at all. */
    private fun statusBar(subpage: Subpage) {
        val inset = (STATUS_BAR_DP * density).toInt()
        val insets = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, inset, 0, 0))
            .build()
        composeRule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.WindowInsets(insets)) {
                SettingsTestScene { subpage.show(scene) }
            }
        }
        composeRule.waitForIdle()
        val back = back().unclipped()
        val title = title(subpage).unclipped()
        Log.i(TAG, "${subpage.name} inset $inset px, back top ${back.top}, title top ${title.top}")
        assertTrue("${subpage.name} back $back under the inset $inset", back.top >= inset)
        assertTrue("${subpage.name} title $title under the inset $inset", title.top >= inset)
        assertTrue("${subpage.name} inset applied once: $back", back.top < 2 * inset)
    }

    @Test fun largeTitleBackupPolish() = largeTitle(backup, "pl")
    @Test fun largeTitleBackupGerman() = largeTitle(backup, "de")
    @Test fun largeTitlePrivacyPolish() = largeTitle(privacy, "pl", keepsFirstRole = false)
    @Test fun largeTitlePrivacyGerman() = largeTitle(privacy, "de", keepsFirstRole = true)
    @Test fun largeTitleSignaturePolish() = largeTitle(signature, "pl")
    @Test fun largeTitleSignatureGerman() = largeTitle(signature, "de")

    /** Font scale 2.0 on 360 dp: whole words, nothing cut, inside the bar and the window, clear of Back. */
    private fun largeTitle(subpage: Subpage, locale: String, keepsFirstRole: Boolean? = null) {
        scene.localeTag = locale
        scene.fontScale = 2f
        open(subpage, widthDp = 360)
        val label = "${subpage.name} $locale x2"
        val node = title(subpage)
        val layout = node.textLayout()
        val text = layout.layoutInput.text.text
        val size = layout.layoutInput.style.fontSize
        Log.i(TAG, "$label title $size of $firstRole, ${layout.lineCount} lines")

        assertNull("$label cut", node.textCut())
        (0 until layout.lineCount).forEach { line ->
            val end = layout.getLineEnd(line)
            assertTrue(
                "$label line $line ends inside a word at $end ($size)",
                end >= text.length || text[end - 1].isWhitespace() || text[end].isWhitespace()
            )
        }
        when (keepsFirstRole) {
            true -> assertEquals("$label keeps headlineLarge", firstRole.value, size.value, 0.01f)
            false -> assertTrue("$label is smaller than headlineLarge $firstRole: $size", size.value < firstRole.value)
            null -> Unit
        }
        if (subpage === privacy) assertTrue("$label wraps", layout.lineCount > 1)

        val title = node.unclipped()
        val bar = generateSequence(node.parent) { it.parent }
            .first { it.config.getOrNull(SemanticsProperties.IsTraversalGroup) == true }.unclipped()
        assertTrue("$label title $title inside the bar $bar", bar.containsWithSlack(title))
        assertTrue("$label bar $bar inside the 360 dp window", bar.left >= -0.5f && bar.right <= 360f * density + 0.5f && bar.top >= -0.5f)
        assertTrue("$label text ${layout.size} inside its node ${node.size}", layout.size.height <= node.size.height)
        val back = back().touchBoundsInRoot
        assertTrue("$label back $back clear of the title $title", back.right <= title.left + 0.5f)
    }

    @Test fun privacyTitleHasTwoLinesAt411And1() = assertEquals(2, linesAt411And1(privacy))
    @Test fun signatureTitleHasOneLineAt411And1() = assertEquals(1, linesAt411And1(signature))

    private fun linesAt411And1(subpage: Subpage): Int {
        scene.localeTag = "pl"
        open(subpage, widthDp = 411)
        val node = title(subpage)
        assertNull("cut", node.textCut())
        Log.i(TAG, "${subpage.name} pl x1 title ${node.textLayout().layoutInput.style.fontSize}, ${node.textLayout().lineCount} lines")
        return node.textLayout().lineCount
    }

    private fun open(subpage: Subpage, widthDp: Int? = null) {
        scene.widthDp = widthDp
        scene.show {
            firstRole = MaterialTheme.typography.headlineLarge.fontSize
            subpage.show(scene)
        }
    }

    private fun title(subpage: Subpage): SemanticsNode =
        composeRule.onNode(hasText(scene.string(subpage.title)) and HasTextLayout and isHeading(), useUnmergedTree = true).fetchSemanticsNode()

    private fun back(): SemanticsNode =
        composeRule.onNode(hasContentDescription(scene.string(R.string.cd_back)) and hasClickAction()).fetchSemanticsNode()

    /** Where the node is laid out: `boundsInRoot` is cut to the parents, which would hide a title outside its bar. */
    private fun SemanticsNode.unclipped() = Rect(positionInRoot, size.toSize())

    private companion object {
        const val TAG = "SubpageB"
        const val STATUS_BAR_DP = 40f
    }
}
