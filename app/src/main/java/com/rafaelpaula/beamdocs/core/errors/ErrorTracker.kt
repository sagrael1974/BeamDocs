package com.rafaelpaula.beamdocs.core.errors

import com.google.firebase.crashlytics.FirebaseCrashlytics
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ErrorTracker @Inject constructor() {

    private val crashlytics = FirebaseCrashlytics.getInstance()

    /** Log a non-fatal exception with optional context keys. */
    fun logNonFatal(throwable: Throwable, context: String? = null) {
        Timber.e(throwable, "NonFatal: $context")
        context?.let { crashlytics.setCustomKey("context", it) }
        crashlytics.recordException(throwable)
    }

    /** Set a custom key for additional crash context. */
    fun setKey(key: String, value: String) {
        crashlytics.setCustomKey(key, value)
    }
}
