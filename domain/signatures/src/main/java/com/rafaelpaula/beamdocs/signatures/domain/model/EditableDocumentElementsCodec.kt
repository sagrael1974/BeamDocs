package com.rafaelpaula.beamdocs.signatures.domain.model

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

/** Bounded, versioned plaintext for the encrypted payload. Never persist these bytes in Room. */
object EditableDocumentElementsCodec {
    const val MAX_BYTES = 32 * 1024
    private const val MAGIC = 0x42444653 // BDFS
    private const val VERSION = 2

    fun encode(value: EditableDocumentElements): ByteArray {
        require(value.isValid()) { "Invalid editing payload." }
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { output ->
            output.writeInt(MAGIC)
            output.writeInt(VERSION)
            output.writeString(value.source.id.value)
            output.writeLong(value.revision)
            output.writeInt(value.pageCount)
            output.writeInt(value.elements.size)
            value.elements.forEach { output.writeElement(it) }
        }
        return bytes.toByteArray().also { require(it.size <= MAX_BYTES) { "Editing payload too large." } }
    }

    /**
     * Context binding rejects a valid encrypted payload substituted from another revision or source.
     * The source ref is minted per document, so it also stands for the document. Version 1 bound the
     * document id; no active path wrote it, so it is refused rather than read.
     */
    fun decode(
        bytes: ByteArray,
        source: DocumentPdfRef,
        revision: Long,
        pageCount: Int
    ): EditableDocumentElements? {
        if (bytes.size > MAX_BYTES) return null
        return try {
            DataInputStream(ByteArrayInputStream(bytes)).use { input ->
                if (input.readInt() != MAGIC || input.readInt() != VERSION) return null
                val storedSource = DocumentPdfRef(ArtifactId(input.readString()))
                val storedRevision = input.readLong()
                val storedPages = input.readInt()
                val count = input.readInt()
                if (count !in 0..StampLimits.MAX_ADDED_PER_DOCUMENT + 1) return null
                val value = EditableDocumentElements(
                    storedSource, storedRevision, storedPages,
                    List(count) { input.readElement() }
                )
                value.takeIf {
                    input.available() == 0 && it.source == source &&
                        it.revision == revision && it.pageCount == pageCount && it.isValid()
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun DataOutputStream.writeElement(element: EditableDocumentElement) {
        writeLong(element.id)
        when (val content = element.content) {
            is EditableElementContent.Signature -> {
                writeByte(0)
                writeString(content.snapshot.id.value)
            }
            is EditableElementContent.Text -> {
                writeByte(when (content.kind) {
                    TextStampKind.Text -> 1
                    TextStampKind.Date -> 2
                    TextStampKind.Check -> 3
                })
                writeString(content.text)
            }
        }
        writeInt(element.placement.pageIndex)
        writeFloat(element.placement.xPercent)
        writeFloat(element.placement.yPercent)
        writeFloat(element.placement.widthPercent)
        writeBoolean(element.placement.isUserPositioned)
        writeFloat(element.aspectRatio)
    }

    private fun DataInputStream.readElement(): EditableDocumentElement {
        val id = readLong()
        val kind = readUnsignedByte()
        val text = readString()
        val content = when (kind) {
            0 -> EditableElementContent.Signature(DocumentThumbnailRef(ArtifactId(text)))
            1 -> EditableElementContent.Text(text, TextStampKind.Text)
            2 -> EditableElementContent.Text(text, TextStampKind.Date)
            3 -> EditableElementContent.Text(text, TextStampKind.Check)
            else -> error("Unsupported editing element.")
        }
        return EditableDocumentElement(
            id, content,
            SignaturePlacement(readInt(), readFloat(), readFloat(), readFloat(), readBoolean()),
            readFloat()
        )
    }

    private fun DataOutputStream.writeString(value: String) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        writeInt(bytes.size)
        write(bytes)
    }

    private fun DataInputStream.readString(): String {
        val size = readInt()
        require(size in 0..MAX_STRING_BYTES && size <= available()) { "Invalid editing string." }
        val bytes = ByteArray(size).also(::readFully)
        return Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes)).toString()
    }

    private const val MAX_STRING_BYTES = TextStampSpec.MAX_CODE_POINTS * 4
}
