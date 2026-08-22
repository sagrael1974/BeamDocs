package com.rafaelpaula.beamdocs.documents.domain.intelligence

/**
 * Internal decision result for Smart Recognition.
 *
 * The public analyzer still returns [DocumentAnalysisResult]. This richer
 * result keeps the selected rule candidate and leaves a stable slot for a
 * future local model signal without letting the model control UI behavior.
 */
data class DocumentUnderstandingResult(
    val analysis: DocumentAnalysisResult,
    val recognition: SmartRecognitionResult,
    val selectedCandidate: DocumentCandidate,
    val candidates: List<DocumentCandidate>,
    val detectedEntities: List<OcrTextEntitySpan> = emptyList(),
    val structuralSegments: List<OcrTextStructuralSegment> = emptyList(),
    val modelSignal: ModelUnderstandingSignal? = null
)

data class ModelUnderstandingSignal(
    val suggestedType: DocumentType,
    val confidence: Float,
    val modelVersion: String,
    val inferenceLatencyMillis: Double? = null,
    val mode: ModelUnderstandingMode = ModelUnderstandingMode.SHADOW
)

enum class ModelUnderstandingMode {
    SHADOW
}
