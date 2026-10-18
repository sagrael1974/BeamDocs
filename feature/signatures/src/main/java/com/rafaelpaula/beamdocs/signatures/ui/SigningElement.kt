package com.rafaelpaula.beamdocs.signatures.ui

import com.rafaelpaula.beamdocs.signatures.domain.model.PlacedStamp
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import com.rafaelpaula.beamdocs.signatures.policy.StampSizeBounds

/**
 * One object on the signing surface: the signature or a text, date or check element. [aspectRatio]
 * is the width/height of the stamp the save will draw, so the box on screen is the box in the PDF.
 * The text inside [content] is document content; [StampContent.Text] keeps it out of `toString()`.
 *
 * The signature is an element like any other: it sits on one page, at its place in the stacking
 * order, and is optional. A session holds at most one.
 */
data class SigningElement(
    val id: Long,
    val content: StampContent,
    val placement: SignaturePlacement,
    val aspectRatio: Float
) {
    val isSignature: Boolean get() = content is StampContent.Signature

    /** The size range this element may take: the signature keeps its own, text the readability floor. */
    val sizeBounds: StampSizeBounds get() = if (isSignature) StampSizeBounds.Signature else StampSizeBounds.Text

    fun toPlacedStamp(): PlacedStamp = PlacedStamp(content, placement)

    companion object {
        /** Element ids count up from here; an id is never reused within a session. */
        const val FIRST_ID = 1L
    }
}
