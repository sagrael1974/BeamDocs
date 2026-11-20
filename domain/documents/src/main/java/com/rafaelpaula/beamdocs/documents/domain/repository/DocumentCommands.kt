package com.rafaelpaula.beamdocs.documents.domain.repository

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource

/** Edits of an existing document's own fields: name, folder, flags, Smart metadata and type. */
interface DocumentCommands {
    /** A manual rename: stores [DocumentNameSource.USER]. */
    suspend fun renameDocument(id: Long, newName: String)
    suspend fun renameDocumentWithNameSource(id: Long, newName: String, nameSource: DocumentNameSource)
    suspend fun moveDocumentsToFolder(ids: List<Long>, folderId: Long?)
    suspend fun updateRequiresSignature(id: Long, requiresSignature: Boolean)
    suspend fun updateFavorite(id: Long, isFavorite: Boolean)
    suspend fun updateSmartMetadata(id: Long, category: String?, suggestedName: String?)
    /**
     * The manual type change in Detail: the type, its category and the manual marker, which the OCR
     * and Smart writes keep. Nothing else of the document is written.
     */
    suspend fun updateManualDocumentType(id: Long, documentType: DocumentType)
}
