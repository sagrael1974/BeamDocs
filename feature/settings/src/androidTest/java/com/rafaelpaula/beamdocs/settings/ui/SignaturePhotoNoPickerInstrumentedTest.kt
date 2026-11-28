package com.rafaelpaula.beamdocs.settings.ui

import android.content.ActivityNotFoundException
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Settings > My signature > Add > Photo when no app on the device can pick a photo. The source
 * sheet must close (a modal sheet would hide the message), the message must show once and no
 * signature source may run. The picker is a test registry whose launch throws, because
 * [ActivityNotFoundException] is a stub on the JVM.
 */
@RunWith(AndroidJUnit4::class)
class SignaturePhotoNoPickerInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val sourceCalls = mutableListOf<String>()
    private val hostState = SnackbarHostState()

    @Test
    fun photoWithoutPickerClosesTheSheetAndShowsTheMessageOnce() {
        val registry = PickerRegistry { ActivityNotFoundException("synthetic: no picker") }
        setScreen(registry)

        openSheetAndPickPhoto()

        assertEquals(listOf<Any?>("image/*"), registry.launches)
        sheetBody().assertCountEquals(0)
        composeRule.onAllNodesWithText(string(R.string.error_signature_photo_no_picker)).assertCountEquals(1)
        assertTrue(sourceCalls.isEmpty())
    }

    @Test
    fun otherLaunchFailurePropagatesAndLeavesTheSheetOpenWithoutAMessage() {
        val failure = IllegalStateException("synthetic launch failure")
        setScreen(PickerRegistry { failure })
        clickAction(string(R.string.settings_add_signature))

        try {
            clickAction(string(R.string.pick_signature))
            fail("The launch failure must propagate")
        } catch (thrown: Throwable) {
            assertSame(failure, generateSequence(thrown) { it.cause }.firstOrNull { it === failure })
        }

        // Not translated, so nothing reacts to it: the sheet the user opened is still there.
        composeRule.waitForIdle()
        sheetBody().assertCountEquals(1)
        composeRule.onAllNodesWithText(string(R.string.error_signature_photo_no_picker)).assertCountEquals(0)
        assertTrue(sourceCalls.isEmpty())
    }

    @Test
    fun photoWithAPickerKeepsTheSheetOpenUntilTheResultAndShowsNoMessage() {
        val registry = PickerRegistry { null }
        setScreen(registry)

        openSheetAndPickPhoto()

        assertEquals(listOf<Any?>("image/*"), registry.launches)
        sheetBody().assertCountEquals(1)
        composeRule.onAllNodesWithText(string(R.string.error_signature_photo_no_picker)).assertCountEquals(0)
        assertTrue(sourceCalls.isEmpty())
    }

    private fun setScreen(registry: ActivityResultRegistry) {
        val owner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry: ActivityResultRegistry = registry
        }
        composeRule.setContent {
            SettingsTestScene {
                CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                    SignatureSettingsScreen(
                        savedSignature = null,
                        signatureBitmap = null,
                        isImportingSignature = false,
                        snackbarHostState = hostState,
                        sources = SignatureSources(
                            onImage = { sourceCalls += "onImage" },
                            onPdf = { sourceCalls += "onPdf" },
                            onDrawn = { sourceCalls += "onDrawn" },
                            drawingSurface = { _, _ -> sourceCalls += "drawingSurface" }
                        ),
                        onDeleteSignature = { sourceCalls += "onDelete" },
                        onNavigateBack = {}
                    )
                }
            }
        }
    }

    private fun openSheetAndPickPhoto() {
        clickAction(string(R.string.settings_add_signature))
        sheetBody().assertCountEquals(1)
        clickAction(string(R.string.pick_signature))
        composeRule.waitForIdle()
    }

    private fun sheetBody() = composeRule.onAllNodesWithText(string(R.string.settings_signature_add_body))

    private fun clickAction(label: String) {
        composeRule.onNode(hasText(label) and hasClickAction()).performClick()
    }

    private fun string(id: Int): String = composeRule.activity.getString(id)

    /** Records each picker start; [failure] decides whether the start throws. */
    private class PickerRegistry(private val failure: () -> Throwable?) : ActivityResultRegistry() {
        val launches = mutableListOf<Any?>()

        override fun <I, O> onLaunch(
            requestCode: Int,
            contract: ActivityResultContract<I, O>,
            input: I,
            options: ActivityOptionsCompat?
        ) {
            launches += input
            failure()?.let { throw it }
        }
    }
}
