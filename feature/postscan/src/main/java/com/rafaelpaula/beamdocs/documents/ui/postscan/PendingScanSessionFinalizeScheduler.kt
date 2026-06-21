package com.rafaelpaula.beamdocs.documents.ui.postscan

interface PendingScanSessionFinalizeScheduler {
    fun enqueue(sessionId: String)
    fun cancel(sessionId: String)

    companion object {
        const val INPUT_SESSION_ID = "session_id"
        fun uniqueWorkName(sessionId: String): String = "finalize_pending_scan_session_$sessionId"
    }
}
