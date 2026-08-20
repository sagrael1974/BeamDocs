package com.rafaelpaula.beamdocs.documents.data.artifact

import com.rafaelpaula.beamdocs.core.file.PdfPageFormatInspection
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT

/**
 * The pure half of A4-copy eligibility: what may be inspected, and what the inspection means.
 *
 * It lives beside the inspector rather than in `:domain:documents` because [PdfPageFormatInspection]
 * is declared in the Android-only `:core:storage`, which a pure-JVM domain module cannot reach.
 */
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
