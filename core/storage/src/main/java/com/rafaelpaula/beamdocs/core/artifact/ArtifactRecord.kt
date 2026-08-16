package com.rafaelpaula.beamdocs.core.artifact

/**
 * Owner of a legacy locator, the private back-reference a [ArtifactState.MIGRATION_PENDING] row
 * carries instead of a path (ADR-2).
 *
 * Only the data-layer adapter dereferences it, by reading the legacy column on that owner, and only
 * while dual-read is active. The registry itself never stores a path, a file name or a SAF URI.
 */
data class ArtifactOwner(
    val type: ArtifactOwnerType,
    val id: Long
) {
    init {
        require(id > 0L) { "ArtifactOwner id must be a persisted row id." }
    }
}

/**
 * The legacy locator columns ADR-3 mints refs for. Each owner type resolves exactly one artifact
 * [kind]; a record pairing the two differently is a programming error, not a data condition.
 */
enum class ArtifactOwnerType(val kind: ArtifactKind) {
    /** `DocumentEntity.fileUri`. */
    DOCUMENT_PDF(ArtifactKind.DOCUMENT_PDF),

    /** `DocumentEntity.thumbnailUri`. */
    DOCUMENT_THUMBNAIL(ArtifactKind.DOCUMENT_THUMBNAIL),

    /** `PendingScanSessionEntity`. */
    PENDING_SCAN_SESSION(ArtifactKind.STAGED_PDF),

    /** `DocumentOcrArtifactEntity`. */
    DOCUMENT_OCR_ARTIFACT(ArtifactKind.DOCUMENT_TEXT_ARTIFACT)
}

/**
 * One registry row.
 *
 * The invariants below hold for every in-memory record. Mapping a corrupt persisted row is the data
 * adapter's job (slice 4B): it either repairs the row or drops it, and never constructs a record it
 * cannot satisfy.
 */
data class ArtifactRecord(
    val ref: ArtifactRef,
    val state: ArtifactState,
    val legacyOwner: ArtifactOwner? = null,
    val updatedAtMillis: Long
) {
    init {
        require((state == ArtifactState.MIGRATION_PENDING) == (legacyOwner != null)) {
            "A back-reference exists exactly while the record is MIGRATION_PENDING."
        }
        require(legacyOwner == null || legacyOwner.type.kind == ref.kind) {
            "Owner type and artifact kind must agree."
        }
        require(state != ArtifactState.EXPIRED || ref.kind == ArtifactKind.STAGED_PDF) {
            "Only staging artifacts expire."
        }
    }

    val isPendingMigration: Boolean get() = state == ArtifactState.MIGRATION_PENDING

    /**
     * The record after materialisation (slice 4E): state flips to
     * [ArtifactState.REGISTERED] and the back-reference is dropped in the same step.
     */
    fun materialized(atMillis: Long): ArtifactRecord = copy(
        state = ArtifactState.REGISTERED,
        legacyOwner = null,
        updatedAtMillis = atMillis
    )
}
