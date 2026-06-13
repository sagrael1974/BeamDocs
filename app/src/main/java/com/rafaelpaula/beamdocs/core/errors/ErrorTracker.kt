package com.rafaelpaula.beamdocs.core.errors

import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ErrorTracker @Inject constructor() {
    /** Record a local-only non-fatal signal without external crash telemetry. */
    fun logNonFatal(throwable: Throwable, context: String? = null) {
        if (context == null) {
            Timber.w("NonFatal recorded locally")
        } else {
            Timber.w("NonFatal recorded locally context=%s", context)
        }
    }

    /** Kept as a local no-op so callers do not imply a remote diagnostics SDK. */
    fun setKey(key: String, value: String) {
        Unit
    }
}
