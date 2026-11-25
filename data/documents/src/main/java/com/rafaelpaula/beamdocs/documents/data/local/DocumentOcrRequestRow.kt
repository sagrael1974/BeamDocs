package com.rafaelpaula.beamdocs.documents.data.local

import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus

/** The two `documents` columns `DocumentsDao.getOcrRequestRow` reads. */
data class DocumentOcrRequestRow(
    val ocrStatus: OcrStatus,
    val extractedText: String?
)
