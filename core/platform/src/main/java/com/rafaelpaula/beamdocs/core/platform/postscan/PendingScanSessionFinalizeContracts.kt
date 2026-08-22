package com.rafaelpaula.beamdocs.core.platform.postscan

interface PendingScanSessionFinalizeScheduler {
    fun enqueue(sessionId: String)
    fun cancel(sessionId: String)

    companion object {
        const val INPUT_SESSION_ID = "session_id"
        fun uniqueWorkName(sessionId: String): String = "finalize_pending_scan_session_$sessionId"
    }
}

interface PendingScanSessionFinalizeWorkMonitor {
    suspend fun getState(sessionId: String): PendingScanSessionFinalizeWorkState
}

enum class PendingScanSessionFinalizeWorkState {
    Enqueued,
    Running,
    Blocked,
    Succeeded,
    Failed,
    Cancelled,
    Missing
}

fun PendingScanSessionFinalizeWorkState.isActive(): Boolean =
    this == PendingScanSessionFinalizeWorkState.Enqueued ||
        this == PendingScanSessionFinalizeWorkState.Running ||
        this == PendingScanSessionFinalizeWorkState.Blocked
