package com.rafaelpaula.beamdocs.settings.ui

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.settings.ui.components.SignatureSourceSelectionSheet
import com.rafaelpaula.beamdocs.signatures.domain.model.DrawnSignature
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureInkColor
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureStroke
import com.rafaelpaula.beamdocs.signatures.domain.model.StrokePoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * What the signature screen does, pinned before its Redesign B look (`opcje-b-subpages`, P3-AC3) and
 * unchanged by it: its states, the source sheet, the delivered and the cancelled source results, the
 * delete confirmation and the busy overlay. The REAL screen over fake state inside [SettingsBScene].
 * Nodes are found by text, description and click action, never by layout.
 *
 * Not reached here: a delivered scan. Its launch needs the ML Kit scanner of Google Play services, so
 * only the sheet's own scan callback is pinned. The no-picker message is
 * [SignaturePhotoNoPickerInstrumentedTest].
 */
@RunWith(AndroidJUnit4::class)
class SignatureSettingsBehaviourPinInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = SettingsBScene(composeRule)
    private val calls = mutableListOf<String>()
    private val hostState = SnackbarHostState()
    private val registry = ResultRegistry()
    private var saved by mutableStateOf(false)
    private var busy by mutableStateOf(false)

    private var closeDrawing: () -> Unit = {}
    private var confirmDrawing: (DrawnSignature) -> Unit = {}
    private val savedDrawings = mutableListOf<DrawnSignature>()
    private val savedImages = mutableListOf<Uri>()

    // States

    @Test
    fun savedStateShowsThePreviewTheStatusAndBothActions() {
        show(saved = true)

        preview().assertIsDisplayed()
        text(R.string.settings_signature_saved_local).assertIsDisplayed()
        text(R.string.premium_status_saved_locally).assertIsDisplayed()
        action(R.string.settings_replace_signature).assertIsDisplayed()
        action(R.string.settings_delete_signature).assertIsDisplayed()
        assertAbsent(R.string.settings_add_signature)
        assertCalls()
    }

    @Test
    fun emptyStateOffersOnlyAdd() {
        show(saved = false)

        text(R.string.settings_my_signature_desc).assertIsDisplayed()
        action(R.string.settings_add_signature).assertIsDisplayed()
        assertAbsent(R.string.settings_replace_signature)
        assertAbsent(R.string.settings_delete_signature)
        composeRule.onAllNodes(hasContentDescription(string(R.string.cd_signature_preview))).assertCountEquals(0)
        assertCalls()
    }

    @Test
    fun aMessagePutIntoTheHostIsDisplayed() {
        show(saved = true)
        val scope = CoroutineScope(Dispatchers.Main)
        try {
            scope.launch { hostState.showSnackbar(MESSAGE) }
            composeRule.waitUntil(5_000) {
                composeRule.onAllNodesWithText(MESSAGE).fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNode(hasText(MESSAGE)).assertIsDisplayed()
        } finally {
            scope.cancel()
        }
        assertSavedStateStays()
    }

    @Test
    fun backCallsBackOnce() {
        show(saved = true)
        back().performClick()
        composeRule.waitForIdle()
        assertCalls("back")
    }

    // Busy

    @Test
    fun busyOverSavedTakesTheTapsKeepsTheControlsComposedAndLeavesBack() = busyTakesTheTaps(
        saved = true,
        controls = listOf(R.string.settings_replace_signature, R.string.settings_delete_signature)
    )

    @Test
    fun busyOverEmptyTakesTheTapsKeepsTheControlsComposedAndLeavesBack() = busyTakesTheTaps(
        saved = false,
        controls = listOf(R.string.settings_add_signature)
    )

    /** The same taps without [busy] open the sheet and the dialog: the tests below this one. */
    private fun busyTakesTheTaps(saved: Boolean, controls: List<Int>) {
        show(saved)
        // The spinner never ends, so the clock is driven by hand while it is composed.
        composeRule.mainClock.autoAdvance = false
        composeRule.runOnUiThread { busy = true }
        settle()

        text(R.string.signature_importing).assertIsDisplayed()
        controls.forEach { control ->
            action(control).assertExists()
            action(control).performClick() // a real touch at the control's centre
            settle()
        }
        if (saved) {
            preview().performClick()
            settle()
        }
        assertAbsent(R.string.settings_signature_replace_title)
        assertAbsent(R.string.settings_signature_add_title)
        assertAbsent(R.string.settings_delete_signature_confirm_title)
        assertCalls()

        back().performClick()
        settle()
        assertCalls("back")
    }

    // Source sheet

    @Test
    fun replaceOpensTheSheetWithThreeOptions() {
        show(saved = true)
        action(R.string.settings_replace_signature).performClick()
        assertSheetOpen(R.string.settings_signature_replace_title, R.string.settings_signature_replace_body)
    }

    @Test
    fun aTapOnThePreviewAsksToReplace() {
        show(saved = true)
        preview().performClick()
        assertSheetOpen(R.string.settings_signature_replace_title, R.string.settings_signature_replace_body)
    }

    @Test
    fun addOpensTheSheetWithThreeOptions() {
        show(saved = false)
        action(R.string.settings_add_signature).performClick()
        assertSheetOpen(R.string.settings_signature_add_title, R.string.settings_signature_add_body)
    }

    @Test
    fun theDrawOptionCallsOnlyItsOwnCallbackOnce() = optionCalls(R.string.signature_draw, "draw")

    @Test
    fun theScanOptionCallsOnlyItsOwnCallbackOnce() = optionCalls(R.string.scan_signature, "scan")

    @Test
    fun thePhotoOptionCallsOnlyItsOwnCallbackOnce() = optionCalls(R.string.pick_signature, "pick")

    private fun optionCalls(option: Int, expected: String) {
        scene.show {
            SignatureSourceSelectionSheet(
                isReplacing = false,
                onDraw = { calls += "draw" },
                onScan = { calls += "scan" },
                onPick = { calls += "pick" },
                onDismiss = { calls += "dismiss" }
            )
        }
        action(option).performClick()
        composeRule.waitForIdle()
        assertCalls(expected)
    }

    @Test
    fun closingTheSheetWithBackCallsNoSource() {
        show(saved = true)
        action(R.string.settings_replace_signature).performClick()
        assertSheetOpen(R.string.settings_signature_replace_title, R.string.settings_signature_replace_body)

        pressBack()
        composeRule.waitForIdle()

        assertAbsent(R.string.settings_signature_replace_title)
        assertSavedStateStays()
    }

    @Test
    fun closingTheSheetWithATapOutsideCallsNoSource() {
        show(saved = true)
        action(R.string.settings_replace_signature).performClick()
        assertSheetOpen(R.string.settings_signature_replace_title, R.string.settings_signature_replace_body)

        tapOutside()

        assertAbsent(R.string.settings_signature_replace_title)
        assertSavedStateStays()
    }

    // Source results

    @Test
    fun aConfirmedDrawingIsSavedOnce() {
        openDrawing()
        composeRule.runOnIdle { confirmDrawing(DRAWING) }
        composeRule.waitForIdle()

        assertCalls("drawn")
        assertSame(DRAWING, savedDrawings.single())
        composeRule.onAllNodesWithText(DRAWING_SURFACE).assertCountEquals(0)
    }

    @Test
    fun aDismissedDrawingSavesNothing() {
        openDrawing()
        composeRule.runOnIdle { closeDrawing() }
        composeRule.waitForIdle()

        composeRule.onAllNodesWithText(DRAWING_SURFACE).assertCountEquals(0)
        assertSavedStateStays()
    }

    @Test
    fun aDeliveredPhotoIsSavedOnceAndClosesTheSheet() {
        openPicker()
        registry.deliver(Activity.RESULT_OK, Intent().setData(PHOTO))

        assertCalls("image")
        assertEquals(PHOTO, savedImages.single())
        assertAbsent(R.string.settings_signature_replace_title)
    }

    @Test
    fun aCancelledPhotoSavesNothing() {
        openPicker()
        registry.deliver(Activity.RESULT_CANCELED, null)

        assertAbsent(R.string.settings_signature_replace_title)
        assertSavedStateStays()
    }

    // Delete

    @Test
    fun deleteAsksFirstAndConfirmingDeletesOnce() {
        openDeleteConfirmation()
        action(R.string.delete).performClick()
        composeRule.waitForIdle()

        assertCalls("delete")
        assertAbsent(R.string.settings_delete_signature_confirm_title)
    }

    @Test
    fun cancellingTheConfirmationDeletesNothing() = closingTheConfirmation { action(R.string.cancel).performClick() }

    @Test
    fun backOnTheConfirmationDeletesNothing() = closingTheConfirmation { pressBack() }

    @Test
    fun aTapOutsideTheConfirmationDeletesNothing() = closingTheConfirmation { tapOutside() }

    private fun closingTheConfirmation(close: () -> Unit) {
        openDeleteConfirmation()
        close()
        composeRule.waitForIdle()
        assertAbsent(R.string.settings_delete_signature_confirm_title)
        assertSavedStateStays()
    }

    // Steps

    private fun show(saved: Boolean) {
        this.saved = saved
        val owner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry: ActivityResultRegistry = registry
        }
        scene.show {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                SignatureSettingsScreen(
                    savedSignature = if (this.saved) SignatureItem(ref = "synthetic-ref", createdAt = 0L) else null,
                    signatureBitmap = if (this.saved) SIGNATURE else null,
                    isImportingSignature = busy,
                    snackbarHostState = hostState,
                    sources = SignatureSources(
                        onImage = {
                            calls += "image"
                            savedImages += it.unwrapForOperation()
                        },
                        onPdf = { calls += "pdf" },
                        onDrawn = {
                            calls += "drawn"
                            savedDrawings += it
                        },
                        drawingSurface = { onDismiss, onConfirm ->
                            closeDrawing = onDismiss
                            confirmDrawing = onConfirm
                            androidx.compose.material3.Text(DRAWING_SURFACE)
                        }
                    ),
                    onDeleteSignature = { calls += "delete" },
                    onNavigateBack = { calls += "back" }
                )
            }
        }
    }

    private fun openDrawing() {
        show(saved = true)
        action(R.string.settings_replace_signature).performClick()
        action(R.string.signature_draw).performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText(DRAWING_SURFACE).assertCountEquals(1)
        assertAbsent(R.string.settings_signature_replace_title)
        assertCalls()
    }

    private fun openPicker() {
        show(saved = true)
        action(R.string.settings_replace_signature).performClick()
        action(R.string.pick_signature).performClick()
        composeRule.waitForIdle()
        assertEquals(listOf<Any?>("image/*"), registry.launches.map { it.second })
        assertCalls()
    }

    private fun openDeleteConfirmation() {
        show(saved = true)
        action(R.string.settings_delete_signature).performClick()
        composeRule.waitForIdle()
        text(R.string.settings_delete_signature_confirm_title).assertIsDisplayed()
        assertCalls()
    }

    private fun ResultRegistry.deliver(resultCode: Int, data: Intent?) {
        composeRule.runOnIdle { dispatchResult(launches.single().first, resultCode, data) }
        composeRule.waitForIdle()
    }

    /** A touch near the top-left corner of the display, through the window that has the focus. */
    private fun tapOutside() {
        composeRule.waitForIdle()
        val metrics = composeRule.activity.resources.displayMetrics
        val x = 8f * metrics.density
        val y = 80f * metrics.density
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val down = SystemClock.uptimeMillis()
        listOf(MotionEvent.ACTION_DOWN to down, MotionEvent.ACTION_UP to down + 40).forEach { (kind, time) ->
            val event = MotionEvent.obtain(down, time, kind, x, y, 0)
            event.source = InputDevice.SOURCE_TOUCHSCREEN
            check(automation.injectInputEvent(event, true)) { "the tap was not delivered" }
            event.recycle()
        }
        composeRule.waitForIdle()
    }

    private fun settle() {
        composeRule.mainClock.advanceTimeBy(1_000)
    }

    // Reads

    private fun assertSheetOpen(title: Int, body: Int) {
        composeRule.waitForIdle()
        text(title).assertIsDisplayed()
        text(body).assertIsDisplayed()
        listOf(R.string.signature_draw, R.string.scan_signature, R.string.pick_signature).forEach {
            action(it).assertIsDisplayed()
        }
        assertCalls()
    }

    private fun assertSavedStateStays() {
        assertCalls()
        preview().assertIsDisplayed()
        action(R.string.settings_replace_signature).assertExists()
        action(R.string.settings_delete_signature).assertExists()
    }

    private fun assertCalls(vararg expected: String) = assertEquals(expected.toList(), calls)

    private fun assertAbsent(id: Int) {
        composeRule.onAllNodesWithText(string(id)).assertCountEquals(0)
    }

    private fun text(id: Int) = composeRule.onNode(hasText(string(id)))

    private fun action(id: Int) = composeRule.onNode(hasText(string(id)) and hasClickAction())

    private fun preview() = described(R.string.cd_signature_preview)

    private fun back() = described(R.string.cd_back)

    private fun described(id: Int) = composeRule.onNode(clickableDescribed(string(id)))

    private fun clickableDescribed(description: String): SemanticsMatcher =
        hasContentDescription(description) and hasClickAction()

    private fun string(id: Int): String = scene.string(id)

    /** Records each launch with its request code; results are delivered by the test. */
    private class ResultRegistry : ActivityResultRegistry() {
        val launches = mutableListOf<Pair<Int, Any?>>()

        override fun <I, O> onLaunch(
            requestCode: Int,
            contract: ActivityResultContract<I, O>,
            input: I,
            options: ActivityOptionsCompat?
        ) {
            launches += requestCode to input
        }
    }

    private companion object {
        const val MESSAGE = "Synthetic message"
        const val DRAWING_SURFACE = "Synthetic drawing surface"
        val PHOTO: Uri = Uri.parse("content://synthetic.beamdocs.test/photo")
        val DRAWING = DrawnSignature(
            strokes = listOf(SignatureStroke(listOf(StrokePoint(0.1f, 0.5f, 1f, 0L), StrokePoint(0.9f, 0.4f, 1f, 16L)))),
            aspectRatio = 2f,
            inkColor = SignatureInkColor.Blue
        )

        /** A signature drawn here, never a file. */
        val SIGNATURE: Bitmap = Bitmap.createBitmap(300, 100, Bitmap.Config.ARGB_8888).also { bitmap ->
            val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                strokeWidth = 6f
            }
            Canvas(bitmap).drawLine(20f, 70f, 280f, 30f, ink)
        }
    }
}
