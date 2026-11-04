package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Turns a document locator column into a path `SecureDocumentStore` can read.
 *
 * `SecureDocumentStore` still speaks paths, so a consumer that reads `documents.fileUri`,
 * `documents.thumbnailUri` or an OCR text-artifact column has to turn whatever the column holds into
 * a value that store understands. That translation belongs here rather than in the repository: no
 * consumer above the data layer classifies a column value.
 *
 * **A PDF, thumbnail or staged column resolves only a ref with a storage key** (D3 group 1). A
 * legacy path in one of them is treated as nothing stored: it is not read, and the D2 drain proved
 * none is left. A ref whose registry row is still `MIGRATION_PENDING` has no storage key and
 * resolves to `null` as well; the 26 → 27 escrow that once served it is no longer read. Deleting a
 * legacy file is not this class's business and is unchanged until D3 group 2.
 *
 * **Dispatcher.** Resolution is `suspend` because the registry lookup reads the database;
 * [ArtifactStoragePathResolver]'s registry owns the IO dispatcher for it. Classification alone is
 * pure string work.
 */
@Singleton
class DocumentArtifactPaths @Inject constructor(
    private val locators: LegacyArtifactLocatorResolver,
    private val storagePaths: ArtifactStoragePathResolver
) {

    /** The path `documents.fileUri` currently resolves to, or `null` when there is none. */
    suspend fun pdfPath(stored: String?): String? = pathOf(stored, ArtifactKind.DOCUMENT_PDF)

    /** The path `pending_scan_sessions.stagedPdfRef` currently resolves to, or `null`. */
    suspend fun stagedPdfPath(stored: String?): String? = pathOf(stored, ArtifactKind.STAGED_PDF)

    /** The path `documents.thumbnailUri` currently resolves to, or `null` when there is none. */
    suspend fun thumbnailPath(stored: String?): String? =
        pathOf(stored, ArtifactKind.DOCUMENT_THUMBNAIL)

    /**
     * The storage migration's view of `documents.fileUri` and `documents.thumbnailUri`, and nobody
     * else's: a legacy path stays the path it names. That migration compares and deletes by path,
     * and a row that still names a plaintext file must keep naming it, or the migration would treat
     * that file as nobody's. It goes with the migration in D3 group 3.
     */
    suspend fun storageMigrationPdfPath(stored: String?): String? =
        storageMigrationPathOf(stored, ArtifactKind.DOCUMENT_PDF)

    /** See [storageMigrationPdfPath]. */
    suspend fun storageMigrationThumbnailPath(stored: String?): String? =
        storageMigrationPathOf(stored, ArtifactKind.DOCUMENT_THUMBNAIL)

    private suspend fun storageMigrationPathOf(stored: String?, kind: ArtifactKind): String? =
        when (val locator = locators.classify(stored, kind)) {
            is ArtifactLocator.Legacy -> locator.value
            is ArtifactLocator.Ref -> storagePaths.pathOf(locator.ref)
            ArtifactLocator.Absent -> null
        }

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
     * live values (D1 F1) and pass through untouched. A ref that a registry row owns resolves to its
     * storage-key file, the same way as [pdfPath]; a `MIGRATION_PENDING` row has no storage key and
     * resolves to `null`. A ref shape no row owns is inline text. Without this the store would take
     * a ref for inline text and hand the ref string back as if it were the OCR layout.
     */
    suspend fun ocrTextValue(stored: String?): String? = when (
        val locator = locators.classify(stored, ArtifactKind.DOCUMENT_TEXT_ARTIFACT)
    ) {
        is ArtifactLocator.Legacy -> stored
        is ArtifactLocator.Ref -> if (storagePaths.hasRecord(locator.ref)) {
            storagePaths.pathOf(locator.ref)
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
            is ArtifactLocator.Ref -> storagePaths.pathOf(locator.ref)
            is ArtifactLocator.Legacy, ArtifactLocator.Absent -> null
        }
}
