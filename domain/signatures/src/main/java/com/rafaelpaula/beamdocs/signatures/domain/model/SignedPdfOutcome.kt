package com.rafaelpaula.beamdocs.signatures.domain.model

sealed interface SignedPdfOutcome {
    data object SignatureMissing : SignedPdfOutcome
    data object InvalidPlacement : SignedPdfOutcome
    data object TooLarge : SignedPdfOutcome
    data object TooManyPages : SignedPdfOutcome
    data object UnreadablePdf : SignedPdfOutcome
    data object DocumentMissing : SignedPdfOutcome
    data object SaveFailed : SignedPdfOutcome
}
