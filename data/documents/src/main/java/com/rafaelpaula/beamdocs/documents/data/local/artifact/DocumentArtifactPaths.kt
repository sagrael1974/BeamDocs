package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The document call sites' entry into dual-read (slice 4C).
 *
 * `SecureDocumentStore` still speaks paths, so a consumer that reads `documents.fileUri`,
 * `documents.thumbnailUri` or an OCR text-artifact column has to turn whatever the column holds into
 * a value that store understands. That translation is the
 * only thing that knows both shapes, and it belongs here rather than in the repository: no consumer
 * above the data layer classifies a column value, and slice 4F deletes this class together with the
 * columns instead of unpicking it from a repository.
 *
 * **During an upgrade a document column can still hold a legacy path**, because the 23 → 24
 * migration mints registry rows and leaves the columns alone. That path remains directly readable
 * until the materialiser rewrites the column to a ref. Either side of that rewrite resolves through
 * [ArtifactReadPathResolver], which owns the pending-then-materialised fallback for every ref reader
 * so this class and `RoomDocumentArtifactStore` cannot drift apart.
 *
 * **Dispatcher.** Resolution is `suspend` because the back-reference lookup reads the database;
 * [LegacyArtifactLocatorResolver] owns the IO dispatcher for it. Classification alone is pure string
 * work.
 */
@Singleton
class DocumentArtifactPaths @Inject constructor(
    private val locators: LegacyArtifactLocatorResolver,
    private val readPaths: ArtifactReadPathResolver
) {

    /** The path `documents.fileUri` currently resolves to, or `null` when there is none. */
    suspend fun pdfPath(stored: String?): String? = pathOf(stored, ArtifactKind.DOCUMENT_PDF)

    /** The path `pending_scan_sessions.stagedPdfRef` currently resolves to, or `null`. */
    suspend fun stagedPdfPath(stored: String?): String? = pathOf(stored, ArtifactKind.STAGED_PDF)

    /** The path `documents.thumbnailUri` currently resolves to, or `null` when there is none. */
    suspend fun thumbnailPath(stored: String?): String? =
        pathOf(stored, ArtifactKind.DOCUMENT_THUMBNAIL)

    /**
     * Whether the thumbnail column already holds a ref. A writer that would put a path back into
     * that column has to stop here: overwriting a ref with a path drops the artifact's identity.
     */
    fun isThumbnailRegistered(stored: String?): Boolean =
        isRegistered(stored, ArtifactKind.DOCUMENT_THUMBNAIL)

    /**
     * What an OCR text-artifact column — `document_ocr_artifacts.layoutJson` and its two siblings —
     * currently resolves to.
     *
     * These columns hold *either* a path to a stored artifact *or* the text inline, and
     * `SecureDocumentStore.readTextArtifact` tells the two apart by asking the filesystem. Both are
     * legacy values here and pass through untouched; only the ref shape is resolved, through the
     * same `MIGRATION_PENDING` back-reference as [pdfPath]. Without this the store would take a ref
     * for inline text and hand the ref string back as if it were the OCR layout.
     *
     * `document_ocr_derived_caches` holds three columns of the same kind and is deliberately *not*
     * covered: slice 4B minted no refs for it, so its columns can only ever hold legacy values.
     */
    suspend fun ocrTextValue(stored: String?): String? = when (
        val locator = locators.classify(stored, ArtifactKind.DOCUMENT_TEXT_ARTIFACT)
    ) {
        is ArtifactLocator.Legacy -> stored
        is ArtifactLocator.Ref -> if (readPaths.hasRecord(locator.ref)) {
            readPaths.readPathOf(locator.ref)
        } else {
            stored
        }
        ArtifactLocator.Absent -> null
    }

    /** The same guard as [isThumbnailRegistered], for `documents.fileUri`. */
    fun isPdfRegistered(stored: String?): Boolean =
        isRegistered(stored, ArtifactKind.DOCUMENT_PDF)

    private fun isRegistered(stored: String?, kind: ArtifactKind): Boolean =
        locators.classify(stored, kind) is ArtifactLocator.Ref

    private suspend fun pathOf(stored: String?, kind: ArtifactKind): String? =
        when (val locator = locators.classify(stored, kind)) {
            // The owner column still contains the path until its registry row is materialised.
            // Returning null here made every pre-upgrade document look deleted after the 23 → 24 update.
            is ArtifactLocator.Legacy -> locator.value
            is ArtifactLocator.Ref -> readPaths.readPathOf(locator.ref)
            ArtifactLocator.Absent -> null
        }
}
