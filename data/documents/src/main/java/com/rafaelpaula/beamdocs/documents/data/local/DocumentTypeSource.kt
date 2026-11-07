package com.rafaelpaula.beamdocs.documents.data.local

/**
 * Who chose a document's `analysisType` and `category` (maintainability plan, BK0a; schema 35).
 *
 * [USER] is written only by the manual type change in Detail. The OCR writes check it inside their
 * own `UPDATE`, so a manual type survives an OCR that started before the change and finishes after
 * it. Every row that existed before schema 35 is [AUTO]: schema 34 could not tell a manual type
 * from an analysis result (DQ10, unknown provenance = `AUTO`).
 *
 * Data layer only until the archive carries it (BK2).
 */
enum class DocumentTypeSource {
    AUTO,
    USER
}
