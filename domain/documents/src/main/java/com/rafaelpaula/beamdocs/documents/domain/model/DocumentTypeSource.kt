package com.rafaelpaula.beamdocs.documents.domain.model

/**
 * Who chose a document's `analysisType` and `category` (maintainability plan, BK0a; schema 35).
 *
 * [USER] is written only by the manual type change in Detail and by a restore of an archive that
 * carries the manual type (BK2a). The OCR writes check it inside their own `UPDATE`, so a manual
 * type survives an OCR that started before the change and finishes after it. Every row that existed
 * before schema 35 is [AUTO]: schema 34 could not tell a manual type from an analysis result (DQ10,
 * unknown provenance = `AUTO`).
 *
 * Domain since BK2a: the `.bdbak` export reads it to decide whether the type travels in the archive.
 */
enum class DocumentTypeSource {
    AUTO,
    USER
}
