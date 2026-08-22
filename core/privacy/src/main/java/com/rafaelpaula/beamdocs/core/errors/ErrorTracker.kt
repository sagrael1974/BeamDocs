package com.rafaelpaula.beamdocs.core.errors

import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ErrorTracker @Inject constructor(
    private val privacyLogger: PrivacyLogger
) {
    /** Record a local-only non-fatal signal without external crash telemetry. */
    fun logNonFatal(throwable: Throwable, context: String? = null) {
        privacyLogger.warn(SafeErrorCode.fromReasonCode(context))
    }

    /** Record a local-only non-fatal reason when no throwable detail is needed. */
    fun logNonFatalReason(context: String) {
        privacyLogger.warn(SafeErrorCode.fromReasonCode(context))
    }

    /** Kept as a local no-op so callers do not imply a remote diagnostics SDK. */
    fun setKey(key: String, value: String) {
        Unit
    }
}
