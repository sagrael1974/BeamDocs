package com.rafaelpaula.beamdocs.documents.domain.intelligence

/**
 * Optional local model boundary for Smart Recognition.
 *
 * Implementations must be offline-only. The model is a helper signal, not the
 * source of truth: V1 keeps rule output as final behavior while benchmarks
 * compare model suggestions in shadow mode.
 */
interface DocumentTypeModelClassifier {
    val runtimeAvailable: Boolean
        get() = false

    fun classify(
        text: OcrDocumentText,
        candidateSet: DocumentCandidateSet
    ): ModelUnderstandingSignal?
}
