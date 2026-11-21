package com.rafaelpaula.beamdocs.documents.domain.ocr

/**
 * Represents the status of the OCR (Optical Character Recognition) process.
 */
enum class OcrStatus {
    NONE,       // No OCR attempted yet
    PENDING,    // Scheduled for processing
    PROCESSING, // Currently being processed
    DONE,       // Successfully extracted text
    NO_TEXT,    // Processing finished, but no readable text was found
    FAILED      // Processing failed
}
