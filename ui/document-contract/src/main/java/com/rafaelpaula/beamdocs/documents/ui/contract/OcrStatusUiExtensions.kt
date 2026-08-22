package com.rafaelpaula.beamdocs.documents.ui.contract

import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus

/** Done, or finished with a user-actionable OCR outcome (no text / failed). */
fun OcrStatus.isFinished(): Boolean = this == OcrStatus.DONE || needsRecovery

val OcrStatus.needsRecovery: Boolean
    get() = this == OcrStatus.NO_TEXT || this == OcrStatus.FAILED

val OcrStatus.shouldShowDocumentOcrBadge: Boolean
    get() = this == OcrStatus.PENDING ||
        this == OcrStatus.PROCESSING ||
        this == OcrStatus.FAILED
