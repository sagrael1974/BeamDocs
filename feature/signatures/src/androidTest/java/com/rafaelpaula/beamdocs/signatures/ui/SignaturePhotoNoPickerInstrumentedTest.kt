package com.rafaelpaula.beamdocs.signatures.ui

import android.content.ActivityNotFoundException
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The editor's Photo source when no app on the device can pick a photo, driven through the source
 * sheet content and the production [rememberSignDocumentSession] over a real
 * [SignDocumentViewModel]. The sheet is closed first (the host's `onSourceChosen`), then the start
 * fails and the session reports it; nothing is imported. The picker is a test registry whose
 * launch throws, because [ActivityNotFoundException] is a stub on the JVM.
 */
@RunWith(AndroidJUnit4::class)
class SignaturePhotoNoPickerInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val events = mutableListOf<String>()
    private val signatures = RecordingSavedSignatureRepository()
    private val sessions = mutableListOf<SignDocumentSession>()
    private var onNoImagePicker by mutableStateOf<() -> Unit>({ events += "onNoImagePicker" })

    @Test
    fun photoWithoutPickerClosesTheSheetFirstThenReportsAndImportsNothing() {
        setSession(PickerRegistry { ActivityNotFoundException("synthetic: no picker") })

        clickPhoto()

        assertEquals(listOf("onSourceChosen", "launch", "onNoImagePicker"), events)
        assertTrue(signatures.imports.isEmpty())
    }

    @Test
    fun otherLaunchFailurePropagatesAndIsNotReportedAsNoPicker() {
        val failure = IllegalStateException("synthetic launch failure")
        setSession(PickerRegistry { failure })

        try {
            clickPhoto()
            fail("The launch failure must propagate")
        } catch (thrown: Throwable) {
            assertSame(failure, generateSequence(thrown) { it.cause }.firstOrNull { it === failure })
        }

        assertEquals(listOf("onSourceChosen", "launch"), events)
        assertTrue(signatures.imports.isEmpty())
    }

    @Test
    fun aSwappedCallbackIsTheOneCalledWhileTheSessionStaysTheSame() {
        setSession(PickerRegistry { ActivityNotFoundException("synthetic: no picker") })
        val before = sessions.size

        composeRule.runOnIdle { onNoImagePicker = { events += "newOnNoImagePicker" } }
        composeRule.waitForIdle()
        clickPhoto()

        // The swap recomposed the binding, but state and locale were equal, so the session object
        // was kept: only reading the callback at click time reaches the new one.
        assertTrue("The swap must recompose the session binding", sessions.size > before)
        assertTrue(sessions.all { it === sessions.first() })
        assertEquals(listOf("onSourceChosen", "launch", "newOnNoImagePicker"), events)
        assertTrue(signatures.imports.isEmpty())
    }

    private fun setSession(registry: PickerRegistry) {
        registry.events = events
        val owner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry: ActivityResultRegistry = registry
        }
        val viewModel = fakeSignDocumentViewModel(signatures)
        composeRule.setContent {
            ScannerAppTheme {
                CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                    val callback = onNoImagePicker
                    val session = rememberSignDocumentSession(
                        viewModel = viewModel,
                        onDrawSignature = { events += "onDrawSignature" },
                        onNoImagePicker = callback
                    )
                    SideEffect { sessions += session }
                    SignatureSourceSheetContent(session = session, onSourceChosen = { events += "onSourceChosen" })
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun clickPhoto() {
        val label = composeRule.activity.getString(R.string.pick_signature)
        composeRule.onNode(hasText(label) and hasClickAction()).performClick()
        composeRule.waitForIdle()
    }

    /** Logs each picker start into [events]; [failure] decides whether the start throws. */
    private class PickerRegistry(private val failure: () -> Throwable?) : ActivityResultRegistry() {
        lateinit var events: MutableList<String>

        override fun <I, O> onLaunch(
            requestCode: Int,
            contract: ActivityResultContract<I, O>,
            input: I,
            options: ActivityOptionsCompat?
        ) {
            events += "launch"
            assertEquals("image/*", input)
            failure()?.let { throw it }
        }
    }
}
