package com.rafaelpaula.beamdocs.signatures.domain.model

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import java.nio.ByteBuffer
import org.junit.Assert.*
import org.junit.Test

class EditableDocumentElementsCodecTest {
    private val source = DocumentPdfRef(ArtifactId("11111111-1111-4111-8111-111111111111"))
    private val signature = DocumentThumbnailRef(ArtifactId("22222222-2222-4222-8222-222222222222"))
    private val text = EditableDocumentElement(
        1, EditableElementContent.Text("Zażółć 😀", TextStampKind.Text),
        SignaturePlacement(1, .2f, .3f, .4f, true), 2f
    )

    @Test fun `roundtrip preserves identity order geometry kinds and owned signature`() {
        val elements = listOf(
            text,
            text.copy(id = 2, content = EditableElementContent.Text("18.10.2026", TextStampKind.Date)),
            text.copy(id = 3, content = EditableElementContent.Text("✓", TextStampKind.Check)),
            text.copy(id = 0, content = EditableElementContent.Signature(signature))
        )
        val value = payload(elements)
        assertEquals(value, decode(EditableDocumentElementsCodec.encode(value)))
        assertEquals(payload(emptyList()), decode(EditableDocumentElementsCodec.encode(payload(emptyList()))))
        assertEquals(payload(listOf(text)), decode(EditableDocumentElementsCodec.encode(payload(listOf(text)))))
        assertFalse(value.toString().contains("Zażółć"))
        assertFalse(text.toString().contains("Zażółć"))
    }

    @Test fun `rejects truncation trailing bytes unsupported format and substituted context`() {
        val bytes = EditableDocumentElementsCodec.encode(payload(listOf(text)))
        bytes.indices.forEach { assertNull(decode(bytes.copyOf(it))) }
        assertNull(decode(bytes + 0))
        assertNull("an unknown later version", decode(bytes.copyOf().apply { this[7] = 4 }))
        assertNull(EditableDocumentElementsCodec.decode(bytes, source, 4, 2))
        assertNull(EditableDocumentElementsCodec.decode(bytes, source, 3, 3))
        val anotherSource = DocumentPdfRef(signature.id)
        assertNull(EditableDocumentElementsCodec.decode(bytes, anotherSource, 3, 2))
        assertNull(decode(ByteArray(EditableDocumentElementsCodec.MAX_BYTES + 1)))
    }

    @Test fun `version 1 bound the document id and is refused rather than read`() {
        val v2 = V2_FIXTURE.hexToBytes()
        val documentId = byteArrayOf(0, 0, 0, 0, 0, 0, 0, 7)
        val v1 = v2.copyOfRange(0, 8).apply { this[7] = 1 } + documentId + v2.copyOfRange(8, v2.size)
        assertNull(decode(v1))
        assertNull(decode(v2.copyOf().apply { this[7] = 1 }))
    }

    @Test fun `encode writes version 3 and a non-source layout round-trips with the elements`() {
        // K2 order 3-1-2 (one-based display order), extra rotation 90 on source page 2.
        val layout = requireNotNull(PageLayout.of(listOf(2, 0, 1), listOf(0, 90, 0)))
        val value = threePages(layout, listOf(text, text.copy(id = 2, content = EditableElementContent.Signature(signature))))

        val bytes = EditableDocumentElementsCodec.encode(value)

        assertEquals(3, ByteBuffer.wrap(bytes, 4, 4).int)
        assertEquals("the layout follows the page count", 3, ByteBuffer.wrap(bytes, LAYOUT_OFFSET, 4).int)
        val decoded = requireNotNull(EditableDocumentElementsCodec.decode(bytes, source, 3, 3))
        assertEquals(value, decoded)
        assertEquals(layout, decoded.layout)
        assertEquals("page indices stay source indices", listOf(1, 1), decoded.elements.map { it.placement.pageIndex })
    }

    /** AC3: bytes the pre-R1 encoder (`f05345d6`, payload v2) wrote, kept fixed and never regenerated. */
    @Test fun `a version 2 payload decodes with the source layout and the same elements`() {
        val decoded = requireNotNull(decode(V2_FIXTURE.hexToBytes()))

        assertTrue(decoded.layout.isSource)
        assertEquals(PageLayout.identity(2), decoded.layout)
        assertEquals(
            listOf(
                EditableDocumentElement(
                    1, EditableElementContent.Text("Sample", TextStampKind.Text), SignaturePlacement(1, .2f, .3f, .4f, true), 2f
                ),
                EditableDocumentElement(
                    2, EditableElementContent.Signature(signature), SignaturePlacement(0, .5f, .6f, .3f, false), 2.5f
                )
            ),
            decoded.elements
        )
        assertNull("still bound to its page count", EditableDocumentElementsCodec.decode(V2_FIXTURE.hexToBytes(), source, 3, 3))
        assertNull(decode(V2_FIXTURE.hexToBytes() + 0))
    }

    @Test fun `a layout that is not a full permutation of quarter turns bound to the page count is refused`() {
        val bytes = EditableDocumentElementsCodec.encode(threePages(PageLayout.identity(3), listOf(text)))
        fun decode3(tampered: ByteArray) = EditableDocumentElementsCodec.decode(tampered, source, 3, 3)
        val order = LAYOUT_OFFSET + 4
        val rotations = order + 3 * 4
        assertNotNull(decode3(bytes))

        assertNull("rotation 45", decode3(bytes.withInt(rotations + 4, 45)))
        assertNull("rotation 360", decode3(bytes.withInt(rotations, 360)))
        assertNull("repeated index", decode3(bytes.withInt(order + 4, 0)))
        assertNull("missing index", decode3(bytes.withInt(order + 8, 1)))
        assertNull("index out of range", decode3(bytes.withInt(order + 8, 3)))
        assertNull("negative index", decode3(bytes.withInt(order, -1)))
        assertNull("layout shorter than the page count", decode3(bytes.withInt(LAYOUT_OFFSET, 2)))
        assertNull("layout longer than the page count", decode3(bytes.withInt(LAYOUT_OFFSET, 4)))
        assertNull("trailing bytes", decode3(bytes + 0))
        assertNull("over the size limit", decode3(bytes + ByteArray(EditableDocumentElementsCodec.MAX_BYTES)))
        assertNull("another page count", EditableDocumentElementsCodec.decode(bytes, source, 3, 2))
        assertNull("another revision", EditableDocumentElementsCodec.decode(bytes, source, 4, 3))
        assertNull("another source", EditableDocumentElementsCodec.decode(bytes, DocumentPdfRef(signature.id), 3, 3))
        assertFalse("a layout of another size is invalid", threePages(PageLayout.identity(2), listOf(text)).isValid())
    }

    @Test fun `the payload names no document so another document id cannot be bound`() {
        val bytes = EditableDocumentElementsCodec.encode(payload(listOf(text)))
        assertEquals(payload(listOf(text)), decode(bytes))
        assertFalse(EditableDocumentElements::class.java.declaredFields.any { it.name == "documentId" })
    }

    @Test fun `rebinding names the new source and snapshot and keeps everything else`() {
        val signed = payload(listOf(text, text.copy(id = 2, content = EditableElementContent.Signature(signature))))
        val newSource = DocumentPdfRef(ArtifactId("33333333-3333-4333-8333-333333333333"))
        val newSnapshot = DocumentThumbnailRef(ArtifactId("44444444-4444-4444-8444-444444444444"))

        val rebound = signed.reboundTo(newSource, newSnapshot)
        val reordered = requireNotNull(PageLayout.of(listOf(1, 0), listOf(90, 0)))
        assertEquals(reordered, signed.copy(layout = reordered).reboundTo(newSource, newSnapshot).layout)

        assertEquals(signature, signed.signatureSnapshot)
        assertEquals(newSnapshot, rebound.signatureSnapshot)
        assertEquals(newSource, rebound.source)
        assertEquals(signed.revision, rebound.revision)
        assertEquals(signed.elements.map { it.placement }, rebound.elements.map { it.placement })
        assertEquals(signed.elements[0], rebound.elements[0])
        assertEquals(rebound, EditableDocumentElementsCodec.decode(EditableDocumentElementsCodec.encode(rebound), newSource, 3, 2))
        assertNull(payload(listOf(text)).reboundTo(newSource, null).signatureSnapshot)
        assertThrows(IllegalArgumentException::class.java) { signed.reboundTo(newSource, null) }
        assertThrows(IllegalArgumentException::class.java) { payload(listOf(text)).reboundTo(newSource, newSnapshot) }
    }

    @Test fun `validation rejects duplicate ids invalid geometry text pages and excess elements`() {
        val invalid = listOf(
            listOf(text, text),
            listOf(text.copy(aspectRatio = Float.NaN)),
            listOf(text.copy(placement = text.placement.copy(xPercent = Float.POSITIVE_INFINITY))),
            listOf(text.copy(placement = text.placement.copy(widthPercent = 0f))),
            listOf(text.copy(placement = text.placement.copy(pageIndex = 2))),
            listOf(text.copy(content = EditableElementContent.Text("\n", TextStampKind.Text))),
            listOf(text.copy(content = EditableElementContent.Text("\uD800", TextStampKind.Text))),
            listOf(text.copy(content = EditableElementContent.Text("x", TextStampKind.Check))),
            listOf(text.copy(id = -1)),
            listOf(text.copy(content = EditableElementContent.Signature(signature)),
                text.copy(id = 2, content = EditableElementContent.Signature(signature))),
            List(11) { text.copy(id = it.toLong()) },
            List(21) { text.copy(id = it.toLong(), placement = text.placement.copy(pageIndex = it / 10)) }
        )
        invalid.forEach { assertFalse(payload(it).isValid()) }
    }

    private fun payload(elements: List<EditableDocumentElement>) =
        EditableDocumentElements(source, 3, 2, PageLayout.identity(2), elements)

    private fun threePages(layout: PageLayout, elements: List<EditableDocumentElement>) =
        EditableDocumentElements(source, 3, 3, layout, elements)

    private fun decode(bytes: ByteArray) = EditableDocumentElementsCodec.decode(bytes, source, 3, 2)

    private fun ByteArray.withInt(offset: Int, value: Int): ByteArray =
        copyOf().also { ByteBuffer.wrap(it, offset, 4).putInt(value) }

    private fun String.hexToBytes(): ByteArray = chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    private companion object {
        /** Magic, version, source id (4 + 36 bytes), revision, page count: where the v3 layout starts. */
        const val LAYOUT_OFFSET = 4 + 4 + 4 + 36 + 8 + 4

        /**
         * Written once by `EditableDocumentElementsCodec.encode` at `f05345d6` (payload v2): source
         * `1111...`, revision 3, 2 pages; a text "Sample" on page index 1 and the signature `2222...`
         * on page index 0. Never regenerate it with the current encoder.
         */
        const val V2_FIXTURE =
            "42444653000000020000002431313131313131312d313131312d343131312d383131312d313131313131313131313131" +
                "000000000000000300000002000000020000000000000001010000000653616d706c65000000013e4ccccd3e99999a" +
                "3ecccccd01400000000000000000000002000000002432323232323232322d323232322d343232322d383232322d32" +
                "3232323232323232323232000000003f0000003f19999a3e99999a0040200000"
    }
}
