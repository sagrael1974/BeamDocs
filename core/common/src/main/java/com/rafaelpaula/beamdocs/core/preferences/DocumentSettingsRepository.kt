package com.rafaelpaula.beamdocs.core.preferences

import kotlinx.coroutines.flow.Flow

interface DocumentSettingsRepository {
    val scanCountFlow: Flow<Int>

    suspend fun incrementScanCount()

    /**
     * Smart suggestion decisions the user made for one document. Keys are
     * opaque fingerprint storage keys (no document content in plain text);
     * the document id is only the storage scope and never part of the key.
     */
    suspend fun getIgnoredSmartSuggestionKeys(documentId: Long): Set<String>

    suspend fun getAcceptedSmartSuggestionKeys(documentId: Long): Set<String>

    suspend fun recordSmartSuggestionIgnored(documentId: Long, fingerprintKey: String)

    suspend fun recordSmartSuggestionAccepted(documentId: Long, fingerprintKey: String)
}
