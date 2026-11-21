package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand
import com.rafaelpaula.beamdocs.documents.ui.contract.toDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.toDomainForShare
import com.rafaelpaula.beamdocs.documents.ui.contract.toShareableDocument
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** A shared copy goes by the title the list shows, whichever share entry point builds it. */
class DocumentShareTitleParityTest {

    @Test
    fun `list title and both share mappers agree`() {
        val smart = document("Scan_2026-09-24.pdf").copy(
            nameSource = DocumentNameSource.GENERATED,
            suggestedName = "Allegro · Faktura",
            ocrStatus = OcrStatus.DONE,
            analysisConfidence = 0.9f,
            namingFinalPrivacyBand = PrivacySafetyBand.HIGH
        )
        listOf(
            document("qa-a.pdf"),
            document("Umowa_najmu_Łódź.pdf"),
            document("RACHUNEK MÜLLER.pdf").copy(nameSource = DocumentNameSource.GENERATED),
            smart,
            smart.copy(namingFinalPrivacyBand = PrivacySafetyBand.MEDIUM),
            smart.copy(nameSource = DocumentNameSource.USER)
        ).forEach { document ->
            val listTitle = document.toUiModel().listTitle

            assertEquals(listTitle, document.toShareableDocument()?.displayName)
            assertEquals(listTitle, document.toDetailUiModel(today = LocalDate.now()).toDomainForShare().toShareableDocument()?.displayName)
        }
    }

    private fun document(fileName: String) = DocumentItem(
        id = 3L,
        fileName = fileName,
        fileUri = "pdf:11111111-1111-4111-8111-111111111111",
        thumbnailUri = null,
        createdAt = 0L,
        pageCount = 1,
        pdfPath = "/data/documents/scan.pdf"
    )
}
