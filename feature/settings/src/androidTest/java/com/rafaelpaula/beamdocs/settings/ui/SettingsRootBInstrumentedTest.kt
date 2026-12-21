package com.rafaelpaula.beamdocs.settings.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNamingMode
import java.io.File
import java.util.Locale
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The real Opcje root over fake state as the board draws it (`opcje-b-root`, P2-AC1, AC3, AC4, AC5,
 * AC6, AC7). The default state is the board's: a Free user, a saved signature, App Lock on,
 * screenshots off, theme and language "system". Synthetic state only; nothing private is logged.
 */
@RunWith(AndroidJUnit4::class)
class SettingsRootBInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = SettingsBScene(composeRule)
    private val density get() = composeRule.density.density

    private var appLock by mutableStateOf(true)
    private var screenshots by mutableStateOf(false)
    private var qaAvailable by mutableStateOf(false)
    private val calls = mutableListOf<String>()

    @Composable
    private fun Root() = SettingsScreen(
        binding = SettingsScreenBinding(
            general = SettingsGeneralBinding(ThemeMode.SYSTEM, "system", DocumentNamingMode.PRIVATE, { calls += "theme" }, { calls += "language" }, { calls += "naming" }),
            privacy = SettingsPrivacyBinding(appLock, screenshots, { calls += "appLock:$it" }, { calls += "screenshots:$it" }, { calls += "privacy" }),
            pro = SettingsProBinding(isPro = false, onUpgradeClick = { calls += "upgrade" }, qaOverrideAvailable = qaAvailable, qaOverrideEnabled = false, onQaOverrideChanged = { calls += "qa:$it" }),
            entries = SettingsEntriesBinding(hasSavedSignature = true, onSignatureClick = { calls += "signature" }, onBackupClick = { calls += "backup" }),
            about = SettingsAboutBinding(versionName = "1.0", versionCode = 1)
        ),
        platform = SettingsPlatformHost(
            isDeviceCredentialAvailable = { true },
            requestDeviceCredential = { },
            openPrivacyPolicy = { calls += "policy" },
            openStoreListing = { calls += "store" }
        )
    )

    private fun calls() = composeRule.runOnIdle { calls.toList() }

    private fun s(id: Int) = scene.string(id)

    private fun themeGroup(): SemanticsNode =
        composeRule.onNode(hasContentDescription(s(R.string.theme)), useUnmergedTree = true).fetchSemanticsNode()

    private fun text(id: Int): SemanticsNode = composeRule.onAllNodes(hasText(s(id)) and HasTextLayout, useUnmergedTree = true)
        .fetchSemanticsNodes().also { assertEquals("'${s(id)}' text nodes", 1, it.size) }.single()

    private fun tapText(id: Int) {
        composeRule.onNode(hasText(s(id)) and HasTextLayout, useUnmergedTree = true).performTouchInput { click(center) }
        composeRule.waitForIdle()
    }

    private fun switches() = composeRule.onAllNodes(isToggleable())

    /** Brings an item of the lazy list into composition and onto the screen. */
    private fun reveal(matcher: SemanticsMatcher) {
        composeRule.onAllNodes(hasScrollToNodeAction())[0].performScrollToNode(matcher)
        composeRule.waitForIdle()
    }

    /** A node that is not laid out (kept by the lazy list off screen) has no text layout and shows nothing. */
    private fun SemanticsNode.cutIfShown(): String? {
        // Only a text wholly on screen counts: a lazy item prefetched below the fold is measured but
        // not placed, and its rebuilt layout reads as overflowing.
        val window = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        if (!layoutInfo.isPlaced || boundsInRoot.top < window.top || boundsInRoot.bottom > window.bottom) return null
        val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        return if (layouts.isEmpty()) null else textCut()
    }

    /** The whole list laid out at once (no window to cut it), so the order covers every item. */
    private fun showWholeList() {
        scene.localeTag = "pl"
        composeRule.setContent {
            Box(Modifier.wrapContentSize(Alignment.TopStart, unbounded = true).requiredSize(412.dp, 3200.dp)) {
                SettingsTestScene(Locale.forLanguageTag("pl"), 1f, ThemeMode.LIGHT) { Root() }
            }
        }
        composeRule.waitForIdle()
    }

    /** P2-AC1: groups and rows in the board's order with today's texts; the four headings, and only they, are heading nodes. */
    @Test fun ac1GroupsRowsAndHeadingsInTheBoardOrder() {
        qaAvailable = true
        showWholeList()
        val headings = listOf(R.string.settings_documents_section, R.string.settings_privacy_security_section, R.string.appearance, R.string.about)
        val order = listOf(
            R.string.settings_documents_section, R.string.smart_naming_mode_title, R.string.settings_my_signature,
            R.string.settings_privacy_security_section, R.string.app_lock_title, R.string.screenshots_allowed_title,
            R.string.settings_privacy_protection, R.string.settings_data_backup,
            R.string.appearance, R.string.theme, R.string.language,
            R.string.about, R.string.privacy_policy, R.string.rate_app,
            R.string.privacy_trust_footer, R.string.version, R.string.qa_pro_access_title
        )
        val proTop = composeRule.onAllNodes(hasText(s(R.string.upgrade_to_pro)) and HasTextLayout, useUnmergedTree = true)
            .fetchSemanticsNodes().minOf { it.boundsInRoot.top }
        // The theme row's visible title is hidden from accessibility; its group carries the name (M1).
        val tops = listOf("Pro card" to proTop) + order.map { s(it) to (if (it == R.string.theme) themeGroup() else text(it)).boundsInRoot.top }
        tops.zipWithNext().forEach { (a, b) -> assertTrue("'${b.first}' (${b.second}) not below '${a.first}' (${a.second})", b.second > a.second) }
        // Today's values: naming mode as the trailing value, the saved signature, theme and language "system".
        listOf(R.string.smart_naming_mode_private, R.string.settings_my_signature_state_saved, R.string.theme_system, R.string.language_system, R.string.app_lock_desc, R.string.settings_data_backup_desc)
            .forEach { text(it) }
        val isHeading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)
        val headingTexts = composeRule.onAllNodes(isHeading).fetchSemanticsNodes().map { it.textValue() }
        headings.forEach { assertTrue("'${s(it)}' is not a heading node: $headingTexts", s(it) in headingTexts) }
        (order - headings.toSet()).forEach { assertTrue("'${s(it)}' must not be a heading", s(it) !in headingTexts) }
        assertEquals("no other heading below the title: $headingTexts", headings.size, headingTexts.count { it != s(R.string.options) })
    }

    /**
     * P2-AC3, measured on pixels in light and dark: the icon against its disc (>= 3:1), the disc
     * against the card (reported, not asserted: the scope leaves the dark disc open), and the switch
     * states told apart without colour, by the thumb's position and size.
     */
    @Test fun ac3DiscIconAndSwitchStatesMeasuredOnPixels() {
        scene.localeTag = "pl"
        scene.widthDp = 412
        scene.show { Root() }
        listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { mode ->
            scene.update { scene.mode = mode }
            composeRule.onNode(hasText(s(R.string.settings_privacy_protection)) and HasTextLayout, useUnmergedTree = true).performScrollTo()
            switches()[0].performScrollTo()
            composeRule.waitForIdle()
            val image = composeRule.onRoot().captureToImage().asAndroidBitmap()
            val title = text(R.string.settings_privacy_protection).boundsInRoot
            val cx = title.left - (BeamUi.settingsGroupedRowGap.value + BeamUi.settingsRowIconDisc.value / 2f) * density
            val cy = title.center.y
            val disc = image.rgb(cx, cy + 17f * density)
            val card = image.rgb(cx - 27f * density, cy)
            var icon = 1.0
            for (dy in -11..11) for (dx in -11..11) icon = maxOf(icon, ratio(image.rgb(cx + dx * density, cy + dy * density), disc))
            val discOnCard = ratio(disc, card)
            val on = thumb(image, switches()[0].fetchSemanticsNode().boundsInRoot, card)
            val off = thumb(image, switches()[1].fetchSemanticsNode().boundsInRoot, card)
            Log.i(TAG, "AC3 $mode: icon on disc ${"%.2f".format(icon)}, disc ${hex(disc)} on card ${hex(card)} ${"%.2f".format(discOnCard)}, " +
                "thumb on offset ${"%.1f".format(on.first)} dp width ${"%.1f".format(on.second)} dp, off offset ${"%.1f".format(off.first)} dp width ${"%.1f".format(off.second)} dp")
            assertTrue("$mode icon on disc ${"%.2f".format(icon)} < 3:1", icon >= 3.0)
            assertTrue("$mode on thumb not at the end: ${on.first} dp", on.first > 4f)
            assertTrue("$mode off thumb not at the start: ${off.first} dp", off.first < -4f)
            assertTrue("$mode on thumb ${on.second} dp not larger than off ${off.second} dp", on.second - off.second >= 4f)
        }
    }

    /** The thumb inside a switch node: its centre's offset from the track centre and its width, in dp. */
    private fun thumb(image: Bitmap, box: Rect, card: Int): Pair<Float, Float> {
        val xs = box.left.toInt().coerceAtLeast(0) until box.right.toInt().coerceAtMost(image.width)
        val ys = box.top.toInt().coerceAtLeast(0) until box.bottom.toInt().coerceAtMost(image.height)
        var minX = Int.MAX_VALUE; var maxX = -1; var minY = Int.MAX_VALUE; var maxY = -1
        for (y in ys) for (x in xs) if (distance(image.getPixel(x, y) and 0xFFFFFF, card) > 24) {
            minX = minOf(minX, x); maxX = maxOf(maxX, x); minY = minOf(minY, y); maxY = maxOf(maxY, y)
        }
        assertTrue("no track found in $box", maxX > minX)
        val inset = (3f * density).toInt()
        // The centre band only: the stadium's rounded ends leave the card showing in a rectangle's corners.
        val band = (minY + maxY) / 2 - inset..(minY + maxY) / 2 + inset
        // The track fill is read on the straight top edge just inside the 2 dp border, above any thumb.
        val edge = (minX + (16f * density).toInt()..maxX - (16f * density).toInt()).map { x -> image.getPixel(x, minY + inset) and 0xFFFFFF }
        val fill = edge.groupingBy { it }.eachCount().maxBy { it.value }.key
        var tMin = Int.MAX_VALUE; var tMax = -1
        for (y in band) for (x in minX + inset..maxX - inset) if (distance(image.getPixel(x, y) and 0xFFFFFF, fill) > 60) {
            tMin = minOf(tMin, x); tMax = maxOf(tMax, x)
        }
        assertTrue("no thumb found in $box", tMax >= tMin)
        return ((tMin + tMax) / 2f - (minX + maxX) / 2f) / density to (tMax - tMin + 1) / density
    }

    /**
     * P2-AC4 on the real root: the App Lock switch calls once and its text nothing; the screenshot
     * switch asks first and stores only on accept; turning screenshots off stores without asking.
     * The device-credential result is the route's (`AppLockTogglePolicyTest`, unchanged).
     */
    @Test fun ac4SwitchesOwnTheTouchAndScreenshotsStoreOnlyOnAccept() {
        appLock = false
        scene.localeTag = "pl"
        scene.show { Root() }
        switches()[0].performScrollTo().performTouchInput { click(center) }
        assertEquals(listOf("appLock:true"), calls())
        listOf(R.string.app_lock_title, R.string.app_lock_desc, R.string.screenshots_allowed_title, R.string.screenshots_allowed_desc).forEach { tapText(it) }
        assertEquals("a tap on a switch row's text", listOf("appLock:true"), calls())
        assertDialog(false)

        switches()[1].performTouchInput { click(center) }
        assertDialog(true)
        assertEquals("the consent dialog stores nothing yet", listOf("appLock:true"), calls())
        composeRule.onNode(hasText(s(R.string.screenshots_allowed_dialog_confirm)) and hasClickAction()).performClick()
        assertDialog(false)
        assertEquals(listOf("appLock:true", "screenshots:true"), calls())

        switches()[1].performTouchInput { click(center) }
        assertDialog(true)
        val decline = composeRule.onAllNodes(hasClickAction() and hasAnyAncestor(isDialog())).fetchSemanticsNodes()
            .single { it.config.getOrElse(SemanticsProperties.Text) { emptyList() }.none { t -> t.text == s(R.string.screenshots_allowed_dialog_confirm) } }
        composeRule.onNode(SemanticsMatcher("decline") { it.id == decline.id }).performClick()
        assertDialog(false)
        switches()[1].performTouchInput { click(center) }
        assertDialog(true)
        Espresso.pressBack()
        assertDialog(false)
        assertEquals("declining and dismissing store nothing", listOf("appLock:true", "screenshots:true"), calls())

        composeRule.runOnIdle { screenshots = true }
        switches()[1].performTouchInput { click(center) }
        assertDialog(false)
        assertEquals(listOf("appLock:true", "screenshots:true", "screenshots:false"), calls())
    }

    private fun assertDialog(shown: Boolean) {
        composeRule.waitForIdle()
        val count = composeRule.onAllNodes(hasText(s(R.string.screenshots_allowed_dialog_title))).fetchSemanticsNodes().size
        assertEquals("consent dialog shown", if (shown) 1 else 0, count)
    }

    /**
     * P2-AC5 on 360 dp, PL and DE, 100 / 150 / 200 %, light and dark: both root switches are on
     * screen after a scroll, inside the window, at least 48 dp, under their own row title, and the
     * App Lock one reacts to a touch; no text is cut; the naming title and its value are whole.
     */
    @Test fun ac5RootSwitchesAndNamingValueOn360dp() {
        scene.widthDp = 360
        scene.show { Root() }
        val titles = listOf(R.string.app_lock_title, R.string.screenshots_allowed_title)
        val rowTitles = listOf(R.string.smart_naming_mode_title, R.string.settings_my_signature, R.string.app_lock_title, R.string.screenshots_allowed_title, R.string.settings_privacy_protection)
        val problems = mutableListOf<String>()
        var taps = 0
        listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { mode ->
            listOf("pl", "de").forEach { tag ->
                listOf(1f, 1.5f, 2f).forEach { scale ->
                    scene.update { scene.mode = mode; scene.localeTag = tag; scene.fontScale = scale }
                    val label = "$mode $tag x$scale"
                    composeRule.onNode(hasText(s(R.string.smart_naming_mode_title)) and HasTextLayout, useUnmergedTree = true).performScrollTo()
                    listOf(R.string.smart_naming_mode_title, R.string.smart_naming_mode_private).forEach { id ->
                        text(id).textCut()?.let { problems += "$label naming: $it" }
                    }
                    composeRule.onAllNodes(HasTextLayout, useUnmergedTree = true).fetchSemanticsNodes().forEach { n ->
                        n.cutIfShown()?.let { problems += "$label cut: ${it.take(80)}" }
                    }
                    titles.forEachIndexed { index, id ->
                        val node = switches()[index].performScrollTo().fetchSemanticsNode()
                        val box = node.boundsInRoot
                        val window = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
                        if (box.top < window.top || box.bottom > window.bottom || box.left < window.left || box.right > window.right) problems += "$label switch $index outside the window: $box"
                        switches()[index].assertTouchHeightIsEqualTo(48.dp)
                        if (box.width < 48f * density - 1f) problems += "$label switch $index narrower than 48 dp: $box"
                        val own = text(id).boundsInRoot
                        val between = rowTitles.filter { it != id }.mapNotNull { other ->
                            composeRule.onAllNodes(hasText(s(other)) and HasTextLayout, useUnmergedTree = true).fetchSemanticsNodes().firstOrNull()
                        }.filter { it.boundsInRoot.top > own.top && it.boundsInRoot.top < box.top }
                        if (own.top > box.top + 1f || between.isNotEmpty()) problems += "$label switch $index is not under '${s(id)}'"
                    }
                    switches()[0].performTouchInput { click(center) }
                    taps++
                    assertEquals("$label App Lock switch touches", taps, calls().count { it.startsWith("appLock") })
                    composeRule.onAllNodes(HasTextLayout, useUnmergedTree = true).fetchSemanticsNodes().forEach { n ->
                        n.cutIfShown()?.let { problems += "$label cut: ${it.take(80)}" }
                    }
                }
            }
        }
        problems.forEach { Log.i(TAG, "AC5 $it") }
        assertTrue("${problems.size} problems: ${problems.take(4)}", problems.isEmpty())
    }

    /** P2-AC5, the automatic PDF copies switch on the backup screen: reachable, 48 dp, inside its labelled row. */
    @Test fun ac5BackupAutoCopiesSwitchOn360dp() {
        scene.widthDp = 360
        scene.show { scene.Backup() }
        reveal(hasText(s(R.string.backup_pdf_copies_title)))
        composeRule.onAllNodes(hasClickAction() and hasText(s(R.string.backup_pdf_copies_title), substring = true))[0].performClick()
        composeRule.waitForIdle()
        listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { mode ->
            listOf("pl", "de").forEach { tag ->
                listOf(1f, 1.5f, 2f).forEach { scale ->
                    scene.update { scene.mode = mode; scene.localeTag = tag; scene.fontScale = scale }
                    val label = "$mode $tag x$scale"
                    reveal(isToggleable())
                    val box = switches()[0].performScrollTo().fetchSemanticsNode().boundsInRoot
                    switches()[0].assertTouchHeightIsEqualTo(48.dp)
                    assertTrue("$label narrower than 48 dp: $box", box.width >= 48f * density - 1f)
                    val window = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
                    assertTrue("$label outside the window: $box", box.top >= window.top && box.bottom <= window.bottom)
                    val row = composeRule.onAllNodes(hasClickAction() and hasText(s(R.string.backup_pdf_auto_title), substring = true)).fetchSemanticsNodes()
                        .filter { it.boundsInRoot.contains(box.center) }
                    assertEquals("$label the switch sits in the row that reads its title", 1, row.size)
                    composeRule.onAllNodes(HasTextLayout, useUnmergedTree = true).fetchSemanticsNodes().forEach { n ->
                        assertNull("$label cut", n.cutIfShown())
                    }
                }
            }
        }
    }

    /** P2-AC6: the signature note is text only, nothing in it is clickable. */
    @Test fun ac6SignatureNoteIsTextOnly() {
        scene.show { scene.Signature() }
        val note = s(R.string.signature_local_private_note)
        composeRule.onNode(hasText(note) and HasTextLayout, useUnmergedTree = true).performScrollTo()
        assertEquals(1, composeRule.onAllNodes(hasText(note) and HasTextLayout, useUnmergedTree = true).fetchSemanticsNodes().size)
        listOf(note, s(R.string.settings_signature_private_title)).forEach {
            assertEquals("'$it' clickable", 0, composeRule.onAllNodes(hasClickAction() and hasText(it, substring = true)).fetchSemanticsNodes().size)
        }
    }

    /** P2-AC6: the debug group shows only when the override exists, its switch calls once per tap, its text nothing. */
    @Test fun ac6DebugGroupOnlyWithTheOverrideAndOneCallPerTap() {
        scene.show { Root() }
        assertEquals(0, composeRule.onAllNodes(hasText(s(R.string.qa_pro_access_title))).fetchSemanticsNodes().size)
        assertEquals(2, switches().fetchSemanticsNodes().size)
        composeRule.runOnIdle { qaAvailable = true }
        composeRule.waitForIdle()
        reveal(hasText(s(R.string.qa_pro_access_title)))
        assertEquals(1, composeRule.onAllNodes(hasText(s(R.string.qa_pro_access_title))).fetchSemanticsNodes().size)
        val qa = switches()[switches().fetchSemanticsNodes().size - 1]
        qa.performScrollTo().performTouchInput { click(center) }
        assertEquals(listOf("qa:true"), calls())
        qa.performTouchInput { click(center) }
        assertEquals(listOf("qa:true", "qa:true"), calls())
        tapText(R.string.qa_pro_access_title)
        tapText(R.string.qa_pro_access_desc)
        assertEquals("a tap on the debug row's text", listOf("qa:true", "qa:true"), calls())
    }

    /** P2-AC7: captures at 412 dp, Polish, light and dark, top and bottom of the list. Pulled by the worker, never committed. */
    @Test fun capturesAc7() {
        scene.localeTag = "pl"
        scene.widthDp = 412
        scene.show { Root() }
        listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { mode ->
            scene.update { scene.mode = mode }
            reveal(hasText(s(R.string.upgrade_to_pro)))
            save("root-${mode.name.lowercase()}-top")
            reveal(hasText(s(R.string.version)))
            save("root-${mode.name.lowercase()}-bottom")
        }
    }

    private fun save(name: String) {
        composeRule.waitForIdle()
        val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        val directory = File(composeRule.activity.getExternalFilesDir(null), "opcje-b-p2").apply { mkdirs() }
        File(directory, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun Bitmap.rgb(x: Float, y: Float) = getPixel(x.toInt().coerceIn(0, width - 1), y.toInt().coerceIn(0, height - 1)) and 0xFFFFFF

    private fun hex(c: Int) = "%06X".format(c)

    private fun distance(a: Int, b: Int) = listOf(16, 8, 0).sumOf { abs(((a shr it) and 0xFF) - ((b shr it) and 0xFF)) }

    private fun ratio(a: Int, b: Int): Double {
        val l1 = luminance(a)
        val l2 = luminance(b)
        return (maxOf(l1, l2) + 0.05) / (minOf(l1, l2) + 0.05)
    }

    private fun luminance(rgb: Int): Double {
        fun channel(v: Int): Double {
            val c = v / 255.0
            return if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * channel((rgb shr 16) and 0xFF) + 0.7152 * channel((rgb shr 8) and 0xFF) + 0.0722 * channel(rgb and 0xFF)
    }

    private companion object {
        const val TAG = "SettingsRootB"
    }
}
