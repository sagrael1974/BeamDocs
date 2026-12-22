package com.rafaelpaula.beamdocs.settings.ui

import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.hasText
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNamingMode
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerOutput
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem
import java.util.Locale

/**
 * The Settings screens as the app hosts them (`opcje-b-optin`): the real screens over fake state,
 * inside the app theme and `BeamScreenTheme(BeamScreen.Settings)` exactly as `SettingsTheme` wraps
 * the four routes ([SettingsTestScene]). Mode, locale, font scale and width come from the
 * composition, never from the emulator; a [localeTag] of null is the device locale, which popup
 * windows (sheets, dialogs) always read. Synthetic state only; nothing is logged.
 */
internal class SettingsBScene(private val rule: AndroidComposeTestRule<*, ComponentActivity>) {
    var mode by mutableStateOf(ThemeMode.LIGHT)
    var localeTag by mutableStateOf<String?>(null)
    var fontScale by mutableFloatStateOf(1f)

    /** The scene's width in dp; null fills the window. */
    var widthDp by mutableStateOf<Int?>(null)

    /** The screen design the scene hosts; null is the plain app theme (a comparison only). */
    var screen by mutableStateOf<BeamScreen?>(BeamScreen.Settings)

    val fixture = BackupScreenFixture()

    /** How many times a subpage's Back called back. */
    var backCalls = 0
        private set

    fun show(content: @Composable () -> Unit) {
        rule.setContent { Host(content) }
        rule.waitForIdle()
    }

    @Composable
    private fun Host(content: @Composable () -> Unit) {
        val size = widthDp?.let { Modifier.size(width = it.dp, height = SCENE_HEIGHT) } ?: Modifier.fillMaxSize()
        Box(modifier = size) {
            SettingsTestScene(localeTag?.let(Locale::forLanguageTag), fontScale, mode, screen) { content() }
        }
    }

    fun update(block: () -> Unit) {
        rule.runOnIdle(block)
        rule.waitForIdle()
    }

    /** Strings of the scene's own locale, which the activity's resources do not follow. */
    fun string(id: Int, vararg args: Any): String {
        val tag = localeTag ?: return rule.activity.resources.getString(id, *args)
        val configuration = Configuration(rule.activity.resources.configuration)
            .apply { setLocale(Locale.forLanguageTag(tag)) }
        return rule.activity.createConfigurationContext(configuration).resources.getString(id, *args)
    }

    /** The RGB of the first text node reading [text], from the style the text was laid out with. */
    fun textColor(text: String, last: Boolean = false): Int {
        val nodes = rule.onAllNodes(hasText(text) and HasTextLayout, useUnmergedTree = true)
        return textColorOf((if (last) nodes.onLast() else nodes.onFirst()).fetchSemanticsNode())
    }

    fun textColorOf(node: androidx.compose.ui.semantics.SemanticsNode): Int {
        val layouts = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        return layouts.first().layoutInput.style.color.toArgb() and 0xFFFFFF
    }

    @Composable
    fun Root() = SettingsScreen(binding = rootBinding(), platform = platformHost())

    @Composable
    fun Backup() = fixture.Screen(onNavigateBack = { backCalls++ })

    /** How many times the signature screen opened the drawing surface. */
    var drawingsOpened = 0
        private set

    /** The signature screen, empty, or with [signature] as the saved one: a bitmap the test drew. */
    @Composable
    fun Signature(signature: Bitmap? = null) = SignatureSettingsScreen(
        savedSignature = signature?.let { SignatureItem(ref = "synthetic-ref", createdAt = 0L) },
        signatureBitmap = signature,
        isImportingSignature = false,
        snackbarHostState = remember { SnackbarHostState() },
        sources = SignatureSources(
            onImage = {},
            onPdf = { _: ScannerOutput -> },
            onDrawn = {},
            drawingSurface = { _, _ -> LaunchedEffect(Unit) { drawingsOpened++ } }
        ),
        onDeleteSignature = {},
        onNavigateBack = { backCalls++ }
    )

    @Composable
    fun Privacy() = SettingsPrivacyScreen(onNavigateBack = { backCalls++ })

    private fun rootBinding() = SettingsScreenBinding(
        general = SettingsGeneralBinding(ThemeMode.SYSTEM, "system", DocumentNamingMode.PRIVATE, {}, {}, {}),
        privacy = SettingsPrivacyBinding(appLockEnabled = false, screenshotsAllowed = false, {}, {}, {}),
        pro = SettingsProBinding(isPro = false, onUpgradeClick = {}, qaOverrideAvailable = false, qaOverrideEnabled = false, onQaOverrideChanged = {}),
        entries = SettingsEntriesBinding(hasSavedSignature = false, onSignatureClick = {}, onBackupClick = {}),
        about = SettingsAboutBinding(versionName = "1.0", versionCode = 1)
    )

    private fun platformHost() = SettingsPlatformHost(
        isDeviceCredentialAvailable = { true },
        requestDeviceCredential = { },
        openPrivacyPolicy = {},
        openStoreListing = {}
    )

    companion object {
        val SCENE_HEIGHT = 892.dp
    }
}
