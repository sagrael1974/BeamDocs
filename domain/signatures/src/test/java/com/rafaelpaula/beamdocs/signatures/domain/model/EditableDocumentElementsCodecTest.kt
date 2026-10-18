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
        assertNull(decode(bytes.copyOf().apply { this[7] = 2 }))
        assertNull(EditableDocumentElementsCodec.decode(bytes, 8, source, 3, 2))
        assertNull(EditableDocumentElementsCodec.decode(bytes, 7, source, 4, 2))
        assertNull(EditableDocumentElementsCodec.decode(bytes, 7, source, 3, 3))
        val anotherSource = DocumentPdfRef(signature.id)
        assertNull(EditableDocumentElementsCodec.decode(bytes, 7, anotherSource, 3, 2))
        assertNull(decode(ByteArray(EditableDocumentElementsCodec.MAX_BYTES + 1)))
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
        EditableDocumentElements(7, source, 3, 2, elements)

    private fun decode(bytes: ByteArray) = EditableDocumentElementsCodec.decode(bytes, 7, source, 3, 2)
}
