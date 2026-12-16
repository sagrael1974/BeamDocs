package com.rafaelpaula.beamdocs.documents.ui.detail

import android.app.Instrumentation
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.contract.OcrViewerText
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailOcrRowTag
import java.io.File
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * `podglad-b-ocr-sheet` (P6): the recognized-text sheet in the `B-OCR-Tekst` look, hosted as the route
 * hosts Detail, in PL and DE, light and dark, at 100 %, 150 % and 200 % font. The sheet is an in-layout
 * overlay, not a modal window, so the font scale is a test density. Synthetic document and OCR text only.
 *
 * At Half the sheet keeps today's full height below the fold, so its actions are checked Expanded.
 * Copy and Share are followed to their real ends: the clipboard and the Android chooser (caught by an
 * activity monitor, never shown). With the instrumentation argument `podgladCapture=true` the scenes are
 * also saved as screenshots (evidence for the board comparison, never asserted).
 */
@RunWith(Parameterized::class)
class DetailOcrSheetBInstrumentedTest(
    private val languageTag: String,
    private val dark: Boolean,
    private val fontScale: Float
) {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var uiState by mutableStateOf<DocumentDetailUiState>(loaded(OcrStatus.DONE, SyntheticText))
    private val chooserTexts = mutableListOf<String?>()
    private val chooserMonitor = object : Instrumentation.ActivityMonitor() {
        override fun onStartActivity(intent: Intent): Instrumentation.ActivityResult? {
            if (intent.action != Intent.ACTION_CHOOSER) return null
            @Suppress("DEPRECATION")
            val target = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
            chooserTexts += target?.getStringExtra(Intent.EXTRA_TEXT)
            return Instrumentation.ActivityResult(0, null)
        }
    }
    private val prepared = OcrViewerText.prepare(text = SyntheticText, layoutJson = null)
    private val case: String get() = "$languageTag ${if (dark) "dark" else "light"} ${fontScale}x"

    @Before
    fun setUp() {
        InstrumentationRegistry.getInstrumentation().addMonitor(chooserMonitor)
        composeRule.runOnUiThread { clipboard().clearPrimaryClip() }
    }

    @After
    fun tearDown() {
        InstrumentationRegistry.getInstrumentation().removeMonitor(chooserMonitor)
    }

    /** P6-AC1: title, count, text well, two >= 60 dp actions with whole labels; the well scrolls. */
    @Test
    fun readySheetShowsTitleCountWellAndWholeActions() {
        setHost()
        openPanel()
        capture("ready-half")

        composeRule.onNode(hasText(string(R.string.ocr_text_title))).assertIsDisplayed()
        val count = localizedResources().getQuantityString(R.plurals.ocr_word_count, prepared.wordCount, prepared.wordCount)
        composeRule.onNode(hasText(count)).assertIsDisplayed()
        composeRule.onNode(hasText(FirstParagraphProbe, substring = true)).assertIsDisplayed()

        runPanelAction(R.string.ocr_panel_expand)
        capture("ready-expanded")
        composeRule.onNode(hasText(string(R.string.ocr_text_title))).assertIsDisplayed()
        listOf(R.string.ocr_text_copy_all, R.string.ocr_text_share_text).forEach { id ->
            val action = composeRule.onNode(hasText(string(id)) and hasClickAction())
            action.assertIsDisplayed().assertIsEnabled()
            val height = action.getBoundsInRoot().let { it.bottom - it.top }
            assertTrue("$case ${string(id)} is $height high", height >= ActionMinHeight - RoundingDp)
            assertNull("$case ${string(id)}", composeRule.onNode(hasText(string(id)), useUnmergedTree = true).cutDescription())
        }

        composeRule.onNode(hasText(LastParagraphProbe, substring = true)).performScrollTo().assertIsDisplayed()
    }

    /** P6-AC2: Copy and Share hand over exactly the prepared text, once each. */
    @Test
    fun copyAndShareHandOverExactlyThePreparedText() {
        setHost()
        openPanel()
        runPanelAction(R.string.ocr_panel_expand)

        action(R.string.ocr_text_copy_all).performClick()
        composeRule.waitForIdle()
        assertEquals(case, prepared.plainText, clipText())

        action(R.string.ocr_text_share_text).performClick()
        composeRule.waitForIdle()
        assertEquals(case, listOf<String?>(prepared.plainText), chooserTexts)
    }

    /**
     * P6-AC2 (F26): with no text both actions are disabled and a tap reaches neither end; the same
     * document's retained text keeps them enabled; another document never offers the previous text.
     */
    @Test
    fun actionsFollowThePreparedPayloadOnly() {
        uiState = loaded(OcrStatus.FAILED, null)
        setHost()
        openPanel()
        runPanelAction(R.string.ocr_panel_expand)
        listOf(R.string.ocr_text_copy_all, R.string.ocr_text_share_text).forEach { id ->
            action(id).assertIsNotEnabled().performClick()
        }
        composeRule.waitForIdle()
        assertNull("$case disabled copy", clipText())
        assertEquals("$case disabled share", emptyList<String?>(), chooserTexts)

        uiState = loaded(OcrStatus.DONE, SyntheticText)
        composeRule.waitForIdle()
        uiState = loaded(OcrStatus.PROCESSING, null)
        composeRule.waitForIdle()
        action(R.string.ocr_text_copy_all).assertIsEnabled().performClick()
        composeRule.waitForIdle()
        assertEquals("$case retained text", prepared.plainText, clipText())

        uiState = loaded(OcrStatus.PROCESSING, null, id = HostedDocumentId + 1)
        composeRule.waitForIdle()
        action(R.string.ocr_text_copy_all).assertIsNotEnabled()
        action(R.string.ocr_text_share_text).assertIsNotEnabled()
    }

    /** B-OCR-Stany panel texts; P6-AC5: opening and closing any state writes no clipboard, opens no chooser. */
    @Test
    fun stateBodiesExplainThemselvesAndOpeningLeaksNothing() {
        setHost()
        listOf(
            Triple(OcrStatus.PROCESSING, null, R.string.ocr_status_processing_body),
            Triple(OcrStatus.FAILED, null, R.string.ocr_status_failed_body),
            Triple(OcrStatus.NO_TEXT, null, R.string.ocr_status_no_text_body),
            Triple(OcrStatus.DONE, SyntheticText, null)
        ).forEachIndexed { index, (status, text, bodyId) ->
            // A fresh document per state: the same document would keep its retained text (F26).
            uiState = loaded(status, text, id = HostedDocumentId + StateDocumentIdOffset + index)
            composeRule.waitForIdle()
            openPanel()
            if (bodyId != null) {
                composeRule.onNode(hasText(string(bodyId))).assertIsDisplayed()
                action(R.string.ocr_text_copy_all).assertIsNotEnabled()
                capture("state-${status.name.lowercase(Locale.ROOT)}")
            }
            runPanelAction(R.string.ocr_panel_close)
            composeRule.waitUntil(Timeout) { paneNodes().isEmpty() }
        }
        assertNull("$case clipboard after open/close", clipText())
        assertEquals("$case chooser after open/close", emptyList<String?>(), chooserTexts)
    }

    private fun openPanel() {
        composeRule.waitUntil(Timeout) {
            composeRule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick))
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag(DetailOcrRowTag).performClick()
        composeRule.waitUntil(Timeout) { paneNodes().isNotEmpty() }
        composeRule.waitForIdle()
    }

    private fun runPanelAction(labelId: Int) {
        val label = string(labelId)
        val action = paneNodes().first().config[SemanticsActions.CustomActions].first { it.label == label }
        composeRule.runOnUiThread { action.action() }
        composeRule.waitForIdle()
    }

    private fun paneNodes() =
        composeRule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.PaneTitle)).fetchSemanticsNodes()

    private fun action(id: Int) = composeRule.onNode(hasText(string(id)) and hasClickAction())

    private fun clipboard(): ClipboardManager =
        composeRule.activity.getSystemService(ClipboardManager::class.java)

    private fun clipText(): String? {
        var text: String? = null
        composeRule.runOnUiThread {
            text = clipboard().primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()
        }
        return text
    }

    /** Null when the whole text fits; otherwise which line is cut. */
    private fun SemanticsNodeInteraction.cutDescription(): String? {
        val layouts = mutableListOf<TextLayoutResult>()
        fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        val layout = layouts.firstOrNull() ?: return "no text layout"
        val cutLine = (0 until layout.lineCount).firstOrNull { layout.isLineEllipsized(it) }
        if (cutLine == null && !layout.didOverflowHeight) return null
        return "line $cutLine of ${layout.lineCount}, height overflow ${layout.didOverflowHeight}"
    }

    private fun capture(scene: String) {
        if (InstrumentationRegistry.getArguments().getString("podgladCapture") != "true") return
        composeRule.waitForIdle()
        Thread.sleep(SettleMillis)
        val image = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        val directory = File(composeRule.activity.getExternalFilesDir(null), "podglad-b-ocr-sheet").apply { mkdirs() }
        File(directory, "$scene-$languageTag-${if (dark) "dark" else "light"}-${fontScale}x.png").outputStream().use {
            image.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private fun string(id: Int): String = localizedResources().getString(id)

    private fun localizedResources(): Resources = localizedContext(composeRule.activity).resources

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
            val base = LocalDensity.current
            CompositionLocalProvider(
                LocalContext provides context,
                LocalConfiguration provides context.resources.configuration,
                LocalResources provides context.resources,
                LocalDensity provides Density(base.density, fontScale)
            ) {
                HostedDetailInB(
                    dark = dark,
                    uiState = uiState,
                    snackbarHostState = remember { SnackbarHostState() }
                )
            }
        }
        composeRule.waitForIdle()
    }

    private fun loaded(status: OcrStatus, text: String?, id: Long = HostedDocumentId) =
        DocumentDetailUiState.Success(
            document = hostedDocument(ocrStatus = status, extractedText = text).copy(id = id),
            isSmartSuggestionHandled = true
        )

    private companion object {
        const val Timeout = 20_000L
        const val SettleMillis = 800L
        const val StateDocumentIdOffset = 10L
        val ActionMinHeight = Dp(60f)
        val RoundingDp = Dp(0.01f)
        const val FirstParagraphProbe = "UMOWA NAJMU LOKALU"
        const val LastParagraphProbe = "jednobrzmiących egzemplarzach"

        /** Invented rental-contract wording with invented values; no real person, place or account. */
        const val SyntheticText = "UMOWA NAJMU LOKALU MIESZKALNEGO\n" +
            "zawarta 3 marca 2026 r. w Testowie pomiędzy Wynajmującym a Najemcą.\n\n" +
            "§1 Przedmiotem najmu jest lokal przy ulicy Fikcyjnej 12/4 w Testowie o powierzchni 48 m2.\n\n" +
            "§2 Czynsz wynosi 2150,00 PLN miesięcznie i jest płatny do 10 dnia każdego miesiąca.\n\n" +
            "§3 Najemca wpłaca kaucję w wysokości 4300,00 PLN najpóźniej w dniu wydania lokalu.\n\n" +
            "§4 Umowa zostaje zawarta na czas określony od 1 kwietnia 2026 r. do 31 marca 2027 r.\n\n" +
            "§5 Najemca ponosi koszty mediów według wskazań liczników, rozliczanych co kwartał.\n\n" +
            "§6 Wynajmujący może wejść do lokalu po uprzednim uzgodnieniu terminu z Najemcą.\n\n" +
            "§7 Każda ze stron może wypowiedzieć umowę z zachowaniem jednomiesięcznego okresu.\n\n" +
            "§8 Umowę sporządzono w dwóch jednobrzmiących egzemplarzach, po jednym dla każdej ze stron."

        @JvmStatic
        @Parameterized.Parameters(name = "{0} dark={1} {2}x")
        fun cases(): List<Array<Any>> = listOf(
            arrayOf("pl", false, 1f),
            arrayOf("pl", true, 1f),
            arrayOf("de", false, 1f),
            arrayOf("de", true, 1f),
            arrayOf("pl", false, 1.5f),
            arrayOf("de", false, 1.5f),
            arrayOf("pl", false, 2f),
            arrayOf("de", false, 2f)
        )
    }
}
