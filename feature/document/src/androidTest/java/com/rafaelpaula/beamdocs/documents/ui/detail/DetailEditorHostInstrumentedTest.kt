package com.rafaelpaula.beamdocs.documents.ui.detail

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ComposableTarget
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.espresso.Espresso
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamPalette
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.EditorToolIndicatorDark
import com.rafaelpaula.beamdocs.core.ui.theme.SurfaceLight
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderNotificationHost
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderNotificationState
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailEditorToolbarTag
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailWorkspaceTestTags
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerUiState
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningSession
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningUi
import com.rafaelpaula.beamdocs.signing.ui.SelectionToolbarMode
import com.rafaelpaula.beamdocs.signing.ui.LocalInPlaceSigningUi
import com.rafaelpaula.beamdocs.signing.ui.SigningAddKind
import java.util.Locale
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * The in-place editor on the real Detail screen, entered the way a card menu enters it:
 * it opens on the document with no sheet, the top row carries close and Save, Save
 * applies only to a changed session, close and Back go through the session, the
 * signature's source sheet returns to editing, and the tools stay whole and reachable
 * in Polish and German up to 200 % text. Signing itself is a stand-in session whose
 * answers each test sets.
 */
@RunWith(Parameterized::class)
class DetailEditorHostInstrumentedTest(
    private val languageTag: String,
    private val fontScale: Float
) {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val session = FakeSession()
    private val signingUi = FakeSigningUi(session)

    private val case: String get() = "$languageTag ${fontScale}x"
    private var palette: BeamPalette? = null
    private var primary: Color? = null

    private fun string(id: Int): String =
        localizedContext(composeRule.activity, Locale.forLanguageTag(languageTag)).getString(id)

    @Test
    fun editingOpensOnTheDocumentWithItsOwnTopRow() {
        setScreen()

        composeRule.onNodeWithText(string(R.string.fill_sign_title)).assertIsDisplayed()
        closeButton().assertIsDisplayed()
        saveButton().assertIsNotEnabled()
        composeRule.onNodeWithTag(SourceSheetTag).assertDoesNotExist()
        composeRule.onNodeWithTag(ContextRowTag).assertExists()
        toolDescriptions().forEach { description -> tool(description).assertExists() }
        // The document's own top bar and rail give way to the editor's.
        composeRule.onNodeWithText(DocumentName).assertDoesNotExist()
        composeRule.onNodeWithText(string(R.string.fill_sign_action_short)).assertDoesNotExist()
    }

    @Test
    fun saveAppliesOnlyToAChangedSession() {
        setScreen()
        saveButton().assertIsNotEnabled()

        composeRule.runOnIdle { session.canSave = true }
        saveButton().assertIsEnabled().performClick()

        composeRule.runOnIdle { assertEquals("$case: saves", 1, session.saves) }
    }

    /**
     * Plan R4 (B7): Save is flat while there is nothing to save, the filled Sage button once there
     * is, and stays filled while the save runs.
     */
    @Test
    fun saveTurnsFilledSageOnceThereIsSomethingToSave() {
        setScreen()
        assertFalse("$case: filled with nothing to save", saveIsFilled())

        composeRule.runOnIdle { session.canSave = true }
        assertTrue("$case: not filled with a change", saveIsFilled())

        composeRule.runOnIdle {
            session.canSave = false
            session.isSaving = true
        }
        assertTrue("$case: not filled while saving", saveIsFilled())
    }

    /** The button's own surface beside its label, where only its container colour shows. */
    private fun saveIsFilled(): Boolean {
        composeRule.waitForIdle()
        val save = composeRule.onNodeWithTag(DetailEditorSaveTag)
        val pixels = save.captureToImage().toPixelMap()
        val x = (SaveSurfaceProbeDp * composeRule.density.density).toInt()
        return pixels[x, pixels.height / 2].isNear(checkNotNull(primary))
    }

    @Test
    fun closeAndBackGoThroughTheSession() {
        setScreen()

        closeButton().performClick()
        composeRule.runOnIdle { assertEquals("$case: close", 1, session.closes) }
        Espresso.pressBack()
        composeRule.runOnIdle { assertEquals("$case: close after Back", 2, session.closes) }

        // Only the session's own exit leaves editing; the document is shown again.
        composeRule.runOnIdle { signingUi.onExit() }
        composeRule.onNodeWithText(DocumentName).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.fill_sign_title)).assertDoesNotExist()
    }

    @Test
    fun theSignatureSheetReturnsToEditing() {
        setScreen()

        openSignatureSheet()
        composeRule.onNodeWithTag(SourceSheetTag).performClick()
        composeRule.onNodeWithTag(SourceSheetTag).assertDoesNotExist()
        composeRule.onNodeWithText(string(R.string.fill_sign_title)).assertIsDisplayed()

        // The selected signature's Change in its toolbar opens the same sheet.
        composeRule.onNodeWithTag(ChangeSignatureTag).performClick()
        composeRule.onNodeWithTag(SourceSheetTag).assertIsDisplayed()
        Espresso.pressBack()
        composeRule.onNodeWithTag(SourceSheetTag).assertDoesNotExist()
        composeRule.onNodeWithText(string(R.string.fill_sign_title)).assertIsDisplayed()
        composeRule.runOnIdle { assertEquals("$case: Back on the sheet closed the editor", 0, session.closes) }
    }

    /**
     * The Grafit bar of plan 2.4: the tools sit on the raised surface with no tile of their own,
     * and only the armed tool has its icon on the neutral pill.
     */
    @Test
    fun theToolsSitFlatOnTheGrafitBarAndOnlyTheArmedOneHasAPill() {
        setScreen()
        tool(string(R.string.stamp_menu_date)).performScrollTo().performClick()
        composeRule.waitForIdle()
        val colors = checkNotNull(palette)
        val indicator = if (colors.isDark) EditorToolIndicatorDark else SurfaceLight
        val bar = composeRule.onNodeWithTag(DetailEditorToolbarTag)
        val barBounds = bar.fetchSemanticsNode().boundsInRoot
        val pixels = bar.captureToImage().toPixelMap()
        val dp = composeRule.density.density

        /** The pixels down a line through the tool, just inside where its pill would end. */
        fun column(description: String): List<Color> {
            val bounds = tool(description).fetchSemanticsNode().boundsInRoot
            val x = (bounds.center.x - barBounds.left - IndicatorProbeDp * dp).toInt()
            val top = (bounds.top - barBounds.top).toInt().coerceAtLeast(0)
            val bottom = (bounds.bottom - barBounds.top).toInt().coerceAtMost(pixels.height - 1)
            return (top..bottom).map { y -> pixels[x, y] }
        }

        val armed = column(string(R.string.stamp_menu_date))
        assertTrue("$case: no pill under the armed tool", armed.any { it.isNear(indicator) })
        listOf(R.string.stamp_menu_text, R.string.fill_sign_tool_check).forEach { id ->
            val idle = column(string(id))
            assertTrue("$case: '${string(id)}' has a pill or tile", idle.none { it.isNear(indicator) })
            assertTrue("$case: '${string(id)}' not on the bar's surface", idle.any { it.isNear(colors.surfaceRaised) })
        }
    }

    private fun Color.isNear(other: Color): Boolean =
        abs(red - other.red) < ColorTolerance && abs(green - other.green) < ColorTolerance &&
            abs(blue - other.blue) < ColorTolerance

    @Test
    fun theToolsArmThroughTheSessionAndOnlyTheArmedOneIsSelected() {
        setScreen()
        val text = tool(string(R.string.stamp_menu_text))
        val check = tool(string(R.string.fill_sign_tool_check))

        listOf(R.string.stamp_menu_text, R.string.stamp_menu_date, R.string.fill_sign_tool_check).forEach { label ->
            val node = tool(string(label))
            node.performScrollTo()
            node.performClick()
        }

        composeRule.runOnIdle {
            assertEquals(
                "$case: armed",
                listOf(SigningAddKind.Text, SigningAddKind.Date, SigningAddKind.CheckMark),
                session.added
            )
        }
        check.assertIsSelected()
        text.performScrollTo().assertIsNotSelected()
        // The signature opens its sheet and is never armed, so it has no selected state at all.
        tool(string(R.string.fill_sign_tool_signature))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected))
    }

    @Test
    fun theToolsAndSaveStayWholeAndReachable() {
        setScreen()
        composeRule.runOnIdle { session.canSave = true }

        toolDescriptions().forEach { description ->
            val node = tool(description)
            node.performScrollTo().assertIsDisplayed()
            assertTarget(description, node)
            val label = composeRule.onNode(hasText(description) and hasAnyAncestorTag(DetailEditorToolbarTag), useUnmergedTree = true)
            assertNull("$case: label $description", label.cutDescription())
        }
        assertTarget("Save", saveButton())
        assertNull(
            "$case: Save label",
            composeRule.onNodeWithText(string(R.string.fill_sign_save), useUnmergedTree = true).cutDescription()
        )
    }

    /**
     * While a text is typed the context row is the keyboard field alone: the tools go, and so
     * does the reserved dock height, so the page gains the room instead of the bar.
     */
    @Test
    fun typingHidesTheToolsAndGivesThePageTheirRoom() {
        setScreen()
        val before = composeRule.onNodeWithTag(DetailWorkspaceTestTags.Preview).getUnclippedBoundsInRoot().height

        composeRule.runOnIdle { session.isEditingText = true }

        composeRule.onNodeWithTag(DetailEditorToolbarTag).assertDoesNotExist()
        composeRule.onNodeWithTag(ContextRowTag).assertIsDisplayed()
        val typing = composeRule.onNodeWithTag(DetailWorkspaceTestTags.Preview).getUnclippedBoundsInRoot().height
        // Beside the page the column never reserved a height, so only the stacked page grows.
        if (composeRule.activity.resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT) {
            assertTrue("$case: page $before -> $typing while typing", typing > before)
        }

        composeRule.runOnIdle { session.isEditingText = false }
        composeRule.onNodeWithTag(DetailEditorToolbarTag).assertIsDisplayed()
    }

    /** TalkBack reads the top row first and the tools after the page. */
    @Test
    fun theTopRowIsReadBeforeTheTools() {
        setScreen()

        val topRow = composeRule.onNode(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.TraversalIndex) and
                hasAnyDescendant(hasText(string(R.string.fill_sign_title)))
        ).fetchSemanticsNode().config[SemanticsProperties.TraversalIndex]
        val tools = composeRule.onNodeWithTag(DetailEditorToolbarTag)
            .fetchSemanticsNode().config[SemanticsProperties.TraversalIndex]

        assertTrue("$case: top row $topRow read after the tools $tools", topRow < tools)
    }

    private fun openSignatureSheet() {
        val signature = tool(string(R.string.fill_sign_tool_signature))
        signature.performScrollTo()
        signature.performClick()
        composeRule.onNodeWithTag(SourceSheetTag).assertIsDisplayed()
    }

    private fun closeButton() = composeRule.onNode(
        hasContentDescription(string(R.string.fill_sign_close)) and hasClickAction()
    )

    private fun saveButton() = composeRule.onNode(hasText(string(R.string.fill_sign_save)) and hasClickAction())

    private fun tool(description: String) =
        composeRule.onNode(hasContentDescription(description) and hasClickAction() and hasAnyAncestorTag(DetailEditorToolbarTag))

    private fun toolDescriptions(): List<String> = listOf(
        string(R.string.stamp_menu_text),
        string(R.string.stamp_menu_date),
        string(R.string.fill_sign_tool_check),
        string(R.string.fill_sign_tool_signature)
    )

    private fun hasAnyAncestorTag(tag: String): SemanticsMatcher =
        androidx.compose.ui.test.hasAnyAncestor(androidx.compose.ui.test.hasTestTag(tag))

    private fun assertTarget(name: String, node: SemanticsNodeInteraction) {
        val bounds = node.getUnclippedBoundsInRoot()
        assertAtLeast("$case: $name width", BeamUi.minTouchTarget, bounds.width)
        assertAtLeast("$case: $name height", BeamUi.minTouchTarget, bounds.height)
    }

    private fun assertAtLeast(message: String, minimum: Dp, actual: Dp) {
        assertTrue("$message is $actual, under $minimum", actual.value >= minimum.value - 0.5f)
    }

    /** Null when the whole text fits on one line; otherwise how it is cut. */
    private fun SemanticsNodeInteraction.cutDescription(): String? {
        val layouts = mutableListOf<TextLayoutResult>()
        fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        val layout = layouts.firstOrNull() ?: return "no text layout"
        if (layout.lineCount != 1) return "${layout.lineCount} lines"
        if (layout.isLineEllipsized(0)) return "ellipsized"
        return null
    }

    private fun setScreen() {
        composeRule.setContent {
            ScannerAppTheme {
                val baseContext = LocalContext.current
                val context = remember(baseContext) {
                    localizedContext(baseContext, Locale.forLanguageTag(languageTag))
                }
                val base = LocalDensity.current
                CompositionLocalProvider(
                    LocalContext provides context,
                    LocalConfiguration provides context.resources.configuration,
                    LocalResources provides context.resources,
                    LocalDensity provides Density(base.density, fontScale),
                    LocalInPlaceSigningUi provides signingUi
                ) {
                    palette = BeamColors.current
                    primary = MaterialTheme.colorScheme.primary
                    DetailScreen()
                }
            }
        }
        composeRule.waitForIdle()
    }

    @Composable
    private fun DetailScreen() {
        DocumentDetailScreen(
            state = DocumentDetailScreenState(
                documentId = DocumentId,
                uiState = DocumentDetailUiState.Success(
                    document = DocumentDetailUiModel(
                        id = DocumentId,
                        fileName = "$DocumentName.pdf",
                        displayName = DocumentName,
                        formattedDate = "14 Sep 2026, 12:00",
                        pageCount = 1,
                        thumbnailUri = null,
                        fileUri = "",
                        ocrStatus = OcrStatus.DONE,
                        extractedText = null
                    ),
                    isSmartSuggestionHandled = true
                ),
                pdfViewerState = PdfViewerUiState(pageCount = 1),
                folders = emptyList(),
                openReminderSheet = false,
                startSigning = true,
                navigationOwnsCollapsedBack = true
            ),
            viewerCallbacks = DocumentDetailViewerCallbacks(
                onVisiblePageChanged = { _, _ -> },
                onPageNeedsRender = { _, _ -> },
                onRetryPage = { _, _ -> },
                onEditingChanged = {}
            ),
            telemetry = DocumentDetailTelemetryCallbacks(),
            actions = DocumentDetailScreenActions(
                onSharePress = {},
                onNavigateBack = {},
                onAction = {},
                onOpenReminderSheetConsumed = {},
                onStartSigningConsumed = {}
            ),
            reminderNotificationHost = ReminderNotificationHost(
                state = { ReminderNotificationState.Available },
                requestPermission = { it() },
                openSettings = {}
            ),
            snackbarHostState = remember { SnackbarHostState() }
        )
    }

    /** A loaded, editable session that records what the host asks of it. */
    private class FakeSession : InPlaceSigningSession {
        override val isLoading: Boolean = false
        override val isUnavailable: Boolean = false
        override var canSave: Boolean by mutableStateOf(false)
        override var isSaving: Boolean by mutableStateOf(false)
        override val canAddElement: Boolean = true
        var saves by mutableIntStateOf(0)
        var closes by mutableIntStateOf(0)
        val added = mutableListOf<SigningAddKind>()
        override var armedTool: SigningAddKind? by mutableStateOf(null)
        override var isEditingText: Boolean by mutableStateOf(false)

        override fun onPageChanged(pageIndex: Int) = Unit
        override fun armTool(kind: SigningAddKind) {
            added += kind
            armedTool = kind.takeUnless { it == armedTool }
        }

        override fun save() {
            saves++
        }

        override fun close() {
            closes++
        }
    }

    private class FakeSigningUi(private val session: FakeSession) : InPlaceSigningUi {
        var onExit: () -> Unit = {}

        @Composable
        @ComposableTarget("androidx.compose.ui.UiComposable")
        override fun rememberSession(
            documentId: Long,
            currentPageIndex: Int?,
            snackbarHostState: SnackbarHostState,
            onExit: () -> Unit,
            onRevisionSaved: (Long) -> Unit
        ): InPlaceSigningSession {
            this.onExit = onExit
            return session
        }

        @Composable
        @ComposableTarget("androidx.compose.ui.UiComposable")
        override fun PageOverlay(session: InPlaceSigningSession, pageIndex: Int, scale: Float) = Unit

        @Composable
        @ComposableTarget("androidx.compose.ui.UiComposable")
        override fun SourceSheetContent(session: InPlaceSigningSession, onSourceChosen: () -> Unit, modifier: Modifier) {
            TextButton(onClick = onSourceChosen, modifier = modifier.testTag(SourceSheetTag)) {
                Text(SyntheticSourceLabel)
            }
        }

        @Composable
        @ComposableTarget("androidx.compose.ui.UiComposable")
        override fun SelectionToolbar(
            session: InPlaceSigningSession,
            mode: SelectionToolbarMode,
            onChangeSignature: () -> Unit,
            modifier: Modifier
        ) {
            Box(modifier = modifier) {
                TextButton(onClick = onChangeSignature, modifier = Modifier.testTag(ChangeSignatureTag)) {
                    Text(SyntheticChangeLabel)
                }
            }
        }

        @Composable
        @ComposableTarget("androidx.compose.ui.UiComposable")
        override fun ContextRow(session: InPlaceSigningSession, modifier: Modifier) {
            Text(SyntheticContextLabel, modifier = modifier.testTag(ContextRowTag))
        }
    }

    companion object {
        // Inside the pill's side padding (16 dp beside a 20 dp icon), outside the icon.
        private const val IndicatorProbeDp = 18f
        // Past the pill's rounded end, short of the label (24 dp content padding).
        private const val SaveSurfaceProbeDp = 12f
        private const val ColorTolerance = 0.03f
        private const val DocumentId = 1L
        private const val DocumentName = "Synthetic"
        private const val SourceSheetTag = "synthetic_source_sheet"
        private const val ContextRowTag = "synthetic_context_row"
        private const val SyntheticSourceLabel = "Synthetic source"
        private const val SyntheticContextLabel = "Synthetic context"
        private const val ChangeSignatureTag = "synthetic_change_signature"
        private const val SyntheticChangeLabel = "Synthetic change"

        @JvmStatic
        @Parameterized.Parameters(name = "{0} {1}x")
        fun cases(): List<Array<Any>> = listOf(
            arrayOf("pl", 1f),
            arrayOf("pl", 2f),
            arrayOf("de", 2f)
        )

        private fun localizedContext(base: Context, locale: Locale): Context {
            val configuration = Configuration(base.resources.configuration).apply { setLocale(locale) }
            val localized: Resources = base.createConfigurationContext(configuration).resources
            return object : ContextWrapper(base) {
                override fun getResources(): Resources = localized
            }
        }
    }
}
