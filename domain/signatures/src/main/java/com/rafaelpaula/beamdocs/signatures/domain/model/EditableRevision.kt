package com.rafaelpaula.beamdocs.signatures.domain.model

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout

/**
 * One element of an editing session, as saved and reopened. [id] is stable across saves. A
 * signature already owned by the document carries [committedSignature] as its ref; any other
 * signature ref names the saved default or a one-off signature still to be adopted.
 */
data class RevisionElement(
    val id: Long,
    val content: StampContent,
    val placement: SignaturePlacement,
    val aspectRatio: Float
) {
    val stamp: PlacedStamp get() = PlacedStamp(content, placement)

    override fun toString(): String = "RevisionElement(redacted)"
}

/** The committed state an editor reopens: never the flattened current PDF. */
class EditableRevision(
    val revision: Long,
    val elements: List<RevisionElement>,
    /** PNG of the document-owned signature, decrypted in memory, when the revision has one. */
    val signaturePng: ByteArray?,
    /**
     * The committed page layout (page tools K1); element page indices are source indices (K2).
     * `loadRevision` always sets it. `null` only in a snapshot the editor builds itself, which never
     * changes the layout until the editor shows one (page tools R3).
     */
    val layout: PageLayout? = null
) {
    override fun toString(): String = "EditableRevision(redacted)"
}

/** The signature ref of a snapshot the document already owns. */
fun committedSignature(snapshot: DocumentThumbnailRef): StampContent.Signature =
    StampContent.Signature(ArtifactRefCodec.encode(snapshot))

/** The snapshot named by [content], or `null` when it is a saved-default or one-off signature. */
fun committedSnapshotOf(content: StampContent.Signature): DocumentThumbnailRef? =
    ArtifactRefCodec.decodeOrNull(content.ref, ArtifactKind.DOCUMENT_THUMBNAIL) as? DocumentThumbnailRef

sealed interface RevisionLoadOutcome {
    data class Loaded(val revision: EditableRevision) : RevisionLoadOutcome
    data object DocumentMissing : RevisionLoadOutcome
    /** The committed elements exist but cannot be read; editing them must not start empty. */
    data object Unreadable : RevisionLoadOutcome
}

sealed interface RevisionSaveOutcome {
    /** [document] is `null` when only the refresh after the commit failed; the save succeeded. */
    data class Saved(val revision: Long, val document: DocumentItem?) : RevisionSaveOutcome
    /** The document changed since the session loaded; nothing was saved. */
    data object Stale : RevisionSaveOutcome
    data object DocumentMissing : RevisionSaveOutcome
    data object SignatureMissing : RevisionSaveOutcome
    data object InvalidPlacement : RevisionSaveOutcome
    data object TooLarge : RevisionSaveOutcome
    data object TooManyPages : RevisionSaveOutcome
    data object UnreadablePdf : RevisionSaveOutcome
    /** Nothing was published; the previous revision is untouched and the save may be retried. */
    data object SaveFailed : RevisionSaveOutcome
}
