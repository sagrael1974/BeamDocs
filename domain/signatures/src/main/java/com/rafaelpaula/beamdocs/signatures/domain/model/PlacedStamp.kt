package com.rafaelpaula.beamdocs.signatures.domain.model

/**
 * One object stamped onto a signed copy: what it shows and where. A signed copy is an ordered list
 * of these, drawn in list order, so a later stamp covers an earlier one where they overlap.
 */
data class PlacedStamp(
    val content: StampContent,
    val placement: SignaturePlacement
)

sealed interface StampContent {
    /** The signature image, by its opaque signature ref (saved default or one-off). */
    data class Signature(val ref: String) : StampContent

    /** A line of text added next to the signature (Fill and Sign Lite). */
    data class Text(val text: String, val kind: TextStampKind) : StampContent {
        // Entered text is document content: keep it out of state dumps and crash logs.
        override fun toString(): String = "Text(kind=$kind, text=redacted)"
    }
}

/** How a text stamp was created; it never changes how the text is drawn. */
enum class TextStampKind {
    Text,
    Date,
    Check
}
