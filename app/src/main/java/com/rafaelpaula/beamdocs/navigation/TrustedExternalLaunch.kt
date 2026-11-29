package com.rafaelpaula.beamdocs.navigation

import android.app.Activity
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult

/**
 * The single owner of the rule "arm the App Lock trusted-external marker only after a confirmed
 * synchronous start" (I3), and of its scanner form (I3s): [launchScannerTrusted] arms after the
 * scanner launch returned, and [disarmIfTrustedStartFailed] disarms when the launch returned but
 * the scanner never started.
 *
 * The marker makes the next background skip the lock and the readable-cache clearing, because
 * the app is expected to come straight back from the external screen. A start that did not
 * happen must therefore leave it unarmed, or the next real background would leave the app open
 * and its readable caches in place.
 *
 * [start] performs the launch and reports whether it actually started something. [onStarted]
 * (the marker) runs exactly once, after [start] returned true; when [start] returns false or
 * throws, it does not run, and the exception propagates as the same instance. Building the
 * intent, any fallback between intents and the handling of a failure stay with the caller.
 *
 * Returns what [start] returned.
 */
internal fun startTrustedExternal(
    start: () -> Boolean,
    onStarted: () -> Unit
): Boolean {
    val started = start()
    if (started) onStarted()
    return started
}

/**
 * The App Lock marker callbacks of the shell: [onStarted] arms the marker after a confirmed
 * start; [onNotStarted] disarms it when the scanner start failed after its launch returned.
 * Only the scanner result calls [onNotStarted].
 */
internal class TrustedExternalCallbacks(
    val onStarted: () -> Unit,
    val onNotStarted: () -> Unit
)

/**
 * Launches the external scanner and arms the marker ([onLaunched]) once, after [launch]
 * returned. A [launch] that throws arms nothing and the same exception propagates.
 */
internal fun launchScannerTrusted(launch: () -> Unit, onLaunched: () -> Unit) {
    startTrustedExternal(start = { launch(); true }, onStarted = onLaunched)
}

/**
 * Calls [onNotStarted] exactly once when the scanner result is the AndroidX send-failure shape:
 * the launch returned, but `startIntentSenderForResult` threw and the registry posted a
 * cancelled result carrying the exception. Any other result, including an ordinary
 * cancellation, calls nothing. Reads only the result code, the action and the presence of the
 * extra; the intent and the exception are not logged, stored or forwarded.
 */
internal fun disarmIfTrustedStartFailed(resultCode: Int, data: Intent?, onNotStarted: () -> Unit) {
    if (
        resultCode == Activity.RESULT_CANCELED &&
        data?.action == StartIntentSenderForResult.ACTION_INTENT_SENDER_REQUEST &&
        data.hasExtra(StartIntentSenderForResult.EXTRA_SEND_INTENT_EXCEPTION)
    ) {
        onNotStarted()
    }
}
