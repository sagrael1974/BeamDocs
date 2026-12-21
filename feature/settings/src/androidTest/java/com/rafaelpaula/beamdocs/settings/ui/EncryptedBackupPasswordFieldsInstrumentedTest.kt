package com.rafaelpaula.beamdocs.settings.ui

import android.content.Context
import android.content.res.Configuration
import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.view.inspector.WindowInspector
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.AnnotatedString
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale
import kotlin.math.roundToInt

/**
 * B3 review fixes on the shared password fields: F2 the label above the box and the field's
 * accessible name, F3 the show / hide icon keeps its idle ink in the mismatch state, F5 the
 * signature row's touch height, F7 the fields declare password input to the keyboard.
 */
@RunWith(AndroidJUnit4::class)
class EncryptedBackupPasswordFieldsInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var originalConfiguration: Configuration? = null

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
    fun eachFieldCarriesItsLabelAsItsAccessibleNameExactlyOnce() {
        show(PasswordDialogHost(hasSavedSignature = true))
        typeMismatch()
        listOf(R.string.encrypted_backup_password_label, R.string.encrypted_backup_password_confirm_label).forEach { id ->
            val label = string(id)
            val announced = dialogNodes(merged = true).filter { node -> node.announces(label) }
            assertEquals("'$label' must be announced by exactly one node", 1, announced.size)
            val field = announced.single()
            assertTrue("'$label' is announced by the edit field", IsTextField.matches(field))
            assertEquals(listOf(label), field.config[SemanticsProperties.ContentDescription])
            val visible = dialogNodes(merged = false).filter { it.textValue() == label }
            assertEquals("'$label' is shown once as text", 1, visible.size)
            assertTrue("the shown '$label' is hidden from accessibility", visible.single().isHidden())
        }
    }

    @Test
    fun theRestoreFieldCarriesItsLabelAsItsAccessibleNameExactlyOnce() {
        show(PasswordDialogHost(restore = true))
        val label = string(R.string.encrypted_backup_password_label)
        val announced = dialogNodes(merged = true).filter { node -> node.announces(label) }
        assertEquals(1, announced.size)
        assertTrue(IsTextField.matches(announced.single()))
    }

    @Test
    fun atTwiceTheTextInGermanOn360dpTheLabelsSitAboveTheBoxesUncut() {
        val german = Locale.GERMAN
        composeRule.runOnUiThread {
            val resources = composeRule.activity.resources
            originalConfiguration = Configuration(resources.configuration)
            val widthPx = resources.displayMetrics.widthPixels
            val narrow = Configuration(resources.configuration).apply {
                fontScale = LARGE_FONT_SCALE
                densityDpi = (widthPx * 160f / NARROW_WIDTH_DP).roundToInt()
                screenWidthDp = NARROW_WIDTH_DP
                setLocale(german)
            }
            @Suppress("DEPRECATION")
            resources.updateConfiguration(narrow, resources.displayMetrics)
        }
        show(PasswordDialogHost(hasSavedSignature = true), locale = german, fontScale = LARGE_FONT_SCALE)
        val germanResources = localizedContext(composeRule.activity, german).resources
        typeMismatch(germanResources.getString(R.string.encrypted_backup_password_mismatch))
        val fields = composeRule.onAllNodes(IsTextField and InDialog).fetchSemanticsNodes()
        listOf(R.string.encrypted_backup_password_label, R.string.encrypted_backup_password_confirm_label)
            .forEachIndexed { index, id ->
                val label = germanResources.getString(id)
                val node = dialogNodes(merged = false).single { it.textValue() == label && it.config.contains(SemanticsActions.GetTextLayoutResult) }
                assertNull("'$label' cut: ${node.textCut()}", node.textCut())
                val box = fields[index].boundsInRoot
                assertTrue(
                    "'$label' ${node.boundsInRoot} must end above its box $box",
                    node.boundsInRoot.bottom <= box.top + 0.5f && !node.boundsInRoot.overlaps(box)
                )
            }
    }

    @Test
    fun theShowIconKeepsTheIdleInkInTheMismatchStateLight() = assertIconInk(ThemeMode.LIGHT)

    @Test
    fun theShowIconKeepsTheIdleInkInTheMismatchStateDark() = assertIconInk(ThemeMode.DARK)

    @Test
    fun theSignatureRowIsAtLeastATouchTargetHigh() {
        show(PasswordDialogHost(hasSavedSignature = true))
        // The merged node that owns the toggle action: the whole row.
        val row = composeRule.onNode(isToggleable() and InDialog).fetchSemanticsNode()
        val min = with(composeRule.density) { BeamUi.minTouchTarget.toPx() }
        assertTrue("row ${row.size.height} px < $min px", row.size.height >= min - 0.5f)
    }

    @Test
    fun everyCreateFieldAsksForPasswordInputAlsoWhileShown() {
        show(PasswordDialogHost(hasSavedSignature = true))
        val fields = composeRule.onAllNodes(IsTextField and InDialog)
        assertPasswordInput("first field", fields[0])
        assertPasswordInput("second field", fields[1])
        composeRule.onAllNodes(hasContentDescription(string(R.string.encrypted_backup_password_show)) and InDialog)[0]
            .performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodes(hasContentDescription(string(R.string.encrypted_backup_password_hide)) and InDialog)
            .assertCountEquals(1)
        assertPasswordInput("first field shown", fields[0])
    }

    @Test
    fun theRestoreFieldAsksForPasswordInput() {
        show(PasswordDialogHost(restore = true))
        assertPasswordInput("restore field", composeRule.onAllNodes(IsTextField and InDialog)[0])
    }

    private fun assertIconInk(mode: ThemeMode) {
        show(PasswordDialogHost(hasSavedSignature = true), themeMode = mode)
        typeMismatch()
        val icons = composeRule.onAllNodes(hasContentDescription(string(R.string.encrypted_backup_password_show)) and InDialog)
        val idle = inkColor(icons[0].captureToImage().asAndroidBitmap())
        val mismatch = inkColor(icons[1].captureToImage().asAndroidBitmap())
        assertEquals("[$mode] icon ink idle #%08X, mismatch #%08X".format(idle, mismatch), idle, mismatch)
    }

    /** Focuses [field] and reads the EditorInfo the view owning the dialog hands to the keyboard. */
    private fun assertPasswordInput(name: String, field: SemanticsNodeInteraction) {
        field.performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.waitForIdle()
        var info: EditorInfo? = null
        var connected = false
        composeRule.runOnUiThread {
            val editor = WindowInspector.getGlobalWindowViews().mapNotNull { it.findFocus() }.lastOrNull { it.onCheckIsTextEditor() }
            if (editor != null) {
                val candidate = EditorInfo()
                connected = editor.onCreateInputConnection(candidate) != null
                info = candidate
            }
        }
        if (!connected) {
            val imm = composeRule.activity.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            assumeTrue("no input method on this device: no input connection to read", imm.enabledInputMethodList.isNotEmpty())
        }
        assertNotNull("$name: no focused text editor", info)
        val type = info!!.inputType
        assertEquals("$name class", InputType.TYPE_CLASS_TEXT, type and InputType.TYPE_MASK_CLASS)
        assertEquals("$name variation", InputType.TYPE_TEXT_VARIATION_PASSWORD, type and InputType.TYPE_MASK_VARIATION)
        assertEquals("$name auto-correct", 0, type and InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
    }

    private fun show(
        host: PasswordDialogHost,
        locale: Locale? = null,
        fontScale: Float? = null,
        themeMode: ThemeMode = ThemeMode.LIGHT
    ) {
        composeRule.setContent {
            SettingsTestScene(locale = locale, fontScale = fontScale, themeMode = themeMode) { host.Content() }
        }
        composeRule.waitForIdle()
    }

    private fun typeMismatch(mismatch: String = string(R.string.encrypted_backup_password_mismatch)) {
        val fields = composeRule.onAllNodes(IsTextField and InDialog)
        fields[0].performSemanticsAction(SemanticsActions.SetText) { it(AnnotatedString(FIRST)) }
        fields[1].performSemanticsAction(SemanticsActions.SetText) { it(AnnotatedString(SECOND)) }
        composeRule.waitForIdle()
        val shown = composeRule.onAllNodes(hasText(mismatch) and InDialog, useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue("the mismatch is shown", shown.isNotEmpty())
    }

    private fun dialogNodes(merged: Boolean): List<SemanticsNode> =
        composeRule.onAllNodes(InDialog, useUnmergedTree = !merged).fetchSemanticsNodes()

    private fun SemanticsNode.isHidden(): Boolean = config.contains(SemanticsProperties.HideFromAccessibility)

    /** What a screen reader reads for this node: its description, or its text unless hidden. */
    private fun SemanticsNode.announces(label: String): Boolean =
        config.getOrElse(SemanticsProperties.ContentDescription) { emptyList() }.contains(label) ||
            (!isHidden() && config.getOrElse(SemanticsProperties.Text) { emptyList() }.any { it.text == label })

    private fun string(id: Int): String = composeRule.activity.getString(id)

    private companion object {
        const val FIRST = "Synthetic-Marker-0001"
        const val SECOND = "Synthetic-Marker-000"
        const val LARGE_FONT_SCALE = 2f
        const val NARROW_WIDTH_DP = 360
    }
}
