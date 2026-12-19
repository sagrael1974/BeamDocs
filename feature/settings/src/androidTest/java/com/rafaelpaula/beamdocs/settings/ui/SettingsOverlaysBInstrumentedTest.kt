package com.rafaelpaula.beamdocs.settings.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast

import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.settings.ui.components.AutoRestorePreviewSheet
import com.rafaelpaula.beamdocs.settings.ui.components.DeleteSignatureConfirmationDialog
import com.rafaelpaula.beamdocs.settings.ui.components.EncryptedBackupCreateDialog
import com.rafaelpaula.beamdocs.settings.ui.components.EncryptedBackupPasswordDialog
import com.rafaelpaula.beamdocs.settings.ui.components.SignatureSourceSelectionSheet
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The Settings sheets and dialogs in Redesign B (`opcje-b-optin`, P1-AC3): theme, language and
 * naming sheets (opened from the real root screen), the screenshot consent dialog, both backup
 * password dialogs, the PDF import sheet, the signature source sheet and the delete-signature
 * dialog (rendered directly), in light and dark. Measured: the container (sheet `surface-high`,
 * dialog `surface-raised`, both `#E6EBF5` / `#1B2030`), the title text and one action label,
 * each in the overlay's own window. `DrawSignatureDialog` is `SettingsThemeDrawSignatureInstrumentedTest`
 * in `:app`. Synthetic state only; popup windows read the device locale, so the scene stays on it.
 */
@RunWith(AndroidJUnit4::class)
class SettingsOverlaysBInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = SettingsBScene(composeRule)

    private class Look(val mode: ThemeMode, val container: Int, val text: Int, val labels: Set<Int>)

    // Labels allowed on an action: on-surface, text-sub, text-muted, text-disabled (a confirm waiting for a password), primary-label, on-primary, error text.
    private val light = Look(ThemeMode.LIGHT, 0xE6EBF5, 0x0B1530, setOf(0x0B1530, 0x3E4A66, 0x556080, 0x8A93AD, 0x1D4ED8, 0xFFFFFF, 0xB3261E))
    private val dark = Look(ThemeMode.DARK, 0x1B2030, 0xE8EBF2, setOf(0xE8EBF2, 0xA7AEC2, 0x8F97AD, 0x626A80, 0x9DB8FF, 0xFFFFFF, 0xF2B8B5))
    private val looks = listOf(light, dark)

    private fun check(name: String, title: Int, label: Int, open: () -> Unit = {}, containerProbe: Boolean = true, content: @Composable () -> Unit) {
        scene.show(content)
        open()
        composeRule.waitForIdle()
        looks.forEach { look ->
            scene.update { scene.mode = look.mode }
            composeRule.waitForIdle()
            val titleText = scene.string(title)
            if (containerProbe) {
                val container = runCatching {
                    composeRule.onAllNodes(hasText(titleText), useUnmergedTree = true).onLast().captureToImage().asAndroidBitmap().getPixel(0, 0)
                }.getOrElse {
                    // The title's own node cannot be captured in every window: read the dialog frame beside its left edge.
                    val frame = composeRule.onNode(isDialog()).captureToImage().asAndroidBitmap()
                    frame.getPixel(3, frame.height / 2)
                } and 0xFFFFFF
                assertNear("$name ${look.mode} container", look.container, container)
            }
            assertTrue("$name ${look.mode} title ${"%06X".format(scene.textColor(titleText, last = true))}", scene.textColor(titleText, last = true) == look.text)
            val labelColor = scene.textColor(scene.string(label), last = true)
            assertTrue("$name ${look.mode} label ${"%06X".format(labelColor)} is not a B role", labelColor in look.labels)
        }
    }

    private fun openFromRoot(row: Int) {
        composeRule.onAllNodes(hasText(scene.string(row))).onFirst().performScrollTo().performClick()
    }

    @Test
    fun themeSheet() = check("theme sheet", R.string.choose_theme, R.string.theme_light, { openFromRoot(R.string.theme) }) { scene.Root() }

    @Test
    fun languageSheet() = check("language sheet", R.string.choose_language, R.string.language_pl, { openFromRoot(R.string.language) }) { scene.Root() }

    @Test
    fun namingSheet() = check("naming sheet", R.string.smart_naming_mode_choose, R.string.smart_naming_mode_private, { openFromRoot(R.string.smart_naming_mode_title) }) { scene.Root() }

    @Test
    fun backupCreatePasswordDialog() = check(
        "backup create dialog", R.string.encrypted_backup_password_title, R.string.encrypted_backup_create_action
    ) { EncryptedBackupCreateDialog(hasSavedSignature = true, isRunning = false, onConfirm = { _, _ -> }, onDismiss = {}) }

    @Test
    fun backupRestorePasswordDialog() = check(
        "backup restore dialog", R.string.encrypted_restore_password_title, R.string.encrypted_restore_action
    ) {
        EncryptedBackupPasswordDialog(
            title = scene.string(R.string.encrypted_restore_password_title),
            body = scene.string(R.string.encrypted_restore_password_body),
            confirmLabel = scene.string(R.string.encrypted_restore_action),
            isRunning = false,
            requireConfirmation = false,
            onConfirm = {},
            onDismiss = {}
        )
    }

    @Test
    fun pdfImportSheet() = check("pdf import sheet", R.string.restore_auto_preview_title, R.string.restore_auto_copy_notice) {
        AutoRestorePreviewSheet(state = AutoRestoreUiState(), onSelected = {}, onRunRestore = {}, onDismiss = {})
    }

    @Test
    fun signatureSourceSheet() = check("signature source sheet", R.string.settings_signature_add_title, R.string.signature_draw) {
        SignatureSourceSelectionSheet(isReplacing = false, onDraw = {}, onScan = {}, onPick = {}, onDismiss = {})
    }

    @Test
    fun screenshotConsentDialog() = check("screenshot consent dialog", R.string.screenshots_allowed_dialog_title, R.string.screenshots_allowed_dialog_confirm) {
        ScreenshotPermissionConsentDialog(onConfirm = {}, onDismiss = {})
    }

    @Test
    fun deleteSignatureDialog() = check("delete dialog", R.string.settings_delete_signature_confirm_title, R.string.delete) {
        DeleteSignatureConfirmationDialog(onConfirm = {}, onDismiss = {})
    }

    private fun assertNear(label: String, expected: Int, actual: Int, tolerance: Int = 2) {
        val ok = listOf(16, 8, 0).all { shift -> abs(((expected shr shift) and 0xFF) - ((actual shr shift) and 0xFF)) <= tolerance }
        assertTrue("$label: expected ${"%06X".format(expected)}, was ${"%06X".format(actual)}", ok)
    }
}
