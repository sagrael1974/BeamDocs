package com.rafaelpaula.beamdocs.signatures.ui

import android.graphics.Bitmap
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableRevision
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionElement
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import com.rafaelpaula.beamdocs.signatures.domain.model.onDisplayPage
import com.rafaelpaula.beamdocs.signatures.domain.model.onSourcePage

/*
 * Page tools K2: the one boundary between the editor and a revision. A revision holds source page
 * indices; the editor (state, reducers, limits, default placement, field suggestion) works on the
 * display pages the Fill preview shows. Elements are mapped here on the way in and on the way out,
 * through the layout of the revision the session [SignDocumentUiState.opened] on, and nowhere else.
 */

/**
 * The committed elements of [revision], in their stacking order, as the session's elements on their
 * display pages, with [signatureInk] for the signature element the revision owns, and the session
 * opened on [revision]. Every committed element was placed deliberately, so none of them is re-sized
 * to a default or moved onto a detected field.
 */
internal fun SignDocumentUiState.withRevision(revision: EditableRevision, signatureInk: Bitmap?): SignDocumentUiState {
    val layout = revision.layout
    val elements = revision.elements.map { it.toSigningElement(layout) }
    val signature = elements.firstOrNull { it.isSignature }
    return copy(
        elements = elements,
        selectedElementId = null,
        nextElementId = (elements.maxOfOrNull { it.id } ?: (SigningElement.FIRST_ID - 1)) + 1,
        signaturePreview = signatureInk.takeIf { signature != null },
        signaturePath = (signature?.content as? StampContent.Signature)?.ref,
        signatureIsTransient = false,
        // What an unchanged session still equals: the elements as this session shows them, mapped
        // back, so opening alone never counts as a change. The ink stays out of the session state.
        opened = EditableRevision(revision.revision, elements.map { it.toRevisionElement(layout) }, null, layout)
    )
}

/** The session's elements, bottom to top, on their source pages, as a save receives them. */
internal fun SignDocumentUiState.revisionElements(): List<RevisionElement> {
    // Without an opened revision nothing is saved or compared, and display pages are source pages.
    val layout = opened?.layout
    return elements.map { it.toRevisionElement(layout) }
}

private fun RevisionElement.toSigningElement(layout: PageLayout): SigningElement = SigningElement(
    id = id,
    content = content,
    placement = placement.mapped(layout, SignaturePlacement::onDisplayPage).copy(isUserPositioned = true),
    aspectRatio = aspectRatio
)

private fun SigningElement.toRevisionElement(layout: PageLayout?): RevisionElement = RevisionElement(
    id = id,
    content = content,
    placement = layout?.let { placement.mapped(it, SignaturePlacement::onSourcePage) } ?: placement,
    aspectRatio = aspectRatio
)

/** A page outside [layout] stays as it is, so the save refuses it instead of the mapping throwing. */
private fun SignaturePlacement.mapped(
    layout: PageLayout,
    map: SignaturePlacement.(PageLayout) -> SignaturePlacement
): SignaturePlacement = if (pageIndex in 0 until layout.pageCount) map(layout) else this
