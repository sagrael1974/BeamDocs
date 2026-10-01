package com.rafaelpaula.beamdocs.documents.domain.naming

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class DocumentDisplayNameResolverTest {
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
        val title = DocumentDisplayNameResolver.resolve(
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
        val title = DocumentDisplayNameResolver.resolve(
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

    @Test
    fun `document overload reads every Smart Naming input from the document`() {
        val safe = document()
        val gates: List<DocumentItem> = listOf(
            safe.copy(nameSource = DocumentNameSource.USER),
            safe.copy(ocrStatus = OcrStatus.PROCESSING),
            safe.copy(analysisConfidence = 0.69f),
            safe.copy(namingFinalPrivacyBand = PrivacySafetyBand.MEDIUM),
            safe.copy(suggestedName = null)
        )

        assertEquals(SUGGESTED_NAME, DocumentDisplayNameResolver.resolve(safe, DISPLAY_NAME))
        gates.forEach { document ->
            assertEquals(DISPLAY_NAME, DocumentDisplayNameResolver.resolve(document, DISPLAY_NAME))
        }
    }

    @Test
    fun `every name source starts the title with a capital letter`() {
        DocumentNameSource.entries.forEach { source ->
            val title = DocumentDisplayNameResolver.resolve(
                displayName = "bilet do kina",
                suggestedName = null,
                nameSource = source,
                ocrStatus = OcrStatus.DONE,
                analysisConfidence = 0.7f,
                namingFinalPrivacyBand = PrivacySafetyBand.HIGH
            )

            assertEquals(source.name, "Bilet do kina", title)
        }
    }

    @Test
    fun `a mixed case first word keeps its casing for every name source`() {
        DocumentNameSource.entries.forEach { source ->
            assertEquals(
                source.name,
                "iPhone rachunek",
                DocumentDisplayNameResolver.storedTitle("iPhone rachunek", source)
            )
        }
    }

    @Test
    fun `USER and SMART_APPLIED keep the rest of the name as stored`() {
        listOf(DocumentNameSource.USER, DocumentNameSource.SMART_APPLIED).forEach { source ->
            assertEquals(source.name, "Faktura ABC", DocumentDisplayNameResolver.storedTitle("faktura ABC", source))
            assertEquals(source.name, "FAKTURA", DocumentDisplayNameResolver.storedTitle("FAKTURA", source))
        }
    }

    @Test
    fun `GENERATED stored title keeps the all caps normalization and adds the first letter rule`() {
        assertEquals("Faktura", DocumentDisplayNameResolver.storedTitle("FAKTURA", DocumentNameSource.GENERATED))
        assertEquals(
            "Faktura ABC",
            DocumentDisplayNameResolver.storedTitle("faktura ABC", DocumentNameSource.GENERATED)
        )
    }

    @Test
    fun `stored title never shows the Smart suggestion`() {
        assertEquals(
            DISPLAY_NAME,
            DocumentDisplayNameResolver.storedTitle(DISPLAY_NAME, DocumentNameSource.GENERATED)
        )
    }

    private fun document() = DocumentItem(
        id = 1L,
        fileName = "$DISPLAY_NAME.pdf",
        fileUri = "pdf:1",
        thumbnailUri = null,
        createdAt = 0L,
        pageCount = 1,
        suggestedName = SUGGESTED_NAME,
        nameSource = DocumentNameSource.GENERATED,
        ocrStatus = OcrStatus.DONE,
        analysisConfidence = 0.7f,
        namingFinalPrivacyBand = PrivacySafetyBand.HIGH
    )

    private fun resolveTitle(
        nameSource: DocumentNameSource,
        suggestedName: String? = SUGGESTED_NAME,
        ocrStatus: OcrStatus = OcrStatus.DONE,
        analysisConfidence: Float? = 0.7f,
        namingFinalPrivacyBand: PrivacySafetyBand? = PrivacySafetyBand.HIGH
    ): String = DocumentDisplayNameResolver.resolve(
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
