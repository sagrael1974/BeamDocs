package com.rafaelpaula.beamdocs.documents.domain.model

/**
 * Represents the status of the OCR (Optical Character Recognition) process.
 */
enum class OcrStatus {
    NONE,       // No OCR attempted yet
    PENDING,    // Scheduled for processing
    PROCESSING, // Currently being processed
    DONE,       // Successfully extracted text
    FAILED      // Processing failed
}
