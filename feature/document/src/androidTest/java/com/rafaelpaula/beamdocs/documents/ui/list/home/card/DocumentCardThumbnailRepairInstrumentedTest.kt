package com.rafaelpaula.beamdocs.documents.ui.list.home.card

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import com.rafaelpaula.beamdocs.core.ui.components.beamImageLoaderBuilder
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.core.ui.theme.BeamFolderTone
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentThumbnailResolver
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * The resolver keeps a loaded thumbnail when the list comes back to the foreground, so a readable
 * copy removed in the background has to repair itself through the real image loader: Coil's
 * failed load reports back, the resolver writes a fresh copy and bumps the generation, and the
 * card shows the thumbnail again. Synthetic files only, in the test's own cache directory.
 *
 * The test application is not the app's, so the test installs the app's loader configuration.
 */
@OptIn(DelicateCoilApi::class)
class DocumentCardThumbnailRepairInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var scope: CoroutineScope
    private lateinit var directory: File
    private lateinit var readableCopy: File
    private lateinit var resolver: DocumentThumbnailResolver
    private lateinit var imageLoader: ImageLoader
    private val resolves = AtomicInteger()
    private val loadFailures = AtomicInteger()
    private val settlements = AtomicInteger()

    /** Whether resolving writes the readable copy, as a decrypt does; false models an unreadable source. */
    @Volatile
    private var resolveWritesCopy = true
    private var cardComposed by mutableStateOf(true)

    /** Draws the card under Redesign B instead of the default Quiet Professional. */
    private var useB = false

    /** The `finanse` container the B composition resolved (S3-B3a1, A8). */
    @Volatile
    private var trayTone = androidx.compose.ui.graphics.Color.Unspecified

    @Before
    fun setUp() {
        imageLoader = beamImageLoaderBuilder(composeRule.activity).build()
        SingletonImageLoader.setUnsafe(imageLoader)
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        directory = File(composeRule.activity.cacheDir, "thumbnail-repair-test").apply {
            deleteRecursively()
            mkdirs()
        }
        // A distinct name per test keeps the image loader's memory cache from carrying over.
        readableCopy = File(directory, "synthetic-${System.nanoTime()}.png")
        resolver = DocumentThumbnailResolver(scope) { _ ->
            resolves.incrementAndGet()
            if (resolveWritesCopy) writeSyntheticThumbnail(readableCopy)
            readableCopy.absolutePath
        }
        resolver.updateCurrentThumbnailRefs(listOf(documentItem()), isCompleteLibrary = true)
    }

    @After
    fun tearDown() {
        scope.cancel()
        imageLoader.shutdown()
        SingletonImageLoader.reset()
        directory.deleteRecursively()
    }

    @Test
    fun aCopyRemovedWhileLockedRepairsItselfWhenTheCardComesBack() = repairAfterLock()

    @Test
    fun aThumbnailWhoseRepairFailedLoadsAgainAfterTheNextStart() = repairAfterNextStart()

    /**
     * The same two repairs with the card drawn by Redesign B: the page sits in the 48x58 tray (S3-B2b,
     * B4), and the tray keeps the document's folder tone before, during and after the repair (S3-B3a1,
     * A8: a document of folder id 2, the `finanse` container).
     */
    @Test
    fun aCopyRemovedWhileLockedRepairsItselfInTheBTray() {
        useB = true
        repairAfterLock()
    }

    @Test
    fun aThumbnailWhoseRepairFailedLoadsAgainAfterTheNextStartInTheBTray() {
        useB = true
        repairAfterNextStart()
    }

    private fun repairAfterLock() {
        setCard()
        assertTrayTone("before the first load")
        awaitThumbnailShown()
        assertTrayTone("with the thumbnail shown")

        // App Lock: the shell drops the list while locked and the cleanup deletes readable copies.
        composeRule.runOnIdle { cardComposed = false }
        composeRule.runOnIdle {
            assertEquals(true, readableCopy.delete())
            resolver.onForegrounded()
        }
        composeRule.runOnIdle { cardComposed = true }
        assertTrayTone("while the repair runs")

        awaitThumbnailShown()
        assertTrayTone("after the repair")
        composeRule.runOnIdle { assertEquals("initial resolve and one repair", 2, resolves.get()) }
    }

    private fun repairAfterNextStart() {
        resolveWritesCopy = false
        setCard()
        assertTrayTone("before the first load")
        // The first load fails, the one re-resolve finds nothing either: the card holds its failure.
        composeRule.waitUntil(TIMEOUT_MS) { resolves.get() == 2 && loadFailures.get() == 2 }
        composeRule.waitForIdle()
        assertEquals(false, thumbnailShown())
        assertTrayTone("while the failure is held")
        // One settlement per failed load, never more: each failure settled that load once.
        assertEquals("settlements match the failed loads", loadFailures.get(), settlements.get())

        resolveWritesCopy = true
        composeRule.runOnIdle { resolver.onForegrounded() }

        awaitThumbnailShown()
        assertTrayTone("after the next start")
        composeRule.runOnIdle { assertEquals(3, resolves.get()) }
    }

    /**
     * Under B, the tray's 4 dp side band at mid-height is the `finanse` container (folder id 2); the
     * tray fills the tagged box from its top start. Nothing to check for the Quiet Professional square.
     */
    private fun assertTrayTone(phase: String) {
        if (!useB) return
        composeRule.waitForIdle()
        val pixels = composeRule.onNodeWithTag(THUMBNAIL_TAG).captureToImage().toPixelMap()
        val density = composeRule.density.density
        val sample = pixels[(2f * density).toInt(), (29f * density).toInt()]
        val expected = trayTone
        val close = listOf(sample.red to expected.red, sample.green to expected.green, sample.blue to expected.blue)
            .all { (a, b) -> kotlin.math.abs(a - b) <= 2f / 255f }
        assertTrue("$phase: tray side band $sample, expected the folder tone $expected", close)
    }

    /** The card's own request effect and thumbnail, fed from the resolver as the list maps it. */
    private fun setCard() {
        composeRule.setContent {
            CardTheme {
                if (cardComposed) {
                    val resolved by resolver.resolvedThumbnails.collectAsState()
                    val thumbnail = resolved[DOCUMENT_ID]
                    val document = documentUiModel(
                        thumbnailUri = thumbnail?.readablePath,
                        generation = thumbnail?.generation ?: 0
                    )
                    LaunchedEffect(document.id, document.thumbnailRef, document.thumbnailUri) {
                        resolver.requestThumbnail(document.id, document.thumbnailRef)
                    }
                    Box(Modifier.testTag(THUMBNAIL_TAG)) {
                        DocumentCardThumbnail(
                            document = document,
                            isSelected = false,
                            size = THUMBNAIL_SIZE,
                            onThumbnailLoadFailed = {
                                loadFailures.incrementAndGet()
                                resolver.onThumbnailLoadFailed(document.id, THUMBNAIL_REF)
                            },
                            onThumbnailSettled = { settlements.incrementAndGet() }
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun CardTheme(content: @Composable () -> Unit) {
        if (useB) {
            ScannerAppTheme {
                BeamScreenTheme(BeamScreen.Folders) {
                    val tone = BeamFolderTone.Finanse.container
                    SideEffect { trayTone = tone }
                    content()
                }
            }
        } else {
            content()
        }
    }

    private fun awaitThumbnailShown() {
        composeRule.waitUntil(TIMEOUT_MS) { thumbnailShown() }
    }

    /** The synthetic thumbnail is pure red; the placeholder and loading surfaces are not. */
    private fun thumbnailShown(): Boolean {
        val pixels = composeRule.onNodeWithTag(THUMBNAIL_TAG).captureToImage().toPixelMap()
        val center = pixels[pixels.width / 2, pixels.height / 2]
        return center.red > 0.5f && center.green < 0.25f && center.blue < 0.25f
    }

    private fun writeSyntheticThumbnail(file: File) {
        val bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(AndroidColor.RED)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }

    private fun documentItem() = DocumentItem(
        id = DOCUMENT_ID,
        fileName = "Synthetic.pdf",
        fileUri = "",
        thumbnailUri = null,
        createdAt = 0L,
        pageCount = 1,
        thumbnailRef = THUMBNAIL_REF
    )

    private fun documentUiModel(thumbnailUri: String?, generation: Int) = DocumentUiModel(
        id = DOCUMENT_ID,
        fileName = "Synthetic.pdf",
        displayName = "Synthetic",
        formattedDate = "8 Oct 2026",
        pageCount = 1,
        thumbnailUri = thumbnailUri,
        fileUri = "",
        formattedSize = "1 KB",
        ocrStatus = OcrStatus.DONE,
        extractedText = null,
        thumbnailRef = THUMBNAIL_REF,
        thumbnailGeneration = generation,
        folderId = if (useB) FOLDER_ID else null,
        folderName = if (useB) "Finanse" else null
    )

    private companion object {
        const val DOCUMENT_ID = 1L
        const val FOLDER_ID = 2L
        const val THUMBNAIL_REF = "secure/synthetic.bdthumb"
        const val THUMBNAIL_TAG = "thumbnail"
        const val TIMEOUT_MS = 5_000L
        val THUMBNAIL_SIZE = 96.dp
    }
}
