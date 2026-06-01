package com.rafaelpaula.beamdocs.documents.domain.intelligence

import javax.inject.Inject

/**
 * Default classifier until a bundled TFLite/LiteRT model is available.
 */
class NoOpDocumentTypeModelClassifier @Inject constructor() : DocumentTypeModelClassifier {
    override val runtimeAvailable: Boolean = false

    override fun classify(
        text: OcrDocumentText,
        candidateSet: DocumentCandidateSet
    ): ModelUnderstandingSignal? = null
}
