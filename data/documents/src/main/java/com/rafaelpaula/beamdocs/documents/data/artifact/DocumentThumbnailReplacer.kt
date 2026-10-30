package com.rafaelpaula.beamdocs.documents.data.artifact

import com.rafaelpaula.beamdocs.core.file.LegacyDeletionIntentStore
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalRecovery
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyArtifactDeletionRecovery
import com.rafaelpaula.beamdocs.documents.domain.migration.ArtifactMaterializationScheduler
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * Puts a freshly rendered thumbnail on a row under a new ref, and retires the file it replaces.
 *
 * The write is a compare-and-set of the thumbnail column alone, so a Save, rename or folder move
 * that landed during the render stays, and a thumbnail that changed meanwhile wins. The bytes go
 * through [DocumentArtifactCommitter], like every other thumbnail a document gets.
 *
 * **The old file goes through [ArtifactRetirement].** A column value can name a readable image in
 * the first plaintext directory, so a best-effort delete after the commit is not enough: a process
 * death in between would leave a document image that nothing names. The intent lands in the
 * transaction that drops the reference, and recovery removes the file after its last owner. A file
 * another document still names stays.
 *
 * **The rendered file is this class's until the commit has taken it.** The committer only removes
 * its sources after a commit, so every exit that did not write the row releases it here.
 *
 * Room can commit and still report the caller's cancellation on the way out, and the committer
 * checks for cancellation after its commit as well. A cancellation after a write that ran therefore
 * finishes the retirement: discarding the payload of a published intent would let recovery close it
 * as `Missing` with the file still on disk.
 */
@Singleton
class DocumentThumbnailReplacer internal constructor(
    private val artifacts: DocumentArtifactCommitter,
    private val rows: DocumentThumbnailRows,
    private val documentStore: SecureDocumentStore,
    private val retirement: ArtifactRetirement,
    private val privacyLogger: PrivacyLogger = PrivacyLogger()
) {

    @Inject
    constructor(
        artifacts: DocumentArtifactCommitter,
        rows: DocumentThumbnailRows,
        documentStore: SecureDocumentStore,
        intentStore: LegacyDeletionIntentStore,
        journalRecovery: ArtifactCommitJournalRecovery,
        legacyRecovery: LegacyArtifactDeletionRecovery,
        readers: ArtifactReaderGate,
        materialization: ArtifactMaterializationScheduler
    ) : this(
        artifacts = artifacts,
        rows = rows,
        documentStore = documentStore,
        retirement = ArtifactRetirement(intentStore, journalRecovery, legacyRecovery, readers, materialization) {
            UUID.randomUUID().toString()
        }
    )

    /**
     * Writes [rendered] over the thumbnail column [row] was read with. `false` when the row keeps
     * what it holds: it moved on, the bytes could not be copied, or the old file's intent could not
     * be prepared. A failure of the database itself travels on, after the same cleanup.
     */
    suspend fun replace(row: DocumentEntity, rendered: String): Boolean {
        val plan = try {
            retirement.plan(typedArtifacts = emptyList(), legacyArtifacts = listOfNotNull(rows.legacyThumbnailOf(row)))
        } catch (_: LegacyDeletionIntentUnavailableException) {
            release(rendered)
            return false
        } catch (failure: Throwable) {
            release(rendered)
            throw failure
        }

        var written = false
        val result = try {
            artifacts.commitThumbnail(rendered) { encodedRef ->
                written = rows.replaceWithinTransaction(row, checkNotNull(encodedRef), plan)
                // A non-null value means commit, so a lost compare-and-set has to answer null.
                written.takeIf { it }
            }
        } catch (failure: Throwable) {
            if (written && failure is CancellationException) finish(plan) else takeBack(plan, rendered)
            throw failure
        }

        return when (result) {
            is DocumentCommitResult.Committed -> {
                finish(plan)
                true
            }
            is DocumentCommitResult.Failed -> {
                takeBack(plan, rendered)
                false
            }
        }
    }

    private suspend fun finish(plan: ArtifactRetirementPlan) = withContext(NonCancellable) {
        retirement.runPendingLegacy(listOf(plan))
    }

    private suspend fun takeBack(plan: ArtifactRetirementPlan, rendered: String) {
        retirement.discard(listOf(plan))
        release(rendered)
    }

    private suspend fun release(rendered: String) = withContext(NonCancellable) {
        documentStore.deleteArtifact(rendered)
        if (documentStore.exists(rendered)) {
            privacyLogger.error(SafeErrorCode.of("thumbnail_repair_release_failed"))
        }
    }
}

/** The row half of a thumbnail replacement. [replaceWithinTransaction] runs in the commit's transaction. */
interface DocumentThumbnailRows {
    /** The file the thumbnail column of [row] names by path, or `null` when it names none. */
    suspend fun legacyThumbnailOf(row: DocumentEntity): LegacyArtifactTarget?

    /** `false` when the column no longer holds what [row] was read with; nothing is written then. */
    suspend fun replaceWithinTransaction(
        row: DocumentEntity,
        encodedRef: String,
        retirement: ArtifactRetirementPlan
    ): Boolean
}
