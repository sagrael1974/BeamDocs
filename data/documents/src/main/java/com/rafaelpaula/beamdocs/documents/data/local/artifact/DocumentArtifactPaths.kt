package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The document call sites' entry into dual-read (slice 4C).
 *
 * `SecureDocumentStore` still speaks paths, so a consumer that reads `documents.fileUri` or
 * `documents.thumbnailUri` has to turn whatever the column holds into one. That translation is the
 * only thing that knows both shapes, and it belongs here rather than in the repository: no consumer
 * above the data layer classifies a column value, and slice 4F deletes this class together with the
 * columns instead of unpicking it from a repository.
 *
 * **Today every document column still holds a legacy path**, because nothing writes refs into them
 * yet — the 23 → 24 migration mints registry rows and leaves the columns alone. The ref branch is
 * therefore reachable only once the materialiser of slice 4E rewrites a column, and it resolves
 * through the `MIGRATION_PENDING` back-reference for exactly as long as that row is pending. A
 * materialised artifact has no legacy locator left, so it resolves to `null` here until 4E plugs
 * `DocumentArtifactStore` in; that is the hole 4E fills, and it cannot be hit before 4E exists.
 *
 * **Dispatcher.** Resolution is `suspend` because the back-reference lookup reads the database;
 * [LegacyArtifactLocatorResolver] owns the IO dispatcher for it. Classification alone is pure string
 * work.
 */
@Singleton
class DocumentArtifactPaths @Inject constructor(
    private val locators: LegacyArtifactLocatorResolver
) {

    /** The path `documents.fileUri` currently resolves to, or `null` when there is none. */
    suspend fun pdfPath(stored: String?): String? = pathOf(stored, ArtifactKind.DOCUMENT_PDF)

    /** The path `documents.thumbnailUri` currently resolves to, or `null` when there is none. */
    suspend fun thumbnailPath(stored: String?): String? =
        pathOf(stored, ArtifactKind.DOCUMENT_THUMBNAIL)

    /**
     * Whether the thumbnail column already holds a ref. A writer that would put a path back into
     * that column has to stop here: overwriting a ref with a path drops the artifact's identity.
     */
    fun isThumbnailRegistered(stored: String?): Boolean =
        isRegistered(stored, ArtifactKind.DOCUMENT_THUMBNAIL)

    /** The same guard as [isThumbnailRegistered], for `documents.fileUri`. */
    fun isPdfRegistered(stored: String?): Boolean =
        isRegistered(stored, ArtifactKind.DOCUMENT_PDF)

    private fun isRegistered(stored: String?, kind: ArtifactKind): Boolean =
        locators.classify(stored, kind) is ArtifactLocator.Ref

    private suspend fun pathOf(stored: String?, kind: ArtifactKind): String? =
        when (val locator = locators.classify(stored, kind)) {
            is ArtifactLocator.Legacy -> locator.value
            is ArtifactLocator.Ref -> locators.legacyValueOf(locator.ref)
            ArtifactLocator.Absent -> null
        }
}
