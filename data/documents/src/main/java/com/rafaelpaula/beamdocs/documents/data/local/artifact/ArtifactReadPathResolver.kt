package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactRef
import com.rafaelpaula.beamdocs.core.common.runCatchingNonSuspending
import com.rafaelpaula.beamdocs.documents.domain.migration.ArtifactMaterializationScheduler
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Resolves a ref to a readable path for the duration of the dual-read window (slice 4B/4E).
 *
 * `ArtifactStoragePathResolver` only knows materialised records, so before this class every
 * ref-based read of a `MIGRATION_PENDING` row failed — which is every row the 23 → 24 migration
 * minted. The fallback order is the one [DocumentArtifactPaths] already uses: a materialised record
 * has no legacy locator left, so asking the legacy side first can never shadow a materialised file.
 *
 * **A read never migrates.** Serving the legacy file copies nothing, deletes nothing and writes no
 * registry state; a missing legacy file resolves to `null` and leaves the record `MIGRATION_PENDING`
 * so that OCR, the document list and the detail screen stay pure readers. `MIGRATION_PENDING` →
 * `MISSING` is [ArtifactMaterializer]'s call alone, and so is the copy behind `markMaterialized`.
 *
 * What a legacy hit does do is [ArtifactMaterializationScheduler.enqueue] the pass that resolves it,
 * so the pending set actually drains and `hasPendingMigrations()` can reach `false`. That is
 * fire-and-forget and **best effort**: it does not wait for the worker, it does not change what
 * this read returns, and a scheduler that throws must not fail a document whose file was found.
 * The throwable is swallowed unexamined — it is never logged, because anything it carries could
 * name an artifact. The next legacy read enqueues again. `ExistingWorkPolicy.KEEP` in the
 * scheduler collapses the repeat calls a list scroll produces.
 *
 * **Dispatcher.** [LegacyArtifactLocatorResolver] and [ArtifactStoragePathResolver] each own the
 * repository IO dispatcher for their own lookup; this class adds no IO of its own.
 */
@Singleton
class ArtifactReadPathResolver @Inject constructor(
    private val locators: LegacyArtifactLocatorResolver,
    private val materializedPaths: ArtifactStoragePathResolver,
    private val materialization: ArtifactMaterializationScheduler
) {

    /** A ref-shaped OCR value is content only when no registry row owns it. */
    suspend fun hasRecord(ref: ArtifactRef): Boolean = materializedPaths.hasRecord(ref)

    /** The path [ref] currently reads from, or `null` when neither side can locate it. */
    suspend fun readPathOf(ref: ArtifactRef): String? {
        val legacy = locators.legacyValueOf(ref)
        if (legacy != null) {
            runCatchingNonSuspending { materialization.enqueue() }
            return legacy
        }
        return materializedPaths.pathOf(ref)
    }
}
