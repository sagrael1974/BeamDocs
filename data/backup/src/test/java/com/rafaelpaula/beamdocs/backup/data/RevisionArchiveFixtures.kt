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
import java.nio.ByteBuffer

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
        signature: DocumentThumbnailRef? = SIGNATURE,
        pageCount: Int = PAGES,
        layout: PageLayout = PageLayout.identity(pageCount)
    ): EditableDocumentElements = EditableDocumentElements(
        source = source,
        revision = revision,
        pageCount = pageCount,
        layout = layout,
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
        signature: DocumentThumbnailRef? = SIGNATURE,
        pageCount: Int = PAGES,
        layout: PageLayout = PageLayout.identity(pageCount)
    ): ByteArray = EditableDocumentElementsCodec.encode(elements(source, revision, signature, pageCount, layout))

    /**
     * Where the v3 layout starts in a payload: magic, version, source id (4 + 36 bytes), revision and
     * page count. The codec's own test keeps the same arithmetic privately; production stays closed.
     */
    const val LAYOUT_OFFSET = 4 + 4 + 4 + 36 + 8 + 4

    /** The page count the payload's layout declares: a test checks it before patching, so a moved offset cannot pass unseen. */
    fun ByteArray.layoutSize(): Int = ByteBuffer.wrap(this).getInt(LAYOUT_OFFSET)

    /** A copy of the bytes with one big-endian int replaced, to break exactly one field of a payload. */
    fun ByteArray.withInt(offset: Int, value: Int): ByteArray =
        copyOf().also { ByteBuffer.wrap(it).putInt(offset, value) }

    private fun id(value: Int) = ArtifactId("00000000-0000-4000-8000-%012d".format(value))
}
