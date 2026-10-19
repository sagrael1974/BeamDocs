package com.rafaelpaula.beamdocs.pdf.ui.viewer

import android.graphics.Bitmap
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentPageZoomGestures
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A page that is only waiting keeps one placeholder. Detail asks for page zero right after it
 * opens, so the slot goes from Empty to Loading while the thumbnail is on screen; both show the
 * same thumbnail. Measured on device on 2026-10-09: treated as new content, the slot crossfaded
 * to a second placeholder that loaded the thumbnail again, and for 6-45 ms the page faded towards
 * an empty sheet.
 */
@RunWith(AndroidJUnit4::class)
class PdfViewerPlaceholderContinuityInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var thumbnail: File
    private var slot by mutableStateOf<PdfViewerPageSlot>(PdfViewerPageSlot.Empty)

    @Before
    fun writeThumbnail() {
        thumbnail = File(composeRule.activity.cacheDir, "continuity-thumbnail.png")
        val bitmap = Bitmap.createBitmap(ThumbnailWidthPx, ThumbnailHeightPx, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(ThumbnailColor)
        thumbnail.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }

    @After
    fun deleteThumbnail() {
        thumbnail.delete()
    }

    @Test
    fun theThumbnailStaysWhenAWaitingPageStartsLoading() {
        setPage()
        composeRule.waitUntil(timeoutMillis = 5_000) { centerColor() == ThumbnailColor }

        composeRule.mainClock.autoAdvance = false
        composeRule.runOnIdle { slot = PdfViewerPageSlot.Loading }
        composeRule.mainClock.advanceTimeBy(PdfPageContentCrossfadeMillis / 2L)

        assertEquals(
            "the page halfway through the old crossfade",
            Integer.toHexString(ThumbnailColor),
            Integer.toHexString(centerColor())
        )
    }

    @Test
    fun theRenderedPageArrivesOverTheThumbnailWithoutDimmingIt() {
        setPage()
        composeRule.waitUntil(timeoutMillis = 5_000) { centerColor() == ThumbnailColor }
        // The rendered page in the thumbnail's colour: any frame darker than both is the sheet
        // under them showing through.
        val rendered = Bitmap.createBitmap(ThumbnailWidthPx, ThumbnailHeightPx, Bitmap.Config.ARGB_8888)
        rendered.eraseColor(ThumbnailColor)

        composeRule.mainClock.autoAdvance = false
        composeRule.runOnIdle { slot = PdfViewerPageSlot.Ready(rendered) }
        composeRule.mainClock.advanceTimeBy(PdfPageContentCrossfadeMillis / 2L)

        assertEquals(
            "the page halfway from thumbnail to render",
            Integer.toHexString(ThumbnailColor),
            Integer.toHexString(centerColor())
        )
    }

    private fun centerColor(): Int {
        val pixels = composeRule.onRoot().captureToImage().toPixelMap()
        val color = pixels[pixels.width / 2, pixels.height / 2]
        return Color.argb(
            (color.alpha * 255).toInt(),
            (color.red * 255).toInt(),
            (color.green * 255).toInt(),
            (color.blue * 255).toInt()
        )
    }

    private fun setPage() {
        val uri = thumbnail.absolutePath
        composeRule.setContent {
            Box(modifier = Modifier.size(width = 300.dp, height = 424.dp)) {
                PdfViewerPageItem(
                    state = PdfViewerPageItemState(
                        pageIndex = 0,
                        slot = slot,
                        thumbnailUri = uri,
                        rotationRequest = 0
                    ),
                    callbacks = PdfViewerPageItemCallbacks(onPageNeedsRender = null),
                    config = PdfViewerPageItemConfig(modifier = Modifier.fillMaxSize(), zoom = DocumentPageZoomGestures.Off)
                )
            }
        }
        composeRule.waitForIdle()
    }
}

private const val ThumbnailWidthPx = 600
private const val ThumbnailHeightPx = 848
private val ThumbnailColor = Color.rgb(0xD0, 0x20, 0x20)
