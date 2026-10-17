package com.rafaelpaula.beamdocs.signatures.ui

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import java.util.Locale
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * The Add action, its menu, the text dialog and a text element's handle stay reachable
 * at 200% text in Polish and German at the narrowest signing width: every control keeps
 * a 48 dp target, nothing leaves the 320 dp column and no label is cut. 320 dp is the
 * signing bar beside a landscape page on A065 and a 360 dp phone in portrait.
 */
@RunWith(Parameterized::class)
class SigningAddElementReachabilityInstrumentedTest(
    private val languageTag: String,
    private val fontScale: Float
) {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val locale: Locale get() = Locale.forLanguageTag(languageTag)
    private val case: String get() = "$languageTag ${fontScale}x"

    private fun string(id: Int): String = localizedContext(composeRule.activity, locale).getString(id)

    @Test
    fun addAndItsMenuFitTheNarrowBar() {
        setContent { SignatureActionBar(session = session()) }

        val add = composeRule.onNode(hasContentDescription(string(R.string.stamp_add_description)) and hasClickAction())
        assertTarget("Add", add)
        assertInsideColumn("Add", add)
        assertWhole("Add label", composeRule.onNodeWithText(string(R.string.stamp_add), useUnmergedTree = true))

        add.performClick()
        listOf(R.string.stamp_menu_text, R.string.stamp_menu_date, R.string.stamp_menu_check).forEach { id ->
            val row = composeRule.onNode(hasText(string(id)) and hasClickAction())
            row.assertIsDisplayed()
            assertTarget("menu '${string(id)}'", row)
        }
    }

    @Test
    fun theTextDialogKeepsItsButtonsReachable() {
        setContent {
            StampTextDialog(
                title = string(R.string.stamp_dialog_edit_title),
                initialText = "Zażółć gęślą jaźń",
                onConfirm = {},
                onDismiss = {}
            )
        }

        composeRule.onNodeWithText(string(R.string.stamp_dialog_edit_title)).assertIsDisplayed()
        listOf(R.string.stamp_dialog_confirm, R.string.cancel).forEach { id ->
            val button = composeRule.onNode(hasText(string(id)) and hasClickAction())
            button.assertIsDisplayed()
            assertTarget("dialog '${string(id)}'", button)
        }
    }

    @Test
    fun aTextHandleFitsTheNarrowPage() {
        setContent {
            Box(modifier = Modifier.testTag(HandleTag)) {
                SigningHandleBar(
                    onResize = {},
                    growLabel = string(R.string.stamp_grow),
                    shrinkLabel = string(R.string.stamp_shrink),
                    textActions = listOf(
                        SigningHandleAction(string(R.string.stamp_edit), string(R.string.stamp_edit_description)) {},
                        SigningHandleAction(string(R.string.stamp_remove), string(R.string.stamp_remove_description)) {}
                    )
                )
            }
        }

        listOf(R.string.stamp_shrink, R.string.stamp_grow, R.string.stamp_edit_description, R.string.stamp_remove_description)
            .forEach { id -> assertTarget("handle '${string(id)}'", composeRule.onNode(hasContentDescription(string(id)) and hasClickAction())) }
        assertInsideColumn("handle", composeRule.onNodeWithTag(HandleTag))
    }

    private fun setContent(content: @Composable () -> Unit) {
        composeRule.setContent {
            ScannerAppTheme {
                val baseContext = LocalContext.current
                val context = remember(baseContext) { localizedContext(baseContext, locale) }
                val base = LocalDensity.current
                CompositionLocalProvider(
                    LocalContext provides context,
                    LocalConfiguration provides context.resources.configuration,
                    LocalResources provides context.resources,
                    LocalDensity provides Density(base.density, fontScale)
                ) {
                    Box(modifier = Modifier.width(ColumnWidth)) { content() }
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun session(): SignDocumentSession = SignDocumentSession(
        state = SignDocumentUiState(
            isLoading = false,
            signaturePreview = Bitmap.createBitmap(400, 100, Bitmap.Config.ARGB_8888),
            signaturePath = "files/default.png",
            pageCount = 1,
            placementByPage = mapOf(0 to SignaturePlacement(pageIndex = 0, xPercent = 0.3f, yPercent = 0.7f, widthPercent = 0.36f))
        ),
        onDrawSignature = {},
        onUseSavedSignature = {},
        onScanSignature = {},
        onPickSignature = {},
        elements = SigningSessionElements(
            actions = SigningElementActions(onSelect = {}, onPlace = { _, _ -> }, onMove = { _, _ -> }, onResize = { _, _ -> }),
            onRemove = {},
            onAddCheckMark = {},
            onOpenTextDialog = {},
            textPreview = { null }
        ),
        onPageAspectRatio = {},
        pageChanged = {},
        onSave = {},
        onCancelSave = {},
        onCancel = {},
        onSetPromoteOnSave = {}
    )

    private fun assertTarget(name: String, node: SemanticsNodeInteraction) {
        val bounds = node.getUnclippedBoundsInRoot()
        assertAtLeast("$case: $name width", BeamUi.minTouchTarget, bounds.width)
        assertAtLeast("$case: $name height", BeamUi.minTouchTarget, bounds.height)
    }

    private fun assertInsideColumn(name: String, node: SemanticsNodeInteraction) {
        val bounds = node.getUnclippedBoundsInRoot()
        assertTrue("$case: $name ends at ${bounds.right}, past $ColumnWidth", bounds.right.value <= ColumnWidth.value + 0.5f)
    }

    /** Not ellipsized and not broken inside a word: "Hinzu/fügen" would be a cut label. */
    private fun assertWhole(name: String, node: SemanticsNodeInteraction) {
        val layouts = mutableListOf<TextLayoutResult>()
        node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        val layout = layouts.single()
        assertNull("$case: $name ellipsized", (0 until layout.lineCount).firstOrNull { layout.isLineEllipsized(it) })
        assertTrue("$case: $name wraps to ${layout.lineCount} lines", layout.lineCount == 1)
    }

    private fun assertAtLeast(message: String, minimum: Dp, actual: Dp) {
        assertTrue("$message is $actual, under $minimum", actual.value >= minimum.value - 0.5f)
    }

    companion object {
        private val ColumnWidth = 320.dp
        private const val HandleTag = "text_handle"

        @JvmStatic
        @Parameterized.Parameters(name = "{0} {1}x")
        fun cases(): List<Array<Any>> =
            listOf("pl", "de").flatMap { tag ->
                listOf(1f, 1.5f, 2f).map { scale -> arrayOf<Any>(tag, scale) }
            }

        /** The activity with its resources in another locale, still wrapping the activity. */
        private fun localizedContext(base: Context, locale: Locale): Context {
            val configuration = Configuration(base.resources.configuration).apply { setLocale(locale) }
            val localized: Resources = base.createConfigurationContext(configuration).resources
            return object : ContextWrapper(base) {
                override fun getResources(): Resources = localized
            }
        }
    }
}
