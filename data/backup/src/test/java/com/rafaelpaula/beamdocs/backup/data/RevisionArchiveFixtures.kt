package com.rafaelpaula.beamdocs.backup.data

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentTextArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableDocumentElement
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableDocumentElements
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableDocumentElementsCodec
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableElementContent
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind

/** One edited document as the revision columns name it: synthetic refs, one text and one signature. */
internal object RevisionArchiveFixtures {
    val SOURCE = DocumentPdfRef(id(1))
    val CURRENT = DocumentPdfRef(id(2))
    val ELEMENTS = DocumentTextArtifactRef(id(3))
    val SIGNATURE = DocumentThumbnailRef(id(4))
    val OTHER_SOURCE = DocumentPdfRef(id(5))
    val OTHER_SIGNATURE = DocumentThumbnailRef(id(6))
    const val REVISION = 2L
    const val PAGES = 1
    val PNG = byteArrayOf(-119, 80, 78, 71, 1, 2, 3)

    val sourceRef: String get() = ArtifactRefCodec.encode(SOURCE)
    val currentRef: String get() = ArtifactRefCodec.encode(CURRENT)
    val elementsRef: String get() = ArtifactRefCodec.encode(ELEMENTS)
    val signatureRef: String get() = ArtifactRefCodec.encode(SIGNATURE)

    fun elements(
        source: DocumentPdfRef = SOURCE,
        revision: Long = REVISION,
        signature: DocumentThumbnailRef? = SIGNATURE
    ): EditableDocumentElements = EditableDocumentElements(
        source = source,
        revision = revision,
        pageCount = PAGES,
        layout = PageLayout.identity(PAGES),
        elements = listOfNotNull(
            EditableDocumentElement(
                id = 1,
                content = EditableElementContent.Text("Filled", TextStampKind.Text),
                placement = SignaturePlacement(0, .1f, .2f, .3f, true),
                aspectRatio = 4f
            ),
            signature?.let {
                EditableDocumentElement(
                    id = 2,
                    content = EditableElementContent.Signature(it),
                    placement = SignaturePlacement(0, .5f, .6f, .3f, true),
                    aspectRatio = 2f
                )
            }
        )
    )

    fun payload(
        source: DocumentPdfRef = SOURCE,
        revision: Long = REVISION,
        signature: DocumentThumbnailRef? = SIGNATURE
    ): ByteArray = EditableDocumentElementsCodec.encode(elements(source, revision, signature))

    private fun id(value: Int) = ArtifactId("00000000-0000-4000-8000-%012d".format(value))
}
