package com.rafaelpaula.beamdocs.signatures.domain.model

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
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
        assertNull(decode(bytes.copyOf().apply { this[7] = 3 }))
        assertNull(EditableDocumentElementsCodec.decode(bytes, source, 4, 2))
        assertNull(EditableDocumentElementsCodec.decode(bytes, source, 3, 3))
        val anotherSource = DocumentPdfRef(signature.id)
        assertNull(EditableDocumentElementsCodec.decode(bytes, anotherSource, 3, 2))
        assertNull(decode(ByteArray(EditableDocumentElementsCodec.MAX_BYTES + 1)))
    }

    @Test fun `version 1 bound the document id and is refused rather than read`() {
        val v2 = EditableDocumentElementsCodec.encode(payload(listOf(text)))
        val documentId = byteArrayOf(0, 0, 0, 0, 0, 0, 0, 7)
        val v1 = v2.copyOfRange(0, 8).apply { this[7] = 1 } + documentId + v2.copyOfRange(8, v2.size)
        assertNull(decode(v1))
        assertNull(decode(v2.copyOf().apply { this[7] = 1 }))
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
        EditableDocumentElements(source, 3, 2, elements)

    private fun decode(bytes: ByteArray) = EditableDocumentElementsCodec.decode(bytes, source, 3, 2)
}
