package com.rafaelpaula.beamdocs.documents.domain.usecase

interface DocumentThumbnailRepairer {
    /** Returns how many documents got a new thumbnail. */
    suspend fun repairAll(): Int
}
