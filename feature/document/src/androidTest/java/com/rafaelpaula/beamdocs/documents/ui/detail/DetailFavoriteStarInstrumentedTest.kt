package com.rafaelpaula.beamdocs.documents.ui.detail

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamPalette
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCommands
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailAction
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailEvent
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderNotificationHost
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderNotificationState
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailFavoriteStarTag
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailTopBarTag
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailTopBarTitleTag
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerUiState
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * `podglad-b-favourite` (P3): the favourite star at the end of Detail's top bar and the past-tense message,
 * hosted as the route hosts Detail (inside `BeamScreenTheme(BeamScreen.Detail)`), in PL and DE, light and dark.
 *
 * The toggle runs the production write-and-announce code ([toggleDetailFavorite]) against a fake repository
 * whose stored flag feeds the shown document back, as the view model's stream does, and the messages go
 * through the production collector ([DetailEventCollector]). Synthetic data only.
 */
@RunWith(Parameterized::class)
class DetailFavoriteStarInstrumentedTest(private val languageTag: String, private val dark: Boolean) {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val repository = FakeFavoriteRepository()
    private val emitter = DocumentDetailEventEmitter()
    private val snackbarHostState = SnackbarHostState()
    private var uiState by mutableStateOf<DocumentDetailUiState>(loaded(isFavorite = false))
    private var showsOriginal by mutableStateOf(false)
    private var takesInput by mutableStateOf(true)
    private var routeShown by mutableStateOf(true)
    private var fontScale by mutableStateOf(1f)
    private val takesInputSignal: () -> Boolean = { takesInput }
    private val messages = mutableListOf<String>()
    private val dispatched = mutableListOf<DocumentDetailAction>()
    private var navigations = 0
    private var failures = 0
    private lateinit var palette: BeamPalette
    private lateinit var scope: CoroutineScope

    private val case: String get() = "$languageTag ${if (dark) "dark" else "light"}"
    private val expected: Expected get() = ExpectedTexts.getValue(languageTag)

    /** P3-AC1 + AC6: off -> on -> off, the stored flag follows, one past-tense message per toggle. */
    @Test
    fun theStarMarksAndUnmarksWithOnePastTenseMessageEach() {
        setHost()
        star().assertToggle(ToggleableState.Off)

        star().performClick()
        composeRule.waitUntil(Timeout) { messages.isNotEmpty() }
        star().assertToggle(ToggleableState.On)
        composeRule.runOnIdle {
            assertEquals("$case: stored flag", true, repository.flag)
            assertEquals("$case: messages", listOf(expected.marked), messages)
            snackbarHostState.currentSnackbarData?.dismiss()
        }

        star().performClick()
        composeRule.waitUntil(Timeout) { messages.size == 2 }
        star().assertToggle(ToggleableState.Off)
        composeRule.runOnIdle {
            assertEquals("$case: stored flag", false, repository.flag)
            assertEquals("$case: messages", listOf(expected.marked, expected.unmarked), messages)
            assertEquals("$case: writes", listOf(true, false), repository.writes)
            assertEquals("$case: failures", 0, failures)
        }
    }

    /** P3-AC1: a failing repository keeps the old state and shows only the save error. */
    @Test
    fun aFailedWriteKeepsTheStarAndShowsOnlyTheSaveError() {
        repository.failing = true
        setHost()

        star().performClick()
        composeRule.waitUntil(Timeout) { messages.isNotEmpty() }
        star().assertToggle(ToggleableState.Off)
        composeRule.runOnIdle {
            assertEquals("$case: stored flag", false, repository.flag)
            assertEquals("$case: messages", listOf(localized(R.string.error_save_changes_failed)), messages)
            assertEquals("$case: failures", 1, failures)
        }
    }

    /** F18: one toggle through More, one through the star; both read the same stored flag, one message each. */
    @Test
    fun moreAndTheStarReadTheSameFlag() {
        setHost()
        composeRule.onNode(hasContentDescription(localized(R.string.post_scan_more_actions)) and hasClickAction())
            .performClick()
        composeRule.waitUntil(Timeout) {
            composeRule.onAllNodes(hasText(localized(R.string.action_add_to_favorites))).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNode(hasText(localized(R.string.action_add_to_favorites))).performClick()
        composeRule.waitUntil(Timeout) { messages.isNotEmpty() }
        star().assertToggle(ToggleableState.On)
        composeRule.runOnIdle {
            assertEquals("$case: flag after More", true, repository.flag)
            assertEquals("$case: message after More", listOf(expected.marked), messages)
            snackbarHostState.currentSnackbarData?.dismiss()
        }

        star().performClick()
        composeRule.waitUntil(Timeout) { messages.size == 2 }
        composeRule.runOnIdle {
            assertEquals("$case: flag after the star", false, repository.flag)
            assertEquals("$case: messages", listOf(expected.marked, expected.unmarked), messages)
        }
    }

    /** P3-AC4: name, role and on/off state, read by TalkBack; both states hold 3:1 on the button surface. */
    @Test
    fun theStarIsANamedToggleWithContrastInBothStates() {
        setHost()
        listOf(false, true).forEach { favourite ->
            composeRule.runOnIdle { uiState = loaded(isFavorite = favourite) }
            composeRule.waitForIdle()
            val node = star().fetchSemanticsNode()
            assertEquals("$case: name", listOf(expected.name), node.config[SemanticsProperties.ContentDescription])
            assertEquals("$case: role", Role.Checkbox, node.config[SemanticsProperties.Role])
            assertEquals(
                "$case: state",
                if (favourite) ToggleableState.On else ToggleableState.Off,
                node.config[SemanticsProperties.ToggleableState]
            )
            val pixels = star().captureToImage().toPixelMap()
            val surface = pixels[pixels.width / 2, pixels.height / 8]
            assertNear("$case $favourite: button surface", palette.surface, surface)
            val strongest = (0 until pixels.width).maxOf { x ->
                (0 until pixels.height).maxOf { y -> contrast(pixels[x, y], surface) }
            }
            assertTrue("$case $favourite: star contrast $strongest", strongest >= IconContrast)
            assertTrue("$case: outline role contrast", contrast(palette.text, palette.surface) >= IconContrast)
            if (favourite) {
                val filled = (0 until pixels.width).any { x ->
                    (0 until pixels.height).any { y -> pixels[x, y].isNear(palette.favoriteStarFill) }
                }
                assertTrue("$case: the filled star is drawn in favoriteStarFill", filled)
            }
        }
    }

    /** P3-AC4: no star while opening, in the Original, or after the document failed to open. */
    @Test
    fun theStarShowsOnlyInLoadedReadingDetail() {
        setHost()
        star().fetchSemanticsNode()
        listOf(
            "Loading" to DocumentDetailUiState.Loading,
            "Error" to DocumentDetailUiState.Error("Synthetic error"),
            "FileNotFound" to DocumentDetailUiState.FileNotFound
        ).forEach { (name, state) ->
            composeRule.runOnIdle { uiState = state }
            composeRule.waitForIdle()
            assertNoStar("$case $name")
        }
        composeRule.runOnIdle {
            uiState = loaded(isFavorite = true)
            showsOriginal = true
        }
        composeRule.waitForIdle()
        assertNoStar("$case Original")
    }

    /** P3-AC4: covered (not the current entry) or deleting Detail takes neither a tap nor an accessibility toggle. */
    @Test
    fun aCoveredOrDeletingDetailCannotToggleTheStar() {
        setHost()
        val bounds = star().fetchSemanticsNode().boundsInRoot
        listOf("covered", "deleting").forEach { mode ->
            composeRule.runOnIdle {
                if (mode == "covered") takesInput = false else uiState = loaded(isFavorite = false, isDeleting = true)
            }
            composeRule.waitForIdle()
            assertEquals("$case $mode: star in the tree", 0, composeRule.onAllNodesWithTag(DetailFavoriteStarTag).fetchSemanticsNodes().size)
            composeRule.onRoot().performTouchInput { click(bounds.center) }
            composeRule.runOnIdle {
                assertTrue("$case $mode: dispatched $dispatched", dispatched.none { it is DocumentDetailAction.ToggleFavorite })
                assertEquals("$case $mode: writes", emptyList<Boolean>(), repository.writes)
                takesInput = true
                uiState = loaded(isFavorite = false)
            }
            composeRule.waitForIdle()
        }
    }

    /** P3-AC5 (+ F28 150 %): a long name at 150 and 200 % on a 360 dp window: Back and star keep 48 dp, no overlap. */
    @Test
    fun backAndStarKeepTheirTargetsBesideALongName() {
        uiState = loaded(isFavorite = false, name = LongName)
        setHost(width = 360)
        listOf(1.5f, 2f).forEach { scale ->
            composeRule.runOnIdle { fontScale = scale }
            composeRule.waitForIdle()
            val minimum = with(composeRule.density) { 48.dp.toPx() } - 1
            val back = composeRule.onNode(
                hasContentDescription(localized(R.string.cd_back_button)) and hasClickAction() and
                    hasAnyAncestor(hasTestTag(DetailTopBarTag))
            ).fetchSemanticsNode().boundsInRoot
            val star = star().fetchSemanticsNode().boundsInRoot
            val title = composeRule.onNodeWithTag(DetailTopBarTitleTag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val bar = composeRule.onNodeWithTag(DetailTopBarTag).fetchSemanticsNode().boundsInRoot
            val label = "$case ${scale}x"
            assertTrue("$label: Back $back", back.width >= minimum && back.height >= minimum)
            assertTrue("$label: star $star", star.width >= minimum && star.height >= minimum)
            assertTrue("$label: star at the bar's end $star in $bar", star.right <= bar.right + 1 && star.left > title.left)
            assertTrue("$label: name $title between Back $back and star $star", title.left >= back.right && title.right <= star.left)
        }
    }

    /**
     * P3-AC7 (F30): Back tapped while "Oznaczono jako ważny" is visible leaves once, at once, not after the
     * snackbar times out; the snackbar goes with the route.
     */
    @Test
    fun backWhileTheMessageIsVisibleLeavesOnceAtOnce() {
        setHost()
        star().performClick()
        composeRule.waitUntil(Timeout) { snackbarHostState.currentSnackbarData != null }

        composeRule.mainClock.autoAdvance = false
        try {
            composeRule.onNode(
                hasContentDescription(localized(R.string.cd_back_button)) and hasClickAction() and
                    hasAnyAncestor(hasTestTag(DetailTopBarTag))
            ).performClick()
            composeRule.mainClock.advanceTimeBy(BeforeTimeout)
            composeRule.runOnIdle {
                assertEquals("$case: left while the message is visible", 1, navigations)
                assertNotNull("$case: the message is still visible", snackbarHostState.currentSnackbarData)
                routeShown = false
            }
            composeRule.mainClock.advanceTimeBy(BeforeTimeout)
            composeRule.runOnIdle {
                assertNull("$case: the message went with the route", snackbarHostState.currentSnackbarData)
            }
            composeRule.mainClock.advanceTimeBy(AfterTimeout)
            composeRule.runOnIdle { assertEquals("$case: left once", 1, navigations) }
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
    }

    /**
     * Code review: a message and an error sent back to back show in that order. A pin only: it stayed green
     * with the plain `launch` too (the race did not reproduce here); the undispatched start keeps the order
     * by construction.
     */
    @Test
    fun aMessageAndAnErrorSentTogetherShowInTheirOrder() {
        setHost()
        composeRule.runOnIdle {
            emitter.trySend(DocumentDetailEvent.ShowMessage(R.string.favorite_marked_message))
            emitter.trySend(DocumentDetailEvent.ShowError(R.string.error_save_changes_failed))
        }
        composeRule.waitUntil(Timeout) { messages.isNotEmpty() }
        composeRule.runOnIdle { snackbarHostState.currentSnackbarData?.dismiss() }
        composeRule.waitUntil(Timeout) { messages.size == 2 }
        composeRule.runOnIdle {
            assertEquals("$case: order", listOf(expected.marked, localized(R.string.error_save_changes_failed)), messages)
        }
    }

    private fun star(): SemanticsNodeInteraction = composeRule.onNodeWithTag(DetailFavoriteStarTag)

    private fun SemanticsNodeInteraction.assertToggle(state: ToggleableState) {
        composeRule.waitForIdle()
        assertEquals("$case: star state", state, fetchSemanticsNode().config[SemanticsProperties.ToggleableState])
    }

    private fun assertNoStar(message: String) =
        assertEquals(message, 0, composeRule.onAllNodesWithTag(DetailFavoriteStarTag, useUnmergedTree = true).fetchSemanticsNodes().size)

    private fun localized(id: Int): String = localizedContext(composeRule.activity).getString(id)

    private fun localizedContext(base: Context): Context {
        val configuration = Configuration(base.resources.configuration).apply { setLocale(Locale.forLanguageTag(languageTag)) }
        val localized: Resources = base.createConfigurationContext(configuration).resources
        return object : ContextWrapper(base) {
            override fun getResources(): Resources = localized
        }
    }

    private fun setHost(width: Int? = null) {
        composeRule.setContent {
            ScannerAppTheme(themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT) {
                BeamScreenTheme(BeamScreen.Detail) {
                    palette = BeamColors.current
                    scope = rememberCoroutineScope()
                    val baseContext = LocalContext.current
                    val context = remember(baseContext) { localizedContext(baseContext) }
                    val baseDensity = LocalDensity.current
                    CompositionLocalProvider(
                        LocalContext provides context,
                        LocalConfiguration provides context.resources.configuration,
                        LocalResources provides context.resources,
                        LocalDensity provides Density(baseDensity.density, fontScale)
                    ) {
                        Box(modifier = if (width != null) Modifier.requiredWidth(width.dp) else Modifier) {
                            HostedScreen()
                        }
                        if (routeShown) {
                            DetailEventCollector(emitter.events, snackbarHostState) { event ->
                                if (event is DocumentDetailEvent.NavigateBack) navigations++
                            }
                        }
                    }
                    LaunchedEffect(Unit) {
                        snapshotFlow { snackbarHostState.currentSnackbarData }
                            .collect { data -> if (data != null) messages += data.visuals.message }
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    @Composable
    private fun HostedScreen() {
        DocumentDetailScreen(
            state = DocumentDetailScreenState(
                documentId = HostedDocumentId,
                uiState = uiState,
                pdfViewerState = PdfViewerUiState(pageCount = HostedPageCount),
                folders = emptyList(),
                navigationOwnsCollapsedBack = true,
                showsOriginal = showsOriginal,
                takesInput = takesInputSignal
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
                onAction = ::onAction,
                onShowOriginal = { showsOriginal = true },
                onShowCurrent = { showsOriginal = false },
                onOpenReminderSheetConsumed = {},
                onStartSigningConsumed = {}
            ),
            reminderNotificationHost = ReminderNotificationHost(
                state = { ReminderNotificationState.Available },
                requestPermission = { it() },
                openSettings = {}
            ),
            snackbarHostState = snackbarHostState
        )
    }

    /** The view model's part, reduced: the favourite through the production code, Back as its NavigateBack. */
    private fun onAction(action: DocumentDetailAction) {
        dispatched += action
        when (action) {
            is DocumentDetailAction.ToggleFavorite -> scope.launch {
                toggleDetailFavorite(repository, emitter, HostedDocumentId, action.isFavorite) { failures++ }
            }
            DocumentDetailAction.BackClick -> scope.launch { emitter.send(DocumentDetailEvent.NavigateBack) }
            else -> Unit
        }
    }

    private fun loaded(isFavorite: Boolean, isDeleting: Boolean = false, name: String = HostedDocumentName) =
        DocumentDetailUiState.Success(
            document = hostedDocument(name = name).copy(isFavorite = isFavorite),
            isSmartSuggestionHandled = true,
            isDeleting = isDeleting
        )

    /** Stores the flag and shows it back, as the repository's stream does; every other command is unsupported. */
    private inner class FakeFavoriteRepository : DocumentCommands {
        var flag = false
        var failing = false
        val writes = mutableListOf<Boolean>()

        override suspend fun updateFavorite(id: Long, isFavorite: Boolean) {
            if (failing) throw IllegalStateException("synthetic write failure")
            writes += isFavorite
            flag = isFavorite
            uiState = loaded(isFavorite = isFavorite)
        }

        override suspend fun renameDocument(id: Long, newName: String) = unsupported()
        override suspend fun renameDocumentWithNameSource(id: Long, newName: String, nameSource: DocumentNameSource) =
            unsupported()
        override suspend fun moveDocumentsToFolder(ids: List<Long>, folderId: Long?) = unsupported()
        override suspend fun updateRequiresSignature(id: Long, requiresSignature: Boolean) = unsupported()
        override suspend fun updateSmartMetadata(id: Long, category: String?, suggestedName: String?) = unsupported()
        override suspend fun updateManualDocumentType(id: Long, documentType: DocumentType) = unsupported()

        private fun unsupported(): Nothing = throw UnsupportedOperationException("not used by the star")
    }

    private fun Color.isNear(other: Color): Boolean =
        kotlin.math.abs(red - other.red) <= ColorTolerance && kotlin.math.abs(green - other.green) <= ColorTolerance &&
            kotlin.math.abs(blue - other.blue) <= ColorTolerance

    private fun assertNear(message: String, expected: Color, actual: Color) =
        assertTrue("$message: expected $expected, was $actual", actual.isNear(expected))

    private fun contrast(a: Color, b: Color): Float {
        val la = a.luminance() + 0.05f
        val lb = b.luminance() + 0.05f
        return max(la, lb) / min(la, lb)
    }

    private data class Expected(val name: String, val marked: String, val unmarked: String)

    companion object {
        private const val Timeout = 10_000L
        private const val BeforeTimeout = 500L
        private const val AfterTimeout = 6_000L
        private const val IconContrast = 3f
        private const val ColorTolerance = 0.03f
        private const val LongName = "Umowa najmu – mieszkanie przy ulicy Długiej, aneks numer dwa do umowy głównej"

        /** The approved values (scope section 3), as packaged: the runtime messages of P3-AC6. */
        private val ExpectedTexts = mapOf(
            "pl" to Expected(name = "Ważne", marked = "Oznaczono jako ważny", unmarked = "Usunięto z ważnych"),
            "de" to Expected(name = "Wichtig", marked = "Als wichtig markiert", unmarked = "Aus „Wichtig“ entfernt")
        )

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
