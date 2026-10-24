package com.rafaelpaula.beamdocs.signatures.ui

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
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
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
import com.rafaelpaula.beamdocs.signatures.policy.ResizeReach
import java.util.Locale
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * The keyboard field, the selected element's actions and the exit question's answers stay reachable at 200% text in
 * Polish and German at the narrowest editing width: every control keeps a 48 dp target,
 * no label is cut, and the row scrolls inside the 320 dp column instead of leaving it. 320 dp is the column beside a landscape page on A065 and a
 * 360 dp phone in portrait. The tools themselves are Detail's, and tested there.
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
    fun theKeyboardFieldKeepsItsButtonsReachable() {
        setContent {
            SigningTextDraftPanel(
                draft = SigningTextDraft(SigningTextDraft.Target.Existing(2L), TextStampKind.Text, "Zażółć gęślą jaźń"),
                actions = SigningTextDraftActions(onOpen = {}, onTextChange = {}, onMove = {}, onApply = {}, onCancel = {})
            )
        }

        composeRule.onNodeWithText(string(R.string.stamp_dialog_edit_title)).assertIsDisplayed()
        assertInsideColumn("field", composeRule.onNodeWithTag(SigningTextDraftPanelTag))
        listOf(R.string.fill_sign_done, R.string.cancel).forEach { id ->
            val button = composeRule.onNode(hasText(string(id)) and hasClickAction())
            button.assertIsDisplayed()
            assertTarget("field '${string(id)}'", button)
            assertInsideColumn("field '${string(id)}'", button)
            assertWhole("'${string(id)}'", composeRule.onNodeWithText(string(id), useUnmergedTree = true))
        }
    }

    @Test
    fun theExitQuestionKeepsItsAnswersWholeAndReachable() {
        setContent { SigningExitDialog(inertSigningSession(signedSigningState().copy(confirmingExit = true))) }

        composeRule.onNodeWithText(string(R.string.fill_sign_exit_title)).assertIsDisplayed()
        listOf(R.string.fill_sign_exit_discard, R.string.fill_sign_exit_keep_editing, R.string.fill_sign_save).forEach { id ->
            val answer = composeRule.onNode(hasText(string(id)) and hasClickAction())
            answer.assertIsDisplayed()
            assertTarget("exit '${string(id)}'", answer)
            assertWhole("'${string(id)}'", composeRule.onNodeWithText(string(id), useUnmergedTree = true))
        }
    }

    @Test
    fun aTextElementsActionsStayWholeAndReachable() {
        assertSelectionRow(
            element = signedSigningState().elements.single().copy(
                id = 2L,
                content = StampContent.Text("Zażółć gęślą jaźń", TextStampKind.Text)
            ),
            actions = listOf(
                R.string.stamp_shrink to null,
                R.string.stamp_grow to null,
                R.string.stamp_edit_description to R.string.stamp_edit,
                R.string.stamp_remove_description to R.string.stamp_remove
            )
        )
    }

    @Test
    fun theSignaturesActionsStayWholeAndReachable() {
        assertSelectionRow(
            element = signedSigningState().elements.single(),
            actions = listOf(
                R.string.signature_shrink to null,
                R.string.signature_grow to null,
                R.string.signature_change_description to R.string.signature_change,
                R.string.stamp_remove_description to R.string.stamp_remove
            )
        )
    }

    /** Each action by its description, with the word it shows when it has one. */
    private fun assertSelectionRow(element: SigningElement, actions: List<Pair<Int, Int?>>) {
        setContent {
            SigningSelectionRow(
                element = element,
                reach = ResizeReach(canGrow = true, canShrink = true),
                elements = SigningSessionElements(
                    actions = SigningElementActions(onSelect = {}, onPlace = { _, _ -> }, onMove = { _, _ -> }, onResize = { _, _ -> }),
                    onRemove = {},
                    onArm = {},
                    onClearSelection = {},
                    onAddCheckMark = {},
                    textDraft = SigningTextDraftActions(onOpen = {}, onTextChange = {}, onMove = {}, onApply = {}, onCancel = {}),
                    textPreview = { null }
                ),
                onChangeSignature = {}
            )
        }

        assertInsideColumn("row", composeRule.onNodeWithTag(SigningSelectionRowTag))
        actions.forEach { (description, label) ->
            val action = composeRule.onNode(hasContentDescription(string(description)) and hasClickAction())
            action.performScrollTo().assertIsDisplayed()
            assertTarget("'${string(description)}'", action)
            if (label != null) {
                assertWhole("'${string(label)}'", composeRule.onNodeWithText(string(label), useUnmergedTree = true))
            }
        }
    }

    /** One line, not ellipsized: a cut "Ände/rn" would be a defect. */
    private fun assertWhole(name: String, node: SemanticsNodeInteraction) {
        val layouts = mutableListOf<TextLayoutResult>()
        node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        val layout = layouts.single()
        assertTrue("$case: $name on ${layout.lineCount} lines", layout.lineCount == 1)
        assertTrue("$case: $name ellipsized", !layout.isLineEllipsized(0))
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

    private fun assertTarget(name: String, node: SemanticsNodeInteraction) {
        val bounds = node.getUnclippedBoundsInRoot()
        assertAtLeast("$case: $name width", BeamUi.minTouchTarget, bounds.width)
        assertAtLeast("$case: $name height", BeamUi.minTouchTarget, bounds.height)
    }

    private fun assertInsideColumn(name: String, node: SemanticsNodeInteraction) {
        val bounds = node.getUnclippedBoundsInRoot()
        assertTrue("$case: $name ends at ${bounds.right}, past $ColumnWidth", bounds.right.value <= ColumnWidth.value + 0.5f)
    }

    private fun assertAtLeast(message: String, minimum: Dp, actual: Dp) {
        assertTrue("$message is $actual, under $minimum", actual.value >= minimum.value - 0.5f)
    }

    companion object {
        private val ColumnWidth = 320.dp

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
