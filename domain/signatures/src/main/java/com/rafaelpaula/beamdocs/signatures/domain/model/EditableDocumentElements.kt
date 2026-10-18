package com.rafaelpaula.beamdocs.signatures.domain.model

import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef

/**
 * Ordered, committed editing state. Signature pixels belong to this document, never Settings.
 * Bound to its source artifact, not the document id, so a restore can write it before the row exists.
 */
data class EditableDocumentElements(
    val source: DocumentPdfRef,
    val revision: Long,
    val pageCount: Int,
    val elements: List<EditableDocumentElement>
) {
    fun isValid(): Boolean = revision > 0 && pageCount > 0 &&
        elements.size <= StampLimits.MAX_ADDED_PER_DOCUMENT + 1 &&
        elements.map { it.id }.distinct().size == elements.size &&
        elements.count { it.content is EditableElementContent.Signature } <= 1 &&
        elements.all { it.isValid(pageCount) } &&
        StampLimits.isWithinLimits(elements.map { it.toPlacedStamp() })

    override fun toString(): String = "EditableDocumentElements(redacted)"
}

data class EditableDocumentElement(
    val id: Long,
    val content: EditableElementContent,
    val placement: SignaturePlacement,
    val aspectRatio: Float
) {
    internal fun isValid(pageCount: Int): Boolean = id >= 0 &&
        aspectRatio.isFinite() && aspectRatio > 0 &&
        placement.pageIndex in 0 until pageCount &&
        placement.xPercent.isFinite() && placement.xPercent in 0f..1f &&
        placement.yPercent.isFinite() && placement.yPercent in 0f..1f &&
        placement.widthPercent.isFinite() && placement.widthPercent > 0f &&
        placement.widthPercent <= 1f &&
        when (val value = content) {
            is EditableElementContent.Signature -> true
            is EditableElementContent.Text -> TextStampSpec.isPlaceable(value.text) &&
                Charsets.UTF_8.newEncoder().canEncode(value.text) &&
                (value.kind != TextStampKind.Check || value.text == TextStampSpec.CHECK_MARK)
        }

    internal fun toPlacedStamp(): PlacedStamp = PlacedStamp(
        when (val value = content) {
            is EditableElementContent.Signature -> StampContent.Signature(value.snapshot.id.value)
            is EditableElementContent.Text -> StampContent.Text(value.text, value.kind)
        },
        placement
    )

    override fun toString(): String = "EditableDocumentElement(redacted)"
}

sealed interface EditableElementContent {
    /** Reuses the encrypted image artifact kind; this is an independently owned PNG snapshot. */
    data class Signature(val snapshot: DocumentThumbnailRef) : EditableElementContent

    data class Text(val text: String, val kind: TextStampKind) : EditableElementContent {
        override fun toString(): String = "Text(kind=$kind, text=redacted)"
    }
}
