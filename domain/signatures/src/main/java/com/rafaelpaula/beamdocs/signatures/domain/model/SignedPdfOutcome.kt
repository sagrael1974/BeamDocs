package com.rafaelpaula.beamdocs.signatures.domain.model

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem

sealed interface SignedPdfOutcome {
    data class Success(val result: SignedPdfResult) : SignedPdfOutcome
    data object SignatureMissing : SignedPdfOutcome
    data object InvalidPlacement : SignedPdfOutcome
    data object TooLarge : SignedPdfOutcome
    data object TooManyPages : SignedPdfOutcome
    data object UnreadablePdf : SignedPdfOutcome
    data object DocumentMissing : SignedPdfOutcome
    data object LimitReached : SignedPdfOutcome
    data object SaveFailed : SignedPdfOutcome
}

data class SignedPdfResult(
    val document: DocumentItem?
)
