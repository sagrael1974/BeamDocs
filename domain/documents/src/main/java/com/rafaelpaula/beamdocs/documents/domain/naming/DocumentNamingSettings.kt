package com.rafaelpaula.beamdocs.documents.domain.naming

import kotlinx.coroutines.flow.Flow

/**
 * The user's naming-mode preference. Owned by the naming domain so that OCR analysis and the
 * Settings screen read and write it without depending on the wider settings contract.
 */
interface DocumentNamingSettings {
    val documentNamingModeFlow: Flow<DocumentNamingMode>

    suspend fun setDocumentNamingMode(mode: DocumentNamingMode)
}
