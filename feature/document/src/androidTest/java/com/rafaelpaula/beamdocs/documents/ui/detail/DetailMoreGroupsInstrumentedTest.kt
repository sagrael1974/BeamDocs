package com.rafaelpaula.beamdocs.documents.ui.detail

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.height
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailAction
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailOverflowDividerTag
import java.io.File
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * `podglad-b-more` (P4): Więcej in four groups and the document type in the info sheet, hosted as the
 * route hosts Detail, in PL and DE, light and dark. The font scale is the device's: a modal sheet's
 * window ignores a test density, so the 200 % run sets `font_scale` on the device. Synthetic data only.
 *
 * With the instrumentation argument `podgladCapture=true` the scenes are also saved as screenshots
 * (evidence for the board comparison, never asserted).
 */
@RunWith(Parameterized::class)
class DetailMoreGroupsInstrumentedTest(private val languageTag: String, private val dark: Boolean) {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var uiState by mutableStateOf<DocumentDetailUiState>(loaded())
    private val dispatched = mutableListOf<DocumentDetailAction>()
    private var typeWritesFail = false

    private val case: String get() = "$languageTag ${if (dark) "dark" else "light"}"

    /** P4-AC1 + F16: rows, order and dividers for every optional-row combination; each row reachable, whole, >= 56 dp. */
    @Test
    fun moreListsFourGroupsForEveryOptionalRow() {
        setHost()
        listOf(true, false).forEach { hasOriginal ->
            listOf(true, false).forEach { hasMemory ->
                val combo = "$case original=$hasOriginal memory=$hasMemory"
                composeRule.runOnIdle { uiState = loaded(hasOriginal = hasOriginal, hasMemory = hasMemory) }
                openMore()
                if (hasOriginal && hasMemory) capture("more")
                val groups = listOf(
                    listOf(R.string.rename, R.string.move_to_folder),
                    listOfNotNull(
                        R.string.post_scan_action_print,
                        R.string.detail_action_open_externally,
                        R.string.detail_action_show_original.takeIf { hasOriginal }
                    ),
                    listOfNotNull(
                        R.string.post_scan_action_document_info,
                        R.string.correction_memory_forget_issuer_action.takeIf { hasMemory }
                    ),
                    listOf(R.string.delete)
                )
                assertGroups(combo, groups)
                listOf(
                    R.string.action_add_to_favorites,
                    R.string.action_remove_from_favorites,
                    R.string.document_type_picker_action
                ).forEach { id -> assertAbsent("$combo: ${string(id)} in More", id) }
                groups.flatten().forEach { id ->
                    val row = row(id).performScrollTo().assertIsDisplayed()
                    val node = row.fetchSemanticsNode()
                    val shownHeight = with(composeRule.density) { node.boundsInRoot.height.toDp() }
                    val wholeHeight = row.getUnclippedBoundsInRoot().height
                    assertTrue("$combo: ${string(id)} clipped ($shownHeight of $wholeHeight)", wholeHeight - shownHeight < OneDp)
                }
                closeSheet(R.string.rename)
            }
        }
    }

    /** P4-AC2: Delete and Forget each close More and open one confirmation; Back and Cancel send nothing. */
    @Test
    fun deleteAndForgetOpenOneConfirmationEach() {
        setHost()
        listOf(
            Triple(R.string.delete, R.string.delete_confirm_title, R.string.delete) to
                DocumentDetailAction.DeleteClick,
            Triple(
                R.string.correction_memory_forget_issuer_action,
                R.string.correction_memory_forget_issuer_title,
                R.string.correction_memory_forget_issuer_confirm
            ) to DocumentDetailAction.ForgetCorrectionMemoryForIssuer
        ).forEach { (ids, expected) ->
            val (rowId, titleId, confirmId) = ids
            val label = string(rowId)
            openConfirmation(rowId, titleId)
            Espresso.pressBack()
            waitUntilAbsent(titleId)
            openConfirmation(rowId, titleId)
            composeRule.onNode(hasText(string(R.string.cancel)) and hasClickAction()).performClick()
            waitUntilAbsent(titleId)
            composeRule.runOnIdle { assertEquals("$case: $label after Back and Cancel", emptyList<Any>(), dispatched) }
            openConfirmation(rowId, titleId)
            composeRule.onNode(hasText(string(confirmId)) and hasClickAction()).performClick()
            waitUntilAbsent(titleId)
            composeRule.runOnIdle {
                assertEquals("$case: $label after Confirm", listOf(expected), dispatched)
                dispatched.clear()
            }
        }
    }

    /** P4-AC3 + F20: the type row reads the stored type; the action opens the picker, which saves on selection. */
    @Test
    fun infoShowsTheTypeAndChangesItThroughThePicker() {
        setHost()
        listOf(
            DocumentType.INVOICE.name to R.string.analysis_type_invoice,
            null to R.string.analysis_type_other,
            "NOT_A_TYPE" to R.string.analysis_type_other
        ).forEach { (stored, label) ->
            composeRule.runOnIdle { uiState = loaded(analysisType = stored) }
            openInfo()
            if (stored == DocumentType.INVOICE.name) capture("info")
            assertTypeRow("stored $stored", label)
            closeSheet(R.string.document_type_picker_action)
        }

        composeRule.runOnIdle { uiState = loaded(analysisType = DocumentType.INVOICE.name) }
        openPicker()
        Espresso.pressBack()
        waitUntilAbsent(R.string.analysis_type_contract)
        composeRule.runOnIdle { assertEquals("$case: picker dismissed", emptyList<Any>(), dispatched) }

        openPicker()
        composeRule.onNode(hasText(string(R.string.analysis_type_contract)) and hasClickAction()).performClick()
        waitUntilAbsent(R.string.analysis_type_contract)
        composeRule.runOnIdle {
            assertEquals(
                "$case: one write on selection",
                listOf(DocumentDetailAction.ChangeDocumentType(DocumentType.CONTRACT)),
                dispatched
            )
        }
        openInfo()
        assertTypeRow("after the selection", R.string.analysis_type_contract)
        closeSheet(R.string.document_type_picker_action)

        typeWritesFail = true
        openPicker()
        composeRule.onNode(hasText(string(R.string.analysis_type_receipt)) and hasClickAction()).performClick()
        waitUntilAbsent(R.string.analysis_type_receipt)
        openInfo()
        assertTypeRow("after a failed write", R.string.analysis_type_contract)
        composeRule.runOnIdle { assertEquals("$case: writes", 2, dispatched.size) }
    }

    private fun assertGroups(combo: String, groups: List<List<Int>>) {
        val dividers = composeRule.onAllNodesWithTag(DetailOverflowDividerTag, useUnmergedTree = true)
        val dividerBounds = (0 until dividers.fetchSemanticsNodes().size).map { dividers[it].getUnclippedBoundsInRoot() }
            .sortedBy { it.top }
        assertEquals("$combo: dividers", groups.size - 1, dividerBounds.size)
        var previous: DpRect? = null
        groups.forEachIndexed { index, group ->
            group.forEach { id ->
                val bounds = row(id).getUnclippedBoundsInRoot()
                assertTrue("$combo: ${string(id)} height ${bounds.height}", bounds.height + RoundingDp >= BeamUi.listRowMinHeight)
                previous?.let { assertTrue("$combo: ${string(id)} not below the row before it", bounds.top >= it.bottom) }
                if (index > 0 && id == group.first()) {
                    val divider = dividerBounds[index - 1]
                    assertTrue("$combo: divider ${index - 1} not above ${string(id)}", divider.bottom <= bounds.top)
                    assertTrue("$combo: divider ${index - 1} not below the group before", divider.top >= previous!!.bottom)
                }
                previous = bounds
            }
        }
    }

    private fun assertTypeRow(step: String, labelId: Int) {
        val title = composeRule.onNode(hasText(string(R.string.document_type_picker_title))).getUnclippedBoundsInRoot()
        val values = composeRule.onAllNodes(hasText(string(labelId)))
        val onTheRow = (0 until values.fetchSemanticsNodes().size).any { index ->
            val bounds = values[index].getUnclippedBoundsInRoot()
            bounds.top < title.bottom && bounds.bottom > title.top && bounds.left >= title.right
        }
        assertTrue("$case $step: ${string(labelId)} is not the type row's value", onTheRow)
    }

    private fun openMore() {
        composeRule.onNode(hasContentDescription(string(R.string.post_scan_more_actions)) and hasClickAction())
            .performClick()
        waitUntilShown(R.string.rename)
    }

    private fun openInfo() {
        openMore()
        row(R.string.post_scan_action_document_info).performScrollTo().performClick()
        waitUntilAbsent(R.string.rename)
        waitUntilShown(R.string.document_type_picker_action)
    }

    private fun openPicker() {
        openInfo()
        row(R.string.document_type_picker_action).performScrollTo().assertIsDisplayed().performClick()
        waitUntilAbsent(R.string.document_type_picker_action)
        waitUntilShown(R.string.analysis_type_contract)
    }

    private fun openConfirmation(rowId: Int, titleId: Int) {
        composeRule.runOnIdle { uiState = loaded() }
        openMore()
        row(rowId).performScrollTo().performClick()
        waitUntilShown(titleId)
        assertAbsent("$case: More still open over the confirmation", R.string.rename)
    }

    private fun closeSheet(rowId: Int) {
        Espresso.pressBack()
        waitUntilAbsent(rowId)
    }

    private fun row(id: Int) = composeRule.onNode(hasText(string(id)) and hasClickAction())

    private fun waitUntilShown(id: Int) = composeRule.waitUntil(Timeout) {
        composeRule.onAllNodes(hasText(string(id))).fetchSemanticsNodes().isNotEmpty()
    }

    private fun waitUntilAbsent(id: Int) = composeRule.waitUntil(Timeout) {
        composeRule.onAllNodes(hasText(string(id))).fetchSemanticsNodes().isEmpty()
    }

    private fun assertAbsent(message: String, id: Int) =
        assertTrue(message, composeRule.onAllNodes(hasText(string(id))).fetchSemanticsNodes().isEmpty())

    private fun capture(scene: String) {
        if (InstrumentationRegistry.getArguments().getString("podgladCapture") != "true") return
        composeRule.waitForIdle()
        Thread.sleep(SettleMillis)
        val image = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        val directory = File(composeRule.activity.getExternalFilesDir(null), "podglad-b-more").apply { mkdirs() }
        val fontScale = composeRule.activity.resources.configuration.fontScale
        File(directory, "$scene-$languageTag-${if (dark) "dark" else "light"}-${fontScale}x.png").outputStream().use {
            image.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private fun onAction(action: DocumentDetailAction) {
        dispatched += action
        if (action is DocumentDetailAction.ChangeDocumentType && !typeWritesFail) {
            uiState = loaded(analysisType = action.documentType.name, category = action.documentType.categoryKey)
        }
    }

    private fun string(id: Int): String = localizedContext(composeRule.activity).getString(id)

    private fun localizedContext(base: Context): Context {
        val configuration = Configuration(base.resources.configuration)
            .apply { setLocale(Locale.forLanguageTag(languageTag)) }
        val localized: Resources = base.createConfigurationContext(configuration).resources
        return object : ContextWrapper(base) {
            override fun getResources(): Resources = localized
        }
    }

    private fun setHost() {
        composeRule.setContent {
            val baseContext = LocalContext.current
            val context = remember(baseContext) { localizedContext(baseContext) }
            CompositionLocalProvider(
                LocalContext provides context,
                LocalConfiguration provides context.resources.configuration,
                LocalResources provides context.resources
            ) {
                HostedDetailInB(
                    dark = dark,
                    uiState = uiState,
                    snackbarHostState = remember { SnackbarHostState() },
                    onAction = ::onAction
                )
            }
        }
        composeRule.waitForIdle()
    }

    private fun loaded(
        hasOriginal: Boolean = true,
        hasMemory: Boolean = true,
        analysisType: String? = DocumentType.CONTRACT.name,
        category: String? = null
    ) = DocumentDetailUiState.Success(
        document = hostedDocument().copy(
            hasOriginal = hasOriginal,
            hasCorrectionMemoryForIssuer = hasMemory,
            analysisType = analysisType,
            category = category
        ),
        isSmartSuggestionHandled = true
    )

    private companion object {
        const val Timeout = 20_000L
        const val SettleMillis = 800L
        val OneDp = Dp(1f)
        /** Pixel bounds read back as dp after a scroll carry float error well below a pixel. */
        val RoundingDp = Dp(0.01f)

        @JvmStatic
        @Parameterized.Parameters(name = "{0} dark={1}")
        fun cases(): List<Array<Any>> = listOf(
            arrayOf("pl", false),
            arrayOf("pl", true),
            arrayOf("de", false),
            arrayOf("de", true)
        )
    }
}
