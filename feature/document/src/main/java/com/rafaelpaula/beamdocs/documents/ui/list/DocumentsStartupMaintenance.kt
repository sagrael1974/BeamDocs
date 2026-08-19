package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionRepository
import com.rafaelpaula.beamdocs.documents.domain.usecase.DocumentThumbnailRepairScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * The background work the documents list starts once, after it is on screen.
 *
 * Both steps are deferred by [STARTUP_MAINTENANCE_DELAY_MS] so neither competes with the first
 * frame. Only drafts that were never saved are removed, and only after they have been abandoned
 * for [PENDING_DRAFT_CLEANUP_AGE_MS]; a saved document is never touched here.
 *
 * **Dispatcher.** The repositories own their IO; [schedule] only needs the scope to live for.
 */
class DocumentsStartupMaintenance @Inject constructor(
    private val repository: DocumentsRepository,
    private val pendingScanSessionRepository: PendingScanSessionRepository,
    private val ocrScheduler: OcrScheduler,
    private val thumbnailRepairScheduler: DocumentThumbnailRepairScheduler,
    private val privacyLogger: PrivacyLogger,
    private val errorTracker: ErrorTracker
) {

    fun schedule(scope: CoroutineScope) {
        scope.launch {
            delay(STARTUP_MAINTENANCE_DELAY_MS)
            cleanupStalePendingDrafts()
            enqueueThumbnailRepair()
        }
    }

    private suspend fun cleanupStalePendingDrafts() {
        val startedAt = System.currentTimeMillis()
        try {
            val cutoffMillis = System.currentTimeMillis() - PENDING_DRAFT_CLEANUP_AGE_MS
            val deletedIds = repository.cleanupPendingDocumentsOlderThan(cutoffMillis)
            val sessionCleanupResult = pendingScanSessionRepository.cleanupExpiredSessions()
            deletedIds.forEach(ocrScheduler::cancel)
            if (deletedIds.isNotEmpty()) {
                privacyLogger.debug(
                    SafeErrorCode.of("stale_pending_drafts_cleaned"),
                    PrivacyMetadata.of("count" to PrivacySafeString.count(deletedIds.size))
                )
            }
            if (sessionCleanupResult.deletedSessionCount > 0) {
                privacyLogger.debug(
                    SafeErrorCode.of("stale_pending_sessions_cleaned"),
                    PrivacyMetadata.of("count" to PrivacySafeString.count(sessionCleanupResult.deletedSessionCount))
                )
            }
            logCleanupPendingDraftsTiming(startedAt, status = "ready", deletedCount = deletedIds.size)
        } catch (e: Exception) {
            errorTracker.logNonFatal(e, "cleanup_pending_drafts_failed")
            logCleanupPendingDraftsTiming(startedAt, status = "failed", deletedCount = 0)
        }
    }

    private fun enqueueThumbnailRepair() {
        val startedAt = System.currentTimeMillis()
        try {
            thumbnailRepairScheduler.enqueue()
            privacyLogger.debug(
                SafeErrorCode.of("thumbnail_repair_enqueue_timing"),
                PrivacyMetadata.of(
                    "durationMs" to PrivacySafeString.count(System.currentTimeMillis() - startedAt),
                    "status" to PrivacySafeString.safe("enqueued")
                )
            )
        } catch (e: Exception) {
            errorTracker.logNonFatal(e, "enqueue_thumbnail_repair_failed")
            privacyLogger.warn(
                SafeErrorCode.of("thumbnail_repair_enqueue_timing"),
                PrivacyMetadata.of(
                    "durationMs" to PrivacySafeString.count(System.currentTimeMillis() - startedAt),
                    "status" to PrivacySafeString.safe("failed")
                )
            )
        }
    }

    private fun logCleanupPendingDraftsTiming(
        startedAt: Long,
        status: String,
        deletedCount: Int
    ) {
        privacyLogger.debug(
            SafeErrorCode.of("pending_drafts_cleanup_timing"),
            PrivacyMetadata.of(
                "durationMs" to PrivacySafeString.count(System.currentTimeMillis() - startedAt),
                "status" to PrivacySafeString.safe(status),
                "deletedCount" to PrivacySafeString.count(deletedCount)
            )
        )
    }
}

private const val PENDING_DRAFT_CLEANUP_AGE_MS = 24 * 60 * 60 * 1000L
private const val STARTUP_MAINTENANCE_DELAY_MS = 2_500L
