package com.rafaelpaula.beamdocs.core.analytics

import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.analytics.ktx.analytics
import com.google.firebase.ktx.Firebase
import com.rafaelpaula.beamdocs.core.common.Constants.Events
import com.rafaelpaula.beamdocs.core.common.Constants.Params
import com.rafaelpaula.beamdocs.core.preferences.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AnalyticsTracker @Inject constructor(
    private val settingsRepository: SettingsRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val analytics: FirebaseAnalytics = Firebase.analytics

    init {
        settingsRepository.analyticsEnabledFlow
            .onEach { enabled ->
                analytics.setAnalyticsCollectionEnabled(enabled)
            }
            .launchIn(scope)
    }

    fun trackScanStarted(flowId: String) =
        logEvent(Events.SCAN_STARTED, flowId = flowId)

    fun trackScanCancelled(flowId: String) =
        logEvent(Events.SCAN_CANCELLED, flowId = flowId)

    fun trackScanCompleted(flowId: String) =
        logEvent(Events.SCAN_COMPLETED, flowId = flowId)

    fun trackPdfSaveStarted(flowId: String) =
        logEvent(Events.PDF_SAVE_STARTED, flowId = flowId)

    fun trackPdfSaved(flowId: String, pageCount: Int) =
        logEvent(Events.PDF_SAVED, flowId = flowId) {
            putInt(Params.PAGE_COUNT, pageCount)
        }

    fun trackPdfSaveFailed(flowId: String, errorType: String) =
        logEvent(Events.PDF_SAVE_FAILED, flowId = flowId) {
            putString(Params.ERROR_TYPE, errorType)
        }

    fun trackShareClicked(flowId: String, sourceScreen: String) =
        logEvent(Events.SHARE_CLICKED, flowId = flowId) {
            putString(Params.SOURCE_SCREEN, sourceScreen)
        }

    fun trackShareCompleted(flowId: String) =
        logEvent(Events.SHARE_COMPLETED, flowId = flowId)

    fun trackShareFailed(flowId: String, errorType: String) =
        logEvent(Events.SHARE_FAILED, flowId = flowId) {
            putString(Params.ERROR_TYPE, errorType)
        }

    fun trackPaywallShown(source: String) =
        logEvent(Events.PAYWALL_SHOWN, flowId = "system") {
            putString(Params.PAYWALL_SOURCE, source)
        }

    fun trackPaywallClicked(source: String) =
        logEvent(Events.PAYWALL_CLICKED, flowId = "system") {
            putString(Params.PAYWALL_SOURCE, source)
        }

    fun trackPaywallDismissed(source: String) =
        logEvent(Events.PAYWALL_DISMISSED, flowId = "system") {
            putString(Params.PAYWALL_SOURCE, source)
        }

    fun trackUpsellShown(source: String) =
        logEvent(Events.UPSELL_SHOWN, flowId = "system") {
            putString(Params.PAYWALL_SOURCE, source)
        }

    fun trackUpsellClicked(source: String) =
        logEvent(Events.UPSELL_CLICKED, flowId = "system") {
            putString(Params.PAYWALL_SOURCE, source)
        }

    private fun logEvent(
        name: String,
        flowId: String,
        extras: (Bundle.() -> Unit)? = null
    ) {
        val bundle = Bundle().apply {
            putString(Params.FLOW_ID, flowId)
            extras?.invoke(this)
        }
        analytics.logEvent(name, bundle)
    }
}
