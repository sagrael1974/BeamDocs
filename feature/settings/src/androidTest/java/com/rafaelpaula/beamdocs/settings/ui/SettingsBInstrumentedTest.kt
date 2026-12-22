package com.rafaelpaula.beamdocs.settings.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSubpage
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import java.io.File
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The four Settings screens in Redesign B (`opcje-b-optin`, P1-AC2, AC4, AC5, AC7), hosted exactly as
 * `SettingsTheme` wraps the routes ([SettingsBScene]). Colours are read against the `redesignB`
 * literals of `docs/design.md`: pixels where the colour is a fill, the laid-out text style where it
 * is a text colour. That the production routes use the wrapper is the call-site test's contract.
 * Synthetic state only.
 */
@RunWith(AndroidJUnit4::class)
class SettingsBInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = SettingsBScene(composeRule)

    private class Look(
        val mode: ThemeMode, val page: Int, val card: Int, val text: Int, val textSub: Int, val textMuted: Int,
        val primary: Int, val primaryLabel: Int, val heroContainer: Int, val heroTitle: Int, val heroBody: Int
    )

    private val light = Look(ThemeMode.LIGHT, 0xF2F5FC, 0xFFFFFF, 0x0B1530, 0x3E4A66, 0x556080, 0x1D4ED8, 0x1D4ED8, 0x0B1640, 0xFFFFFF, 0xD6E2FF)
    private val dark = Look(ThemeMode.DARK, 0x0C0F17, 0x1B2030, 0xE8EBF2, 0xA7AEC2, 0x8F97AD, 0x3D6BF0, 0x9DB8FF, 0x1E2C57, 0xE8EBF2, 0xC9D6F2)
    private val looks = listOf(light, dark)

    /** [anchor] sits on the group card; [body] reads [body]'s colour; [heroTitle], where a screen has a hero card (P3), sits on it above [body]. */
    private class Surface(
        val name: String, val title: Int, val anchor: Int, val body: Int,
        val bodyRole: (Look) -> Int, val heroTitle: Int? = null, val disc: Int? = null, val panel: Int? = null, val show: @Composable (SettingsBScene) -> Unit
    )

    private val root = Surface("root", R.string.options, R.string.settings_data_backup, R.string.settings_data_backup_desc, { it.textSub }, disc = R.string.settings_privacy_protection) { it.Root() }
    private val backup = Surface("backup", R.string.settings_data_backup, R.string.backup_beamdocs_desc, R.string.backup_beamdocs_desc, { it.textMuted }, panel = R.string.backup_shared_folder_title) { it.Backup() }
    private val signature = Surface("signature", R.string.settings_my_signature, R.string.settings_my_signature_desc, R.string.settings_my_signature_desc, { it.textSub }) { it.Signature() }
    private val privacy = Surface("privacy", R.string.settings_privacy_security_section, R.string.privacy_local_storage_desc, R.string.privacy_beamdocs_body_short, { it.heroBody }, heroTitle = R.string.privacy_beamdocs_title, disc = R.string.privacy_local_storage) { it.Privacy() }
    private val surfaces = listOf(root, backup, signature, privacy)

    private val density get() = composeRule.density.density

    private fun open(surface: Surface, widthDp: Int? = null) {
        scene.widthDp = widthDp
        scene.show { surface.show(scene) }
    }

    private fun inMode(look: Look) = scene.update { scene.mode = look.mode }

    private fun ac2(surface: Surface) {
        open(surface)
        looks.forEach { look ->
            inMode(look)
            val label = "${surface.name} ${look.mode}"
            val image = composeRule.onRoot().captureToImage().asAndroidBitmap()
            assertNear("$label page", look.page, image.getPixel(2, image.height / 2))
            val anchor = composeRule.onAllNodes(hasText(scene.string(surface.anchor)), useUnmergedTree = true).onFirst()
                .fetchSemanticsNode().boundsInRoot
            assertNear("$label group card", look.card, image.getPixel((anchor.left - 3f).toInt(), anchor.center.y.toInt()))
            assertEquals("$label title", look.text, scene.textColor(scene.string(surface.title)))
            assertEquals("$label body", surface.bodyRole(look), scene.textColor(scene.string(surface.body)))
            surface.heroTitle?.let { heroTitle ->
                assertEquals("$label hero title", look.heroTitle, scene.textColor(scene.string(heroTitle)))
                listOf(heroTitle, surface.body).forEach { id ->
                    val box = composeRule.onNode(hasText(scene.string(id)) and HasTextLayout, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
                    assertNear("$label hero container", look.heroContainer, image.getPixel((box.left - 3f).toInt(), box.center.y.toInt()))
                }
            }
        }
    }

    @Test fun ac2RootReadsTheBRoles() = ac2(root)
    @Test fun ac2BackupReadsTheBRoles() = ac2(backup)
    @Test fun ac2SignatureReadsTheBRoles() = ac2(signature)
    @Test fun ac2PrivacyReadsTheBRoles() = ac2(privacy)

    /** P1-AC4: every text on the four screens meets 4.5:1 against what it sits on, and none is the dark `primary`. */
    @Test fun ac4Root() = contrast(root)
    @Test fun ac4Backup() = contrast(backup)
    @Test fun ac4Signature() = contrast(signature)
    @Test fun ac4Privacy() = contrast(privacy)

    private fun contrast(surface: Surface) {
        open(surface)
        looks.forEach { look ->
            inMode(look)
            val image = composeRule.onRoot().captureToImage().asAndroidBitmap()
            val worst = mutableListOf<String>()
            composeRule.onAllNodes(HasTextLayout, useUnmergedTree = true).fetchSemanticsNodes().forEach { node ->
                val color = scene.textColorOf(node)
                val box = node.boundsInRoot
                val x = (box.left + 1f).toInt().coerceIn(0, image.width - 1)
                val y = (box.top + 1f).toInt().coerceIn(0, image.height - 1)
                if (box.width <= 0f || box.right < 0f || box.bottom > image.height) return@forEach
                val ratio = ratio(color, image.getPixel(x, y) and 0xFFFFFF)
                Log.i(TAG, "${surface.name} ${look.mode} text ${"%06X".format(color)} on ${"%06X".format(image.getPixel(x, y) and 0xFFFFFF)} = ${"%.2f".format(ratio)}")
                if (ratio < 4.5) worst += "${"%06X".format(color)} ${"%.2f".format(ratio)}"
                assertTrue("${surface.name} ${look.mode}: text in the dark primary", look.mode != ThemeMode.DARK || color != look.primary)
            }
            assertTrue("${surface.name} ${look.mode} below 4.5:1: $worst", worst.isEmpty())
        }
    }

    /** P1-AC4, icons: every icon-sized mark on the page or a group card meets 3:1 against it, in light and dark. */
    @Test fun ac4IconsRoot() = icons(root, minimum = 10)
    @Test fun ac4IconsBackup() = icons(backup, minimum = 2)
    @Test fun ac4IconsSignature() = icons(signature, minimum = 1)

    /**
     * B2: the backup card's inner panel has the page fill and its disc the card fill (the board), in
     * light and dark: the panel stays apart from the card, text on it meets 4.5:1 and the icon on the
     * disc 3:1. The measured ratios go to `kopia-b-b2/panel-contrast.txt` in the app's files and to the log.
     */
    @Test fun ac4BackupPanelTone() {
        open(backup)
        val lines = mutableListOf<String>()
        val low = mutableListOf<String>()
        looks.forEach { look ->
            inMode(look)
            val image = composeRule.onRoot().captureToImage().asAndroidBitmap()
            fun at(x: Float, y: Float) = image.getPixel(x.toInt(), y.toInt()) and 0xFFFFFF
            val title = composeRule.onNode(hasText(scene.string(R.string.backup_shared_folder_title)) and HasTextLayout, useUnmergedTree = true)
                .fetchSemanticsNode().boundsInRoot
            val anchor = composeRule.onNode(hasText(scene.string(R.string.backup_beamdocs_desc)) and HasTextLayout, useUnmergedTree = true)
                .fetchSemanticsNode().boundsInRoot
            val panel = at(title.left - 3f, title.center.y)
            val card = at(anchor.left - 3f, anchor.center.y)
            val discX = title.left - (BeamUi.settingsGroupedRowGap.value + BeamUi.settingsRowIconDisc.value / 2f) * density
            // In the disc's ring, clear of its 24 dp icon.
            val disc = at(discX - 16f * density, title.bottom)
            assertNear("${look.mode} panel is the page", look.page, panel)
            assertNear("${look.mode} disc is the card", look.card, disc)
            val reach = (BeamUi.iconLg.value / 2f) * density
            var icon = 0.0
            for (y in (title.top - reach).toInt()..(title.bottom + reach).toInt()) {
                for (x in (discX - reach).toInt()..(discX + reach).toInt()) icon = maxOf(icon, ratio(at(x.toFloat(), y.toFloat()), disc))
            }
            val texts = listOf("text" to look.text, "textSub" to look.textSub, "textMuted" to look.textMuted) +
                listOf(R.string.backup_shared_folder_title, R.string.backup_android_folder_note, R.string.backup_beamdocs_last_title)
                    .map { id -> "on panel '${id}'" to scene.textColor(scene.string(id)) }
            val panelVsCard = ratio(panel, card)
            lines += "${look.mode} panel ${"%06X".format(panel)} card ${"%06X".format(card)} disc ${"%06X".format(disc)} panel/card ${"%.2f".format(panelVsCard)} icon/disc ${"%.2f".format(icon)}"
            if (panelVsCard < 1.05) low += "${look.mode} panel/card ${"%.2f".format(panelVsCard)}"
            if (icon < 3.0) low += "${look.mode} icon/disc ${"%.2f".format(icon)}"
            texts.forEach { (name, color) ->
                val r = ratio(color, panel)
                lines += "${look.mode} $name ${"%06X".format(color)} on panel = ${"%.2f".format(r)}"
                if (r < 4.5) low += "${look.mode} $name ${"%.2f".format(r)}"
            }
        }
        lines.forEach { Log.i(TAG, "panel $it") }
        File(composeRule.activity.getExternalFilesDir(null), "kopia-b-b2").apply { mkdirs() }
            .resolve("panel-contrast.txt").writeText(lines.joinToString("\n"))
        assertTrue("panel contrast: $low", low.isEmpty())
    }
    /** P3: Back, the hero's shield on its tile (two marks: the outline and the tick) and the three facts' icons on their discs. */
    @Test fun ac4IconsPrivacy() = icons(privacy, minimum = 6)

    /**
     * The icons carry no semantics, so they are found in the capture: pixels that are neither the page
     * nor the card colour and lie outside every text box are grouped (8-connected); a group between
     * 5 and 32 dp each way is an icon, measured as its pixel farthest in contrast from the surface
     * left of it; a row's icon disc (P2) and the hero's tile (P3) count as surfaces. Marks on any other fill (the Pro card disc and its icon) and anything below the fold are not measured.
     */
    private fun icons(surface: Surface, minimum: Int) {
        open(surface)
        looks.forEach { look ->
            inMode(look)
            val image = composeRule.onRoot().captureToImage().asAndroidBitmap()
            val w = image.width
            val h = image.height
            val px = IntArray(w * h).also { image.getPixels(it, 0, w, 0, 0, w, h) }
            fun far(c: Int, ref: Int) = listOf(16, 8, 0).sumOf { abs(((c shr it) and 0xFF) - ((ref shr it) and 0xFF)) } > 12
            // Since P2 the root rows carry their icon in a disc: the disc is a surface the icon sits on, sampled in its ring.
            val surfaces = listOf(look.page, look.card) + listOfNotNull(surface.disc?.let { anchor ->
                val title = composeRule.onNode(hasText(scene.string(anchor)) and HasTextLayout, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
                val x = title.left - (BeamUi.settingsGroupedRowGap.value + BeamUi.settingsRowIconDisc.value / 2f) * density
                image.getPixel(x.toInt(), (title.center.y + 17f * density).toInt()) and 0xFFFFFF
            }) + listOfNotNull(surface.panel?.let { anchor ->
                // B1: the backup card's inner panel is a surface; its row discs take the card fill (the board).
                val title = composeRule.onNode(hasText(scene.string(anchor)) and HasTextLayout, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
                image.getPixel((title.left - 3f).toInt(), title.center.y.toInt()) and 0xFFFFFF
            }) + listOfNotNull(surface.heroTitle?.let { anchor ->
                // P3: the hero's tile stands above its title; sampled at its start edge, clear of the shield.
                val title = composeRule.onNode(hasText(scene.string(anchor)) and HasTextLayout, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
                val y = title.top - (BeamUi.space12.value + BeamSubpage.heroTile.value / 2f) * density
                image.getPixel((title.left + 6f * density).toInt(), y.toInt()) and 0xFFFFFF
            })
            val ink = BooleanArray(w * h) { i -> surfaces.all { far(px[i] and 0xFFFFFF, it) } }
            composeRule.onAllNodes(HasTextLayout, useUnmergedTree = true).fetchSemanticsNodes().forEach { node ->
                val box = node.boundsInRoot
                for (y in (box.top.toInt() - 2).coerceAtLeast(0)..(box.bottom.toInt() + 2).coerceAtMost(h - 1)) {
                    for (x in (box.left.toInt() - 2).coerceAtLeast(0)..(box.right.toInt() + 2).coerceAtMost(w - 1)) ink[y * w + x] = false
                }
            }
            val seen = BooleanArray(w * h)
            val low = mutableListOf<String>()
            var found = 0
            var other = 0
            for (start in ink.indices) {
                if (!ink[start] || seen[start]) continue
                var minX = w; var maxX = 0; var minY = h; var maxY = 0
                val members = ArrayList<Int>()
                val stack = ArrayDeque<Int>().apply { add(start) }
                seen[start] = true
                while (stack.isNotEmpty()) {
                    val i = stack.removeLast()
                    members += i
                    val x = i % w; val y = i / w
                    minX = minOf(minX, x); maxX = maxOf(maxX, x); minY = minOf(minY, y); maxY = maxOf(maxY, y)
                    for (dy in -1..1) for (dx in -1..1) {
                        val nx = x + dx; val ny = y + dy
                        if (nx !in 0 until w || ny !in 0 until h) continue
                        val j = ny * w + nx
                        if (ink[j] && !seen[j]) { seen[j] = true; stack.add(j) }
                    }
                }
                val widthDp = (maxX - minX + 1) / density
                val heightDp = (maxY - minY + 1) / density
                if (widthDp !in 5f..32f || heightDp !in 5f..32f) continue
                val bg = px[((minY + maxY) / 2) * w + (minX - 3).coerceAtLeast(0)] and 0xFFFFFF
                if (!surfaces.any { !far(bg, it) }) { other++; continue }
                found++
                val best = members.maxOf { ratio(px[it] and 0xFFFFFF, bg) }
                Log.i(TAG, "${surface.name} ${look.mode} icon at ${(minX / density).toInt()},${(minY / density).toInt()} dp on ${"%06X".format(bg)} = ${"%.2f".format(best)}")
                if (best < 3.0) low += "icon at ${(minX / density).toInt()},${(minY / density).toInt()} dp, ${"%.2f".format(best)} on ${"%06X".format(bg)}"
            }
            Log.i(TAG, "${surface.name} ${look.mode}: $found icons measured, $other marks on another fill skipped")
            assertTrue("${surface.name} ${look.mode}: only $found icons found, expected at least $minimum", found >= minimum)
            assertTrue("${surface.name} ${look.mode} icons below 3:1: $low", low.isEmpty())
        }
    }

    /**
     * P1-AC5: nothing cut under Redesign B on a 360 dp window at 100, 150 and 200 %, in Polish and
     * German. Absolute: every cut text fails, whatever the old theme did (Rafael 2026-12-19).
     */
    private fun sweep(surface: Surface) {
        open(surface, widthDp = 360)
        val cut = mutableListOf<String>()
        listOf("pl", "de").forEach { tag ->
            listOf(1f, 1.5f, 2f).forEach { scale ->
                scene.update { scene.localeTag = tag; scene.fontScale = scale }
                composeRule.onAllNodes(HasTextLayout, useUnmergedTree = true).fetchSemanticsNodes().forEach { node ->
                    node.textCut()?.let { cut += "$tag x$scale '${node.textValue().take(40)}' ${it.substringAfter("': ")}" }
                }
            }
        }
        cut.forEach { Log.i(TAG, "${surface.name} cut: $it") }
        Log.i(TAG, "${surface.name} sweep: ${cut.size} cut")
        assertTrue("${surface.name}: ${cut.size} text cut under Settings: ${cut.take(3)}", cut.isEmpty())
    }

    /**
     * The sweep's detector sees both kinds of cut the module uses: an ellipsized line and lines clipped
     * at `maxLines`. The texts carry a theme style as the screens do: with the bare default style the
     * semantics layout (API 33) came back 14 px a line and read a clipped text as whole.
     */
    @Test fun ac5DetectorSeesEllipsisAndClip() {
        val long = "Gerätesperre verlangen, nachdem BeamDocs kurz im Hintergrund war."
        composeRule.setContent {
            Column(Modifier.width(120.dp)) {
                Text(long, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(long, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Clip)
                Text(long, style = MaterialTheme.typography.bodyMedium)
            }
        }
        val nodes = composeRule.onAllNodes(HasTextLayout, useUnmergedTree = true).fetchSemanticsNodes()
        assertEquals(3, nodes.size)
        assertTrue("ellipsis not seen", nodes[0].textCut() != null)
        assertTrue("clip not seen", nodes[1].textCut() != null)
        assertNull("whole text read as cut: ${nodes[2].textCut()}", nodes[2].textCut())
    }

    @Test fun ac5RootIsNotCutOn360dp() = sweep(root)
    @Test fun ac5BackupIsNotCutOn360dp() = sweep(backup)
    @Test fun ac5SignatureIsNotCutOn360dp() = sweep(signature)
    @Test fun ac5PrivacyIsNotCutOn360dp() = sweep(privacy)

    /** P1-AC7: captures of the four screens, light and dark, 412 dp, Polish. Files are pulled by the worker, never committed. */
    private fun capture(surface: Surface) {
        scene.localeTag = "pl"
        open(surface, widthDp = 412)
        looks.forEach { look ->
            inMode(look)
            val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
            val directory = File(composeRule.activity.getExternalFilesDir(null), "opcje-b-p1").apply { mkdirs() }
            File(directory, "${surface.name}-${look.mode.name.lowercase()}.png").outputStream()
                .use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test fun capturesRoot() = capture(root)
    @Test fun capturesBackup() = capture(backup)
    @Test fun capturesSignature() = capture(signature)
    @Test fun capturesPrivacy() = capture(privacy)

    /** P1-AC5 by eye: the root screen in German at 200 % on 360 dp, scrolled to the App Lock row. Never committed. */
    @Test fun capturesRootGermanLargeText() {
        scene.localeTag = "de"
        scene.fontScale = 2f
        open(root, widthDp = 360)
        composeRule.onAllNodes(hasText(scene.string(R.string.app_lock_desc)), useUnmergedTree = true).onFirst().performScrollTo()
        composeRule.waitForIdle()
        val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        val directory = File(composeRule.activity.getExternalFilesDir(null), "opcje-b-p1").apply { mkdirs() }
        File(directory, "root-de-200-360.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun assertNear(label: String, expected: Int, actual: Int, tolerance: Int = 2) {
        val ok = listOf(16, 8, 0).all { shift -> abs(((expected shr shift) and 0xFF) - ((actual shr shift) and 0xFF)) <= tolerance }
        assertTrue("$label: expected ${"%06X".format(expected)}, was ${"%06X".format(actual and 0xFFFFFF)}", ok)
    }

    private companion object {
        const val TAG = "SettingsB"
    }
}
