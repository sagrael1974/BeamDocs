package com.rafaelpaula.beamdocs.navigation

/**
 * The single owner of the rule "arm the App Lock trusted-external marker only after a confirmed
 * synchronous start". The scanner launch (`ScanFlowEffects`) still arms on its own and is an
 * open follow-up.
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
