package com.rafaelpaula.beamdocs.backup.data

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableDocumentElements
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableDocumentElementsCodec

/** A document's current PDF in every format version; before v3 every document entry is one. */
internal const val BDBAK_DOCUMENT_PDF_KIND = "document_pdf"

/** The untouched source PDF of an edited document. */
internal const val BDBAK_SOURCE_PDF_KIND = "document_source_pdf"

/** The encrypted-at-rest editing elements of an edited document, as plaintext codec bytes. */
internal const val BDBAK_ELEMENTS_KIND = "document_elements"

/** The signature snapshot PNG an edited document owns. */
internal const val BDBAK_SIGNATURE_KIND = "document_signature"

/** Entry kinds that belong to an editable revision rather than standing for a document. */
internal val BDBAK_REVISION_ENTRY_KINDS = setOf(BDBAK_SOURCE_PDF_KIND, BDBAK_ELEMENTS_KIND, BDBAK_SIGNATURE_KIND)

/** First archive format that carries editable revisions and requires workspace payload v2. */
internal const val BDBAK_REVISION_MIN_FORMAT_VERSION = 3

/**
 * The one check both sides of the archive apply to an elements payload. The archive records the
 * source and signature entries by their artifact refs, so the binding the payload carries can be
 * verified against the entries it travels with: the writer never archives what a restore would
 * refuse, and a restore never adopts a payload bound to another source, revision or snapshot.
 */
internal object BdbakRevisionBinding {
    fun decode(
        elements: ByteArray,
        sourceRef: String,
        revision: Long,
        pageCount: Int,
        signatureRef: String?
    ): EditableDocumentElements? {
        val source = ArtifactRefCodec.decodeOrNull(sourceRef, ArtifactKind.DOCUMENT_PDF) as? DocumentPdfRef
            ?: return null
        val signature = signatureRef?.let { ref ->
            ArtifactRefCodec.decodeOrNull(ref, ArtifactKind.DOCUMENT_THUMBNAIL) as? DocumentThumbnailRef
                ?: return null
        }
        val decoded = EditableDocumentElementsCodec.decode(elements, source, revision, pageCount) ?: return null
        return decoded.takeIf { it.signatureSnapshot == signature }
    }
}
