package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity

/**
 * The columns that say what a document row owns, as one opaque equality token.
 *
 * A revision save and a deletion both read a row, prepare outside the transaction, and must refuse
 * inside it when the row no longer owns what they read: a save would publish over a newer revision,
 * a deletion would drop a row whose new artifacts nothing journals. Both compare this token, so
 * "changed" means the same thing to each of them.
 */
internal fun DocumentEntity.artifactFingerprint(): Any = listOf(
    isPending,
    revisionNumber,
    fileUri,
    thumbnailUri,
    currentPdfRef,
    editingPayloadRef,
    signatureSnapshotRef,
    sourceThumbnailRef
)
