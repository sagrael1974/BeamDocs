package com.rafaelpaula.beamdocs.documents.ui.postscan

import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionFinalizeScheduler
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionFinalizeWorkMonitor
import com.rafaelpaula.beamdocs.core.platform.postscan.isActive
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSession
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionRepository
import com.rafaelpaula.beamdocs.documents.domain.usecase.FinalizedPendingScanDocumentVerifier
import dagger.hilt.android.scopes.ViewModelScoped
import java.time.Clock
import javax.inject.Inject

/** Why finalization is being started. The three differ in their guard and their status write. */
enum class PostScanFinalizationTrigger {
    /** The first look at a session that is ready for review. */
    FIRST_ENTRY,

    /** Coming back to a session whose finalization work is no longer running. */
    RECOVERY,

    /** The user pressed retry after a failure. */
    MANUAL_RETRY
}

/**
 * Everything that decides *when* a pending scan finalizes, and in what order.
 *
 * It is one class because the ordering has to hold on all three paths, and three copies of an
 * ordering are three chances to get it wrong. [enqueue] is the only call site of the scheduler:
 * release the staging file, write the status, then enqueue - so background work never finds a
 * FINALIZING session with a preview still holding a descriptor on the file it is about to promote.
 *
 * The *guards* stay per path on purpose. They mean different things: a session may only be
 * enqueued once per visit, a recovery may only start once, and a manual retry must stay possible
 * after every failure. `ExistingWorkPolicy.KEEP` in the scheduler is the outer de-duplication.
 */
@ViewModelScoped
class PostScanSessionFinalization @Inject constructor(
    private val sessions: PendingScanSessionRepository,
    private val scheduler: PendingScanSessionFinalizeScheduler,
    private val workMonitor: PendingScanSessionFinalizeWorkMonitor,
    private val finalizedDocumentVerifier: FinalizedPendingScanDocumentVerifier,
    private val clock: Clock
) {
    private val enqueuedSessions = mutableSetOf<String>()
    private val recoveryStartedSessions = mutableSetOf<String>()

    /**
     * The seam. [releaseStagedSource] runs before the status write and before the enqueue, and it
     * is expected to have closed whatever was reading staging by the time it returns.
     */
    suspend fun enqueue(
        sessionId: String,
        trigger: PostScanFinalizationTrigger,
        releaseStagedSource: suspend () -> Unit
    ) {
        when (trigger) {
            PostScanFinalizationTrigger.FIRST_ENTRY -> if (!enqueuedSessions.add(sessionId)) return
            PostScanFinalizationTrigger.RECOVERY,
            // Never gated by the first-entry guard: a retry after a failure is the one path that
            // has to be able to enqueue the same session again.
            PostScanFinalizationTrigger.MANUAL_RETRY -> recoveryStartedSessions += sessionId
        }
        releaseStagedSource()
        when (trigger) {
            PostScanFinalizationTrigger.FIRST_ENTRY -> Unit
            PostScanFinalizationTrigger.RECOVERY -> sessions.updateStatus(
                sessionId = sessionId,
                status = PendingScanSessionStatus.FINALIZING,
                errorCode = RECOVERY_RETRY_ENQUEUED,
                updatedAt = clock.millis()
            )
            PostScanFinalizationTrigger.MANUAL_RETRY -> sessions.updateStatus(
                sessionId = sessionId,
                status = PendingScanSessionStatus.FINALIZING,
                errorCode = null,
                updatedAt = clock.millis()
            )
        }
        scheduler.enqueue(sessionId)
    }

    /**
     * What a session really is when the review is entered again, as opposed to what its row says.
     *
     * A row can outlive the work that was supposed to finish it - the process was killed, the work
     * was cancelled - and the status alone cannot tell that apart from work still in flight.
     *
     * Null when the session names a document whose row is gone. Such a session can never finalize
     * again - the worker skips a session that already names a document - so it reads as gone: no
     * retry is offered and no status is written. Retention cleanup releases it.
     */
    suspend fun recoverForReviewEntry(
        session: PendingScanSession,
        releaseStagedSource: suspend () -> Unit
    ): PendingScanSession? {
        val documentId = session.documentId
        if (documentId != null) {
            return if (finalizedDocumentVerifier.exists(documentId)) {
                session.copy(status = PendingScanSessionStatus.FINALIZED, errorCode = null)
            } else {
                null
            }
        }

        if (session.status == PendingScanSessionStatus.READY_FOR_REVIEW) return session
        if (session.status == PendingScanSessionStatus.FINALIZE_FAILED) return session

        if (workMonitor.getState(session.sessionId).isActive()) {
            return session.copy(status = PendingScanSessionStatus.FINALIZING)
        }
        if (
            session.status == PendingScanSessionStatus.FINALIZING &&
            session.sessionId in recoveryStartedSessions
        ) {
            return session.copy(status = PendingScanSessionStatus.FINALIZING)
        }

        return when {
            session.errorCode == RECOVERY_RETRY_ENQUEUED &&
                session.sessionId in recoveryStartedSessions ->
                session.copy(status = PendingScanSessionStatus.FINALIZING)
            session.errorCode == RECOVERY_RETRY_ENQUEUED ->
                markFinalizeFailed(session, RECOVERY_RETRY_MISSING)
            else -> {
                enqueue(
                    sessionId = session.sessionId,
                    trigger = PostScanFinalizationTrigger.RECOVERY,
                    releaseStagedSource = releaseStagedSource
                )
                session.copy(
                    status = PendingScanSessionStatus.FINALIZING,
                    errorCode = RECOVERY_RETRY_ENQUEUED
                )
            }
        }
    }

    private suspend fun markFinalizeFailed(
        session: PendingScanSession,
        reason: String
    ): PendingScanSession {
        sessions.updateStatus(
            sessionId = session.sessionId,
            status = PendingScanSessionStatus.FINALIZE_FAILED,
            errorCode = reason,
            updatedAt = clock.millis()
        )
        return session.copy(status = PendingScanSessionStatus.FINALIZE_FAILED, errorCode = reason)
    }

    internal companion object {
        const val RECOVERY_RETRY_ENQUEUED = "recovery_retry_enqueued"
        const val RECOVERY_RETRY_MISSING = "recovery_retry_missing"
    }
}
