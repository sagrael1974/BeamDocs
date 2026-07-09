package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand
import org.junit.Assert.assertEquals
import org.junit.Test

class DocumentListTitlePolicyTest {
    @Test
    fun `USER name is never replaced with suggested name`() {
        val title = resolveTitle(nameSource = DocumentNameSource.USER)

        assertEquals(DISPLAY_NAME, title)
    }

    @Test
    fun `SMART_APPLIED name is never replaced with suggested name`() {
        val title = resolveTitle(nameSource = DocumentNameSource.SMART_APPLIED)

        assertEquals(DISPLAY_NAME, title)
    }

    @Test
    fun `only GENERATED names can use safe suggested title`() {
        DocumentNameSource.entries
            .filterNot { it == DocumentNameSource.GENERATED }
            .forEach { source ->
                val title = resolveTitle(nameSource = source)

                assertEquals(DISPLAY_NAME, title)
            }
    }

    @Test
    fun `GENERATED name uses safe high confidence suggested name`() {
        val title = resolveTitle(nameSource = DocumentNameSource.GENERATED)

        assertEquals(SUGGESTED_NAME, title)
    }

    @Test
    fun `GENERATED title normalizes all caps OCR casing for list presentation`() {
        val title = resolveTitle(
            nameSource = DocumentNameSource.GENERATED,
            suggestedName = "TWOJA REZERWACJA ..."
        )

        assertEquals("Twoja rezerwacja ...", title)
    }

    @Test
    fun `GENERATED fallback title normalizes lowercase file-name casing for list presentation`() {
        val title = DocumentListTitlePolicy.resolveTitle(
            displayName = "sealf...olio-export",
            suggestedName = null,
            nameSource = DocumentNameSource.GENERATED,
            ocrStatus = OcrStatus.DONE,
            analysisConfidence = 0.7f,
            namingFinalPrivacyBand = PrivacySafetyBand.HIGH
        )

        assertEquals("Sealf...olio-export", title)
    }

    @Test
    fun `USER all caps name keeps user casing`() {
        val title = DocumentListTitlePolicy.resolveTitle(
            displayName = "TWOJA REZERWACJA",
            suggestedName = SUGGESTED_NAME,
            nameSource = DocumentNameSource.USER,
            ocrStatus = OcrStatus.DONE,
            analysisConfidence = 0.7f,
            namingFinalPrivacyBand = PrivacySafetyBand.HIGH
        )

        assertEquals("TWOJA REZERWACJA", title)
    }

    @Test
    fun `GENERATED name keeps display name when suggested name is missing blank or unchanged`() {
        listOf(null, "", "   ", DISPLAY_NAME).forEach { suggestedName ->
            val title = resolveTitle(
                nameSource = DocumentNameSource.GENERATED,
                suggestedName = suggestedName
            )

            assertEquals(DISPLAY_NAME, title)
        }
    }

    @Test
    fun `GENERATED name keeps display name when confidence is not detected`() {
        val title = resolveTitle(
            nameSource = DocumentNameSource.GENERATED,
            analysisConfidence = 0.69f
        )

        assertEquals(DISPLAY_NAME, title)
    }

    @Test
    fun `GENERATED name keeps display name when privacy band is not high`() {
        listOf(null, PrivacySafetyBand.MEDIUM, PrivacySafetyBand.LOW).forEach { privacyBand ->
            val title = resolveTitle(
                nameSource = DocumentNameSource.GENERATED,
                namingFinalPrivacyBand = privacyBand
            )

            assertEquals(DISPLAY_NAME, title)
        }
    }

    @Test
    fun `GENERATED name keeps display name until OCR is done`() {
        listOf(
            OcrStatus.NONE,
            OcrStatus.PENDING,
            OcrStatus.PROCESSING,
            OcrStatus.NO_TEXT,
            OcrStatus.FAILED
        ).forEach { status ->
            val title = resolveTitle(
                nameSource = DocumentNameSource.GENERATED,
                ocrStatus = status
            )

            assertEquals(DISPLAY_NAME, title)
        }
    }

    private fun resolveTitle(
        nameSource: DocumentNameSource,
        suggestedName: String? = SUGGESTED_NAME,
        ocrStatus: OcrStatus = OcrStatus.DONE,
        analysisConfidence: Float? = 0.7f,
        namingFinalPrivacyBand: PrivacySafetyBand? = PrivacySafetyBand.HIGH
    ): String = DocumentListTitlePolicy.resolveTitle(
        displayName = DISPLAY_NAME,
        suggestedName = suggestedName,
        nameSource = nameSource,
        ocrStatus = ocrStatus,
        analysisConfidence = analysisConfidence,
        namingFinalPrivacyBand = namingFinalPrivacyBand
    )

    private companion object {
        const val DISPLAY_NAME = "Scan 2026-07-05"
        const val SUGGESTED_NAME = "Faktura 2026-07-05"
    }
}
