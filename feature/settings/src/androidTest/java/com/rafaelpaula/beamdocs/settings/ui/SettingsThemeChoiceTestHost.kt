package com.rafaelpaula.beamdocs.settings.ui

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.rememberBeamSegmentLabelWidths
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNamingMode
import com.rafaelpaula.beamdocs.settings.ui.components.SettingsThemeChoiceTags
import java.io.File

/**
 * The real Opcje root over fake state for the theme choice on its row (M1): the stored mode is a
 * test field standing in for the repository, every call of `onThemeChanged` is recorded, and the
 * label widths the switch rule reads are measured in the scene's own locale and font scale with the
 * control's own measurer. Synthetic state only; nothing private is logged.
 */
internal class ThemeChoiceHost(private val rule: AndroidComposeTestRule<*, ComponentActivity>) {
    val scene = SettingsBScene(rule)
    var stored by mutableStateOf(ThemeMode.SYSTEM)

    /** False stands for another tab: the root leaves the composition. */
    var rootShown by mutableStateOf(true)

    private val calls = mutableListOf<ThemeMode>()

    /** The rule's label widths for the current scene, from the last composition. */
    var labelWidths: List<Dp> = emptyList()
        private set

    val modes = listOf(ThemeMode.SYSTEM, ThemeMode.LIGHT, ThemeMode.DARK)

    fun calls(): List<ThemeMode> = rule.runOnIdle { calls.toList() }

    fun clearCalls() = rule.runOnIdle { calls.clear() }

    @Composable
    fun Root() {
        if (!rootShown) {
            Box(Modifier.fillMaxSize())
            return
        }
        val labels = listOf(R.string.theme_system, R.string.theme_light, R.string.theme_dark).map { stringResource(it) }
        val widths = rememberBeamSegmentLabelWidths(labels)
        SideEffect { labelWidths = widths }
        SettingsScreen(
            binding = SettingsScreenBinding(
                general = SettingsGeneralBinding(stored, "system", DocumentNamingMode.PRIVATE, { calls += it }, {}, {}),
                privacy = SettingsPrivacyBinding(appLockEnabled = false, screenshotsAllowed = false, {}, {}, {}),
                pro = SettingsProBinding(isPro = false, onUpgradeClick = {}, qaOverrideAvailable = false, qaOverrideEnabled = false, onQaOverrideChanged = {}),
                entries = SettingsEntriesBinding(hasSavedSignature = false, onSignatureClick = {}, onBackupClick = {}),
                about = SettingsAboutBinding(versionName = "1.0", versionCode = 1)
            ),
            platform = SettingsPlatformHost(
                isDeviceCredentialAvailable = { true },
                requestDeviceCredential = { },
                openPrivacyPolicy = {},
                openStoreListing = {}
            )
        )
    }

    fun show(localeTag: String, widthDp: Int, fontScale: Float, mode: ThemeMode = ThemeMode.LIGHT) {
        scene.localeTag = localeTag
        scene.widthDp = widthDp
        scene.fontScale = fontScale
        scene.mode = mode
        scene.show { Root() }
        reveal()
    }

    fun set(widthDp: Int = scene.widthDp ?: 412, fontScale: Float = scene.fontScale, localeTag: String? = scene.localeTag) {
        scene.update {
            scene.widthDp = widthDp
            scene.fontScale = fontScale
            scene.localeTag = localeTag
        }
        reveal()
    }

    val title: String get() = scene.string(R.string.theme)

    fun label(mode: ThemeMode): String = scene.string(
        when (mode) {
            ThemeMode.SYSTEM -> R.string.theme_system
            ThemeMode.LIGHT -> R.string.theme_light
            ThemeMode.DARK -> R.string.theme_dark
        }
    )

    /** Brings the theme row of the lazy list into composition and onto the screen. */
    fun reveal() {
        rule.onAllNodes(hasScrollToNodeAction())[0].performScrollToNode(hasContentDescription(title))
        rule.waitForIdle()
    }

    fun group(): SemanticsNode = rule.onNode(hasContentDescription(title), useUnmergedTree = true).fetchSemanticsNode()

    /** "switch" or "radio": which form the row shows now. */
    fun form(): String {
        val switch = rule.onAllNodes(hasTestTag(SettingsThemeChoiceTags.Switch), useUnmergedTree = true).fetchSemanticsNodes().size
        val radio = rule.onAllNodes(hasTestTag(SettingsThemeChoiceTags.RadioRows), useUnmergedTree = true).fetchSemanticsNodes().size
        check(switch + radio == 1) { "theme row shows $switch switch and $radio radio forms" }
        return if (switch == 1) "switch" else "radio"
    }

    fun option(mode: ThemeMode) = rule.onNode(hasTestTag(SettingsThemeChoiceTags.option(mode)), useUnmergedTree = true)

    fun optionNode(mode: ThemeMode): SemanticsNode = option(mode).fetchSemanticsNode()

    fun isSelected(mode: ThemeMode): Boolean = optionNode(mode).config.getOrElse(SemanticsProperties.Selected) { false }

    /** The one laid-out text node of [mode]'s label inside its option. */
    fun labelNode(mode: ThemeMode): SemanticsNode = rule.onAllNodes(
        hasText(label(mode)) and HasTextLayout and hasAnyAncestor(hasTestTag(SettingsThemeChoiceTags.option(mode))),
        useUnmergedTree = true
    ).fetchSemanticsNodes().single()

    fun image(): Bitmap {
        rule.waitForIdle()
        return rule.onRoot().captureToImage().asAndroidBitmap()
    }

    fun save(directory: String, name: String) {
        val bitmap = image()
        val folder = File(rule.activity.getExternalFilesDir(null), directory).apply { mkdirs() }
        File(folder, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}

internal fun Bitmap.rgbAt(x: Float, y: Float) = getPixel(x.toInt().coerceIn(0, width - 1), y.toInt().coerceIn(0, height - 1)) and 0xFFFFFF

/** Relative luminance (WCAG) of an RGB pixel: the pixel with its colour removed. */
internal fun luminanceOf(rgb: Int): Double {
    fun channel(v: Int): Double {
        val c = v / 255.0
        return if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
    }
    return 0.2126 * channel((rgb shr 16) and 0xFF) + 0.7152 * channel((rgb shr 8) and 0xFF) + 0.0722 * channel(rgb and 0xFF)
}

internal fun Rect.containsWithSlack(other: Rect, slack: Float = 0.5f) =
    other.left >= left - slack && other.right <= right + slack && other.top >= top - slack && other.bottom <= bottom + slack
