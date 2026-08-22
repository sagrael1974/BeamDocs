package com.rafaelpaula.beamdocs.documents.ui.contract

import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrStatusUiExtensionsTest {
    @Test
    fun `document OCR badge is visible only for processing and error states`() {
        assertFalse(OcrStatus.NONE.shouldShowDocumentOcrBadge)
        assertTrue(OcrStatus.PENDING.shouldShowDocumentOcrBadge)
        assertTrue(OcrStatus.PROCESSING.shouldShowDocumentOcrBadge)
        assertFalse(OcrStatus.DONE.shouldShowDocumentOcrBadge)
        assertFalse(OcrStatus.NO_TEXT.shouldShowDocumentOcrBadge)
        assertTrue(OcrStatus.FAILED.shouldShowDocumentOcrBadge)
    }
}
