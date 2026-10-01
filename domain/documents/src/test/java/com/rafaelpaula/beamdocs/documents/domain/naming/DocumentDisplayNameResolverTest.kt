package com.rafaelpaula.beamdocs.documents.domain.naming

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class DocumentDisplayNameResolverTest {
    @Test
    fun `no name source shows an unaccepted Smart suggestion`() {
        DocumentNameSource.entries.forEach { source ->
            val title = DocumentDisplayNameResolver.resolve(document().copy(nameSource = source), DISPLAY_NAME)

            assertEquals(source.name, DISPLAY_NAME, title)
        }
    }

    @Test
    fun `the title is the stored title for every name source`() {
        DocumentNameSource.entries.forEach { source ->
            assertEquals(
                source.name,
                DocumentDisplayNameResolver.storedTitle("scan faktura", source),
                DocumentDisplayNameResolver.resolve(document().copy(nameSource = source), "scan faktura")
            )
        }
    }

    @Test
    fun `GENERATED title normalizes all caps casing for list presentation`() {
        val title = DocumentDisplayNameResolver.resolve(document(), "TWOJA REZERWACJA ...")

        assertEquals("Twoja rezerwacja ...", title)
    }

    @Test
    fun `GENERATED title normalizes lowercase file-name casing for list presentation`() {
        val title = DocumentDisplayNameResolver.resolve(document(), "sealf...olio-export")

        assertEquals("Sealf...olio-export", title)
    }

    @Test
    fun `USER all caps name keeps user casing`() {
        val title = DocumentDisplayNameResolver.resolve(
            document().copy(nameSource = DocumentNameSource.USER),
            "TWOJA REZERWACJA"
        )

        assertEquals("TWOJA REZERWACJA", title)
    }

    @Test
    fun `every name source starts the title with a capital letter`() {
        DocumentNameSource.entries.forEach { source ->
            val title = DocumentDisplayNameResolver.resolve(
                document().copy(nameSource = source, suggestedName = null),
                "bilet do kina"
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

    private companion object {
        const val DISPLAY_NAME = "Scan 2026-07-05"
        const val SUGGESTED_NAME = "Faktura 2026-07-05"
    }
}
