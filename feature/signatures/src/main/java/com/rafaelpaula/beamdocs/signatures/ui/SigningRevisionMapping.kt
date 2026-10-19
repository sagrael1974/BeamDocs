package com.rafaelpaula.beamdocs.signatures.ui

import android.graphics.Bitmap
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableRevision
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionElement
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent

/**
 * The committed elements of [revision], in their stacking order, as the session's elements, with
 * [signatureInk] for the signature element the revision owns. Every committed element was placed
 * deliberately, so none of them is re-sized to a default or moved onto a detected field.
 */
internal fun SignDocumentUiState.withRevision(revision: EditableRevision, signatureInk: Bitmap?): SignDocumentUiState {
    val elements = revision.elements.map { it.toSigningElement() }
    val signature = elements.firstOrNull { it.isSignature }
    return copy(
        elements = elements,
        selectedElementId = null,
        nextElementId = (elements.maxOfOrNull { it.id } ?: (SigningElement.FIRST_ID - 1)) + 1,
        signaturePreview = signatureInk.takeIf { signature != null },
        signaturePath = (signature?.content as? StampContent.Signature)?.ref,
        signatureIsTransient = false
    )
}

/** The session's elements, bottom to top, as a save receives them. */
internal fun SignDocumentUiState.revisionElements(): List<RevisionElement> =
    elements.map { RevisionElement(it.id, it.content, it.placement, it.aspectRatio) }

private fun RevisionElement.toSigningElement(): SigningElement = SigningElement(
    id = id,
    content = content,
    placement = placement.copy(isUserPositioned = true),
    aspectRatio = aspectRatio
)
