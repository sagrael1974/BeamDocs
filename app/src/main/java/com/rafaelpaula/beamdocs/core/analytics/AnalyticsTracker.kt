package com.rafaelpaula.beamdocs.core.analytics

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AnalyticsTracker @Inject constructor() {
    fun trackScanStarted(flowId: String) = Unit
    fun trackScanCancelled(flowId: String) = Unit
    fun trackScanCompleted(flowId: String) = Unit
    fun trackPdfSaveStarted(flowId: String) = Unit
    fun trackPdfSaved(flowId: String, pageCount: Int) = Unit
    fun trackPdfSaveFailed(flowId: String, errorType: String) = Unit
    fun trackShareClicked(flowId: String, sourceScreen: String) = Unit
    fun trackShareCompleted(flowId: String) = Unit
    fun trackShareFailed(flowId: String, errorType: String) = Unit
    fun trackPaywallShown(source: String) = Unit
    fun trackPaywallClicked(source: String) = Unit
    fun trackPaywallDismissed(source: String) = Unit
    fun trackUpsellShown(source: String) = Unit
    fun trackUpsellClicked(source: String) = Unit
    fun trackSelectionStarted(count: Int) = Unit
    fun trackSelectionCleared(count: Int) = Unit
    fun trackBulkMoveOpened(count: Int) = Unit
    fun trackBulkMoveCompleted(count: Int, targetType: String) = Unit
    fun trackSingleMoveOpened() = Unit
    fun trackSingleMoveCompleted(targetType: String) = Unit
}
