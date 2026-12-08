package com.rafaelpaula.beamdocs.documents.ui.list

import android.graphics.Bitmap
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.home.HomeLoadingContent
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DOCUMENT_CARD_TRAY_TAG
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardCallbacks
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardSelection
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.HomeDocumentCard
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * S3-B2b, E1: Redesign B document-card captures, taken by Compose (`captureToImage` of production
 * composables over synthetic fixtures, never a device screenshot), light and dark x PL and DE, at the
 * system font scale the emulator has. `Wszystkie` is the production root of S3-B2a; the list, Start
 * and tray surfaces are the production card, list and skeleton composables hosted in a B screen. The
 * PNGs go to `s3b2b/captures/` in the test app's external files directory; the host pulls them.
 */
@RunWith(AndroidJUnit4::class)
class DocumentCardBCaptureInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val percent: Int get() = Math.round(composeRule.activity.resources.configuration.fontScale * 100)
    private val out: File by lazy {
        File(InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null), "s3b2b/captures")
            .apply { mkdirs() }
    }
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    private var mode by mutableStateOf(ThemeMode.LIGHT)
    private var localeTag by mutableStateOf("pl-PL")
    private var body by mutableStateOf<@Composable () -> Unit>({})
    private var scene: DocumentsRootBScene? = null

    @After
    fun tearDown() {
        scene?.scene?.tearDown()
    }

    @Test
    fun wszystkie() {
        val r = DocumentsRootBScene(composeRule).also { scene = it }
        r.show(items = DocumentsRootBScene.many(64))
        forEachCell(DOCUMENT_CARD_TRAY_TAG) { m, tag -> r.update { r.mode = m; r.localeTag = tag; r.widthDp = null } }
            .forEach { cell -> write("wszystkie__$cell") }
    }

    @Test
    fun listsTrayAndStart() {
        val entries = DocumentCardBFixtures.entries(
            context,
            ocr = mapOf(5L to OcrStatus.PROCESSING, 6L to OcrStatus.FAILED)
        )
        composeRule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.Locales(LocaleList(localeTag))) {
                ScannerAppTheme(themeMode = mode) {
                    BeamScreenTheme(BeamScreen.Folders) {
                        Box(modifier = Modifier.fillMaxSize().background(BeamColors.current.bg).testTag(ROOT)) {
                            Column(modifier = Modifier.padding(horizontal = 16.dp)) { body() }
                        }
                    }
                }
            }
        }
        // The list surfaces (Wszystkie, filtered, folder drill-down, nested list) share DocumentsList.
        body = { CardList(entries, selectedId = null) }
        capture("list", DOCUMENT_CARD_TRAY_TAG)
        body = { CardList(entries, selectedId = 2L) }
        capture("list-selected", DOCUMENT_CARD_TRAY_TAG)
        body = { CardList(entries.filter { it.doc.id >= 5 }, selectedId = 6L) }
        capture("ocr-states", DOCUMENT_CARD_TRAY_TAG)
        body = { Box(Modifier.height(520.dp)) { HomeLoadingContent(leaving = false) } }
        capture("start-skeleton", DocumentListTestTags.HomeLoadingSkeletonRow)
        body = { CardList(entries.take(4), selectedId = null, heading = false) }
        capture("start-loaded", DOCUMENT_CARD_TRAY_TAG)
    }

    @Composable
    private fun CardList(entries: List<DocumentCardBFixtures.Entry>, selectedId: Long?, heading: Boolean = true) {
        val docs = entries.map { it.doc }
        val items = buildDocumentListItems(
            docs,
            if (heading) DocumentListGrouping.DateAdded else DocumentListGrouping.None,
            DocumentListDateContext(LocalDate.of(2026, 12, 8), ZoneOffset.UTC)
        )
        items.forEachIndexed { index, item ->
            val gap = documentListGapBefore(items.getOrNull(index - 1), item)
            when (item) {
                is DocumentListItem.Header ->
                    Box(Modifier.padding(top = headerTop(gap))) {
                        com.rafaelpaula.beamdocs.documents.ui.list.components.DocumentListGroupHeader(item)
                    }
                is DocumentListItem.Document -> {
                    val doc = item.document
                    HomeDocumentCard(
                        document = doc,
                        callbacks = DocumentCardCallbacks(onClick = {}, onLongClick = {}, onAction = {}),
                        selection = DocumentCardSelection(doc.id == selectedId, selectedId != null),
                        reminder = entries.first { it.doc.id == doc.id }.reminder,
                        showSeparatorAbove = gap == DocumentListGap.BetweenRows,
                        modifier = Modifier.padding(top = headerTop(gap, cardOnly = true))
                    )
                }
            }
        }
    }

    private fun headerTop(gap: DocumentListGap, cardOnly: Boolean = false) =
        if (gap == DocumentListGap.HeaderToCard || (!cardOnly && gap == DocumentListGap.BeforeGroup)) 8.dp else 0.dp

    private fun capture(surface: String, subjectTag: String) {
        forEachCell(subjectTag) { m, tag -> composeRule.runOnIdle { mode = m; localeTag = tag } }
            .forEach { cell -> write("${surface}__$cell") }
    }

    /** Runs [apply] for each light/dark x PL/DE cell, waits for images, and returns each cell's file label. */
    private fun forEachCell(subjectTag: String, apply: (ThemeMode, String) -> Unit): List<String> {
        val cells = mutableListOf<String>()
        listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { m ->
            listOf("pl-PL" to "pl", "de-DE" to "de").forEach { (tag, short) ->
                apply(m, tag)
                composeRule.waitForIdle()
                // Past the skeleton's reveal delay (150 ms) on the test clock, then real time for images.
                composeRule.mainClock.advanceTimeBy(500)
                Thread.sleep(700)
                composeRule.waitForIdle()
                check(
                    composeRule.onAllNodes(hasTestTag(subjectTag), useUnmergedTree = true)
                        .fetchSemanticsNodes().isNotEmpty()
                ) { "capture subject '$subjectTag' is not on screen in ${m.name}/$tag" }
                cells += "${m.name.lowercase()}_${short}_fs$percent"
                pending += composeRule.onRoot().captureToImage().asAndroidBitmap()
            }
        }
        return cells
    }

    private val pending = ArrayDeque<Bitmap>()

    private fun write(name: String) {
        val bitmap = pending.removeFirst()
        FileOutputStream(File(out, "api${Build.VERSION.SDK_INT}_$name.png")).use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private companion object {
        const val ROOT = "card-b-root"
    }
}
