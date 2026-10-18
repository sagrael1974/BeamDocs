package com.rafaelpaula.beamdocs.documents.data.artifact

import com.rafaelpaula.beamdocs.core.file.PdfLayoutPolicy
import com.rafaelpaula.beamdocs.core.file.PdfPageFormatInspector
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Opens a document to decide whether an A4 copy would change anything.
 *
 * The physical inspection is the reason this is not a feature concern: it needs the store and a
 * `PdfRenderer`. The caller only learns yes or no. It is public only because
 * [A4CopyRegistrar] injects it;
 * nothing outside this package is meant to reach for it.
 */
@Singleton
class A4CopyEligibilityInspector @Inject constructor(
    private val documentStore: SecureDocumentStore,
    private val pdfPageFormatInspector: PdfPageFormatInspector
) {
    suspend fun isEligible(document: DocumentItem): Boolean {
        if (!DocumentA4CopyEligibilityPolicy.shouldInspect(document)) return false
        val pdfPath = document.currentPdfPath ?: return false

        return documentStore.withReadablePdfSuspending(
            pdfPath,
            ReadablePdfPurpose.VALIDATION
        ) { readablePdf ->
            val inspection = pdfPageFormatInspector.inspect(readablePdf, PdfLayoutPolicy.A4PortraitFit)
            DocumentA4CopyEligibilityPolicy.canCreateA4Copy(document, inspection)
        } ?: false
    }
}
