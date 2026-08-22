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
    val id: String
) {
    init {
        require(id.isNotBlank()) { "ArtifactOwner id must be a persisted row key." }
    }

    constructor(type: ArtifactOwnerType, rowId: Long) : this(type, rowId.toString()) {
        require(rowId > 0L) { "ArtifactOwner id must be a persisted row id." }
    }
}

/**
 * The legacy locator columns ADR-3 mints refs for. One entry per `(table, column)` pair, because the
 * back-reference is `ownerType + ownerId` and nothing else: a row that owns two locators needs two
 * owner types to stay unambiguous. Each owner type resolves exactly one artifact [kind]; a record
 * pairing the two differently is a programming error, not a data condition.
 *
 * The [name] of each entry is persisted by the registry and is therefore part of the storage format.
 */
enum class ArtifactOwnerType(val kind: ArtifactKind) {
    /** `documents.fileUri`. */
    DOCUMENT_PDF(ArtifactKind.DOCUMENT_PDF),

    /** `documents.thumbnailUri`. */
    DOCUMENT_THUMBNAIL(ArtifactKind.DOCUMENT_THUMBNAIL),

    /** `pending_scan_sessions.stagedPdfRef`. */
    PENDING_SCAN_PDF(ArtifactKind.STAGED_PDF),

    /** `pending_scan_sessions.thumbnailRef`. */
    PENDING_SCAN_THUMBNAIL(ArtifactKind.DOCUMENT_THUMBNAIL),

    /** `document_ocr_artifacts.layoutJson`, when it holds a stored artifact rather than inline text. */
    DOCUMENT_OCR_LAYOUT(ArtifactKind.DOCUMENT_TEXT_ARTIFACT),

    /** `document_ocr_artifacts.extractedTextSnapshot`, same condition. */
    DOCUMENT_OCR_TEXT_SNAPSHOT(ArtifactKind.DOCUMENT_TEXT_ARTIFACT),

    /** `document_ocr_artifacts.qualitySummaryJson`, same condition. */
    DOCUMENT_OCR_QUALITY_SUMMARY(ArtifactKind.DOCUMENT_TEXT_ARTIFACT);

    companion object {
        fun fromNameOrNull(value: String?): ArtifactOwnerType? =
            entries.firstOrNull { it.name == value }
    }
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
    /** Opaque on-disk key. It is persisted by the registry and never derived on read. */
    val storageKey: String? = null,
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
    fun materialized(storageKey: String, atMillis: Long): ArtifactRecord = copy(
        state = ArtifactState.REGISTERED,
        storageKey = storageKey,
        legacyOwner = null,
        updatedAtMillis = atMillis
    )
}
