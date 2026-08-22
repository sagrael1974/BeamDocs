package com.rafaelpaula.beamdocs.documents.domain.ocr

interface OcrScheduler {
    fun enqueue(documentId: Long)
    fun cancel(documentId: Long)
}
