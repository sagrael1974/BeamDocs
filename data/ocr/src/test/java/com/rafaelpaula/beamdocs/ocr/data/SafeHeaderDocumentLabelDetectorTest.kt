package com.rafaelpaula.beamdocs.ocr.data

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SafeHeaderDocumentLabelDetectorTest {

    @Test
    fun `detects Polish medical referral header as safe title label`() {
        val label = SafeHeaderDocumentLabelDetector.detect(
            rawHeaderText = """
                eskierowanie
                Skierowanie do pracowni diagnostycznej: tk kosci skroniowych HR
                Pracownia tomografii komputerowej
                Kod dostepu 4824
                Pacjent JAN KOWALSKI
            """.trimIndent(),
            documentType = DocumentType.MEDICAL
        )

        assertEquals("Skierowanie", label?.label)
    }

    @Test
    fun `ignores negative referral mentions from medical body text`() {
        val label = SafeHeaderDocumentLabelDetector.detect(
            rawHeaderText = """
                PANDA MED
                Karta wizyty
                Pacjent JAN KOWALSKI
                Skierowanie: brak
            """.trimIndent(),
            documentType = DocumentType.MEDICAL
        )

        assertNull(label)
    }

    @Test
    fun `detects English referral header as safe title label`() {
        val label = SafeHeaderDocumentLabelDetector.detect(
            rawHeaderText = """
                Medical referral
                Diagnostic imaging department
            """.trimIndent(),
            documentType = DocumentType.MEDICAL
        )

        assertEquals("Referral", label?.label)
    }
}
