package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.core.file.PdfLayoutPolicy
import com.rafaelpaula.beamdocs.core.file.PdfPageFormatInspection
import com.rafaelpaula.beamdocs.core.file.PdfPageFormatInspector
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import javax.inject.Inject

class DocumentA4CopyEligibilityResolver @Inject constructor(
    private val documentStore: SecureDocumentStore,
    private val pdfPageFormatInspector: PdfPageFormatInspector
) {
    suspend fun canCreateA4Copy(document: DocumentItem): Boolean {
        if (!DocumentA4CopyEligibilityPolicy.shouldInspect(document)) return false
        val pdfPath = document.pdfPath ?: return false

        return documentStore.withReadablePdfSuspending(
            pdfPath,
            ReadablePdfPurpose.VALIDATION
        ) { readablePdf ->
            val inspection = pdfPageFormatInspector.inspect(readablePdf, PdfLayoutPolicy.A4PortraitFit)
            DocumentA4CopyEligibilityPolicy.canCreateA4Copy(document, inspection)
        } ?: false
    }
}

internal object DocumentA4CopyEligibilityPolicy {
    fun shouldInspect(document: DocumentItem): Boolean =
        document.sourceType == SOURCE_TYPE_IMPORT &&
            !document.isPending &&
            document.signatureSourceDocumentId == null

    fun canCreateA4Copy(
        document: DocumentItem,
        inspection: PdfPageFormatInspection?
    ): Boolean =
        shouldInspect(document) && inspection?.allPagesPortraitA4 == false
}
