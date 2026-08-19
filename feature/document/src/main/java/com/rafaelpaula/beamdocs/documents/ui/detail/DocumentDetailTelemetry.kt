package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.core.analytics.AnalyticsTracker
import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import javax.inject.Inject

/**
 * Analytics and non-fatal reporting of the document detail workspace.
 *
 * Holds the per-workspace [DocumentWorkspaceTelemetry] as well, so the route keeps reaching a
 * single instance through the ViewModel. This class is unscoped, so each ViewModel gets its own
 * instance and the open-timing state is not shared between two opened documents.
 *
 * User-facing messages are not decided here: the caller sends the error event, this only records
 * that something failed.
 */
class DocumentDetailTelemetry @Inject constructor(
    private val analytics: AnalyticsTracker,
    private val errorTracker: ErrorTracker,
    privacyLogger: PrivacyLogger
) {

    internal val workspace = DocumentWorkspaceTelemetry(privacyLogger)

    fun onShareClicked(flowId: String) = analytics.trackShareClicked(flowId, "detail")

    fun onShareCompleted(flowId: String) = analytics.trackShareCompleted(flowId)

    fun onShareFailed(flowId: String, errorType: String) {
        analytics.trackShareFailed(flowId, errorType)
        errorTracker.logNonFatalReason("share_failed")
    }

    fun onOpenFailed() = errorTracker.logNonFatalReason("open_pdf_failed")

    fun onPrintFailed() = errorTracker.logNonFatalReason("print_pdf_failed")
}
