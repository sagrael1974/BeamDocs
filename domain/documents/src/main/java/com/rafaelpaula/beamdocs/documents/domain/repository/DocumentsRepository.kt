package com.rafaelpaula.beamdocs.documents.domain.repository

/**
 * Transitional union of the document roles while consumers move to them (B1). It does not include
 * [DocumentDeletion]: deleting goes through `DeleteDocumentUseCase` only.
 */
interface DocumentsRepository :
    DocumentQueries,
    DocumentCommands,
    DocumentCreation,
    PendingDocuments,
    DocumentOcrState,
    DocumentMaintenance
