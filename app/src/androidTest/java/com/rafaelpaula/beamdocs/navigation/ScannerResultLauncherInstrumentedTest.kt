package com.rafaelpaula.beamdocs.navigation

import android.app.Activity
import android.app.PendingIntent
import android.content.Intent
import android.content.IntentSender
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.result.ActivityResult
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.app.ActivityOptionsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerClient
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerOptionsFactory
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerResult
import com.rafaelpaula.beamdocs.scanner.scannerapi.isIntentSenderStartFailure
import java.util.concurrent.CopyOnWriteArrayList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The scanner result launcher and the App Lock marker (I3s). A scanner start whose
 * `startIntentSenderForResult` throws makes AndroidX post a cancelled result that carries the
 * exception: that result, and only that shape, must disarm the marker before the ordinary
 * result handling runs, and the scanner client reads it as a failed scan, not a cancellation
 * (classifier owned by `:core:scanner`). The failed start runs through the real activity registry; the
 * classifier negatives use a scripted registry that returns a chosen result.
 */
@RunWith(AndroidJUnit4::class)
class ScannerResultLauncherInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val calls = CopyOnWriteArrayList<String>()

    private val scannerClient = ScannerClient(ScannerOptionsFactory())

    // AC2: production path, real registry, a start that fails after launch returned; the
    // scanner client reads that result as a failed scan, not a cancellation

    @Test
    fun failedScannerStartArmsAfterLaunchThenDisarmsOnceBeforeTheResult() {
        lateinit var launcher: ManagedActivityResultLauncher<IntentSenderRequest, ActivityResult>
        val parsed = CopyOnWriteArrayList<ScannerResult>()
        composeRule.setContent {
            launcher = rememberScannerResultLauncher(
                onNotStarted = { calls += NOT_STARTED },
                onResult = {
                    calls += resultEntry(it)
                    parsed += scannerClient.parseResult(it.resultCode, it.data)
                }
            )
        }
        composeRule.waitForIdle()
        val request = cancelledRequest()

        composeRule.runOnUiThread {
            launchScannerTrusted(
                launch = {
                    calls += LAUNCH
                    launcher.launch(request)
                },
                onLaunched = { calls += ARM }
            )
        }
        composeRule.waitUntil(TIMEOUT_MS) { calls.any { it.startsWith(RESULT) } }
        composeRule.waitForIdle()

        assertEquals(
            listOf(LAUNCH, ARM, NOT_STARTED, "$RESULT${Activity.RESULT_CANCELED}"),
            calls.toList()
        )
        assertEquals(listOf<ScannerResult>(ScannerResult.ScanFailed), parsed.toList())
    }

    // AC3: classifier negatives, the result handler still runs once each

    @Test
    fun resultsWithoutTheSendFailureShapeDoNotDisarm() {
        val registry = ScriptedRegistry()
        val launcher = hostWithRegistry(registry, onNotStarted = { calls += NOT_STARTED })
        val request = cancelledRequest()

        nonShapeResults().forEachIndexed { index, (code, data) ->
            calls.clear()
            registry.next = ActivityResult(code, data)
            composeRule.runOnUiThread { launcher.launch(request) }
            composeRule.waitForIdle()

            assertEquals("case $index", listOf("$RESULT$code"), calls.toList())
        }
    }

    // Send-failure classifier on real intents: only the full shape counts, and the scanner client
    // reads it as a failed scan; every other result still goes through the ML Kit decode

    @Test
    fun sendFailureClassifierAcceptsOnlyTheFullShape() {
        assertTrue(isIntentSenderStartFailure(Activity.RESULT_CANCELED, sendFailureIntent()))
        nonShapeResults().forEachIndexed { index, (code, data) ->
            assertFalse("case $index", isIntentSenderStartFailure(code, data))
        }
    }

    @Test
    fun parseResultReadsTheSendFailureAsScanFailedAndOtherCancelsAsCancelled() {
        assertSame(
            ScannerResult.ScanFailed,
            scannerClient.parseResult(Activity.RESULT_CANCELED, sendFailureIntent())
        )
        nonShapeResults()
            .filter { (code, _) -> code == Activity.RESULT_CANCELED }
            .forEachIndexed { index, (code, data) ->
                assertSame("case $index", ScannerResult.Cancelled, scannerClient.parseResult(code, data))
            }
    }

    @Test
    fun cancelledResultWhosePayloadFailsToDecodeIsScanFailed() {
        // Not the send-failure shape, so the decode runs; the ML Kit result extra holds a
        // parcelable of the wrong type, so the decode throws.
        val data = Intent().putExtra(MLKIT_RESULT_EXTRA, Intent(OTHER_ACTION))

        assertFalse(isIntentSenderStartFailure(Activity.RESULT_CANCELED, data))
        assertSame(ScannerResult.ScanFailed, scannerClient.parseResult(Activity.RESULT_CANCELED, data))
    }

    // AC3b: a throwing disarm still lets the result handler run once, and propagates

    @Test
    fun throwingDisarmStillRunsTheResultHandlerOnceAndPropagates() {
        val failure = IllegalStateException("synthetic disarm failure")
        val registry = ScriptedRegistry()
        val launcher = hostWithRegistry(registry, onNotStarted = {
            calls += NOT_STARTED
            throw failure
        })
        val request = cancelledRequest()
        registry.next = ActivityResult(Activity.RESULT_CANCELED, sendFailureIntent())
        var thrown: Throwable? = null

        composeRule.runOnUiThread {
            try {
                launcher.launch(request)
            } catch (caught: Throwable) {
                thrown = caught
            }
        }
        composeRule.waitForIdle()

        assertSame(failure, thrown)
        assertEquals(listOf(NOT_STARTED, "$RESULT${Activity.RESULT_CANCELED}"), calls.toList())
    }

    private fun hostWithRegistry(
        registry: ActivityResultRegistry,
        onNotStarted: () -> Unit
    ): ManagedActivityResultLauncher<IntentSenderRequest, ActivityResult> {
        lateinit var launcher: ManagedActivityResultLauncher<IntentSenderRequest, ActivityResult>
        val owner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry: ActivityResultRegistry = registry
        }
        composeRule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                launcher = rememberScannerResultLauncher(
                    onNotStarted = onNotStarted,
                    onResult = { calls += resultEntry(it) }
                )
            }
        }
        composeRule.waitForIdle()
        return launcher
    }

    /** A request for a cancelled [PendingIntent]: sending it throws [IntentSender.SendIntentException]. */
    private fun cancelledRequest(): IntentSenderRequest {
        val activity = composeRule.activity
        val pendingIntent = PendingIntent.getActivity(
            activity,
            REQUEST_CODE,
            Intent(activity, ComponentActivity::class.java).setAction(SYNTHETIC_ACTION),
            PendingIntent.FLAG_IMMUTABLE
        )
        pendingIntent.cancel()
        return IntentSenderRequest.Builder(pendingIntent).build()
    }

    /** Results close to the send-failure shape but missing one part of it. */
    private fun nonShapeResults(): List<Pair<Int, Intent?>> = listOf(
        Activity.RESULT_CANCELED to null,
        Activity.RESULT_CANCELED to Intent(StartIntentSenderForResult.ACTION_INTENT_SENDER_REQUEST),
        Activity.RESULT_CANCELED to Intent(OTHER_ACTION).withSendFailureExtra(),
        Activity.RESULT_CANCELED to Intent().withSendFailureExtra(),
        Activity.RESULT_OK to sendFailureIntent()
    )

    private fun sendFailureIntent(): Intent =
        Intent(StartIntentSenderForResult.ACTION_INTENT_SENDER_REQUEST).withSendFailureExtra()

    private fun Intent.withSendFailureExtra(): Intent = putExtra(
        StartIntentSenderForResult.EXTRA_SEND_INTENT_EXCEPTION,
        IntentSender.SendIntentException("synthetic send failure")
    )

    private fun resultEntry(result: ActivityResult) = "$RESULT${result.resultCode}"

    /** Answers every launch with [next], synchronously, without starting anything. */
    private class ScriptedRegistry : ActivityResultRegistry() {
        var next: ActivityResult? = null

        override fun <I, O> onLaunch(
            requestCode: Int,
            contract: ActivityResultContract<I, O>,
            input: I,
            options: ActivityOptionsCompat?
        ) {
            val result = checkNotNull(next)
            dispatchResult(requestCode, result.resultCode, result.data)
        }
    }

    private companion object {
        const val LAUNCH = "launch"
        const val ARM = "arm"
        const val NOT_STARTED = "notStarted"
        const val RESULT = "result:"
        const val OTHER_ACTION = "com.rafaelpaula.beamdocs.test.OTHER"

        /** The extra `GmsDocumentScanningResult.fromActivityResultIntent` reads (16.0.0-beta1). */
        const val MLKIT_RESULT_EXTRA = "extra_scanning_result"
        const val SYNTHETIC_ACTION = "com.rafaelpaula.beamdocs.test.SCANNER_START"
        const val REQUEST_CODE = 4021
        const val TIMEOUT_MS = 5_000L
    }
}
