package com.rafaelpaula.beamdocs.settings.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The privacy screen (`opcje-b-subpages`, P3-AC2): the hero card and the card of three facts with
 * the existing texts, the hero's contrast measured on captured pixels, and nothing to click but
 * Back. The exact role values are `SettingsBInstrumentedTest#ac2PrivacyReadsTheBRoles`.
 */
@RunWith(AndroidJUnit4::class)
class SettingsPrivacyScreenInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = SettingsBScene(composeRule).apply { localeTag = "pl" }

    private val facts = listOf(
        R.string.privacy_local_storage to R.string.privacy_local_storage_desc,
        R.string.privacy_no_cloud to R.string.privacy_no_cloud_desc,
        R.string.privacy_share_to_apps to R.string.privacy_share_to_apps_desc
    )
    private val heroTexts = listOf(R.string.privacy_beamdocs_title, R.string.privacy_beamdocs_body_short)

    @Test
    fun heroAndFactsShowTheExistingTexts() {
        scene.show { scene.Privacy() }
        heroTexts.forEach { composeRule.onNode(hasText(scene.string(it))).assertIsDisplayed() }
        // One node per fact: TalkBack reads the title and its description together.
        facts.forEach { (title, body) ->
            composeRule.onNode(hasText(scene.string(title)) and hasText(scene.string(body))).assertIsDisplayed()
        }
    }

    @Test
    fun heroAndFactsStandOnTwoCards() {
        scene.show { scene.Privacy() }
        listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { mode ->
            scene.update { scene.mode = mode }
            val image = capture()
            val page = image.rgbAt(2f, image.height / 2f)
            val hero = heroTexts.map { image.besideStart(box(it)) }.distinct()
            val card = facts.flatMap { listOf(it.first, it.second) }.map { image.besideStart(box(it)) }.distinct()
            Log.i(TAG, "privacy $mode page ${page.hex()} hero ${hero.map { it.hex() }} card ${card.map { it.hex() }}")
            assertEquals("$mode one hero container", 1, hero.size)
            assertEquals("$mode one card under the facts", 1, card.size)
            assertEquals("$mode page, hero and card are three fills", 3, setOf(page, hero.single(), card.single()).size)
            // Between the two cards the page shows.
            val gap = box(facts.first().first)
            val heroBottom = box(heroTexts.last()).bottom.toInt()
            val between = (heroBottom until gap.top.toInt()).map { image.rgbAt(image.width / 2f, it.toFloat()) }
            assertTrue("$mode the page shows between the cards", page in between)
        }
    }

    /** Text colour = the pixel of the text's box farthest from the container: the inside of a stroke. */
    @Test
    fun heroTextMeetsContrastInLightAndDark() {
        scene.show { scene.Privacy() }
        val containers = listOf(ThemeMode.LIGHT, ThemeMode.DARK).map { mode ->
            scene.update { scene.mode = mode }
            val image = capture()
            heroTexts.map { id ->
                val box = box(id)
                val container = image.besideStart(box)
                val best = (box.top.toInt() until box.bottom.toInt()).maxOf { y ->
                    (box.left.toInt() until box.right.toInt()).maxOf { x -> ratio(image.rgbAt(x.toFloat(), y.toFloat()), container) }
                }
                val name = composeRule.activity.resources.getResourceEntryName(id)
                Log.i(TAG, "privacy $mode $name on ${container.hex()} = ${"%.2f".format(best)}")
                assertTrue("$mode $name on ${container.hex()}: ${"%.2f".format(best)} < 4.5", best >= 4.5)
                container
            }.first()
        }
        val (light, dark) = containers
        val distance = listOf(16, 8, 0).sumOf { abs(((light shr it) and 0xFF) - ((dark shr it) and 0xFF)) }
        assertTrue("the dark hero ${dark.hex()} is not the light navy ${light.hex()}", distance > 24)
    }

    @Test
    fun onlyBackIsClickable() {
        scene.show { scene.Privacy() }
        // Everything is composed, so a clickable row could not hide below the fold.
        (heroTexts + facts.flatMap { listOf(it.first, it.second) }).forEach { box(it) }
        composeRule.onAllNodes(hasClickAction(), useUnmergedTree = true).assertCountEquals(1)
        composeRule.onNode(hasClickAction()).assertContentDescriptionEquals(scene.string(R.string.cd_back))
    }

    @Test
    fun barAndHeroTitlesAreHeadings() {
        scene.show { scene.Privacy() }
        listOf(R.string.settings_privacy_security_section, R.string.privacy_beamdocs_title).forEach {
            composeRule.onNode(hasText(scene.string(it)) and isHeading()).assertIsDisplayed()
        }
    }

    private fun capture(): Bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()

    private fun box(id: Int): Rect =
        composeRule.onNode(hasText(scene.string(id)) and HasTextLayout, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    private fun Bitmap.besideStart(box: Rect) = rgbAt(box.left - 3f, box.center.y)

    private fun Int.hex() = "%06X".format(this)

    private companion object {
        const val TAG = "SubpageB"
    }
}
