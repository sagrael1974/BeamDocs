package com.rafaelpaula.beamdocs.signatures.domain.model

sealed interface SignedPdfOutcome {
    data class Success(val result: SignedPdfResult) : SignedPdfOutcome
    data object SignatureMissing : SignedPdfOutcome
    data object InvalidPlacement : SignedPdfOutcome
    data object TooLarge : SignedPdfOutcome
    data object TooManyPages : SignedPdfOutcome
    data object UnreadablePdf : SignedPdfOutcome
}

data class SignedPdfResult(
    val fileName: String,
    val filePath: String,
    val pageCount: Int
)
