package com.rafaelpaula.beamdocs.documents.ui.postscan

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

internal fun PendingScanSessionFinalizeWorkState.isActive(): Boolean =
    this == PendingScanSessionFinalizeWorkState.Enqueued ||
        this == PendingScanSessionFinalizeWorkState.Running ||
        this == PendingScanSessionFinalizeWorkState.Blocked
