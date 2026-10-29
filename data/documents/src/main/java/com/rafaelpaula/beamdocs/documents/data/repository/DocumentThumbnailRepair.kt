package com.rafaelpaula.beamdocs.documents.data.repository

import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactPaths
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentPdfSelector
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfPurpose
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Re-renders missing and shared thumbnails of committed documents.
 *
 * A repair reads the row, renders for as long as rendering takes, and only then writes. Its write is
 * therefore a compare-and-set of the thumbnail column alone: a Save, rename or folder move that
 * landed meanwhile stays, and a thumbnail that changed meanwhile wins over the repair.
 *
 * The rendered file is the repair's until the row holds it. It is released when the row is known not
 * to hold it: a lost compare-and-set, or a failed or cancelled write after which the column reads
 * back as something else. When the outcome cannot be read back, the file is kept: an orphan costs
 * storage, a deleted file the row adopted costs the thumbnail. [SecureDocumentStore.deleteArtifact]
 * reports nothing, so a release is checked afterwards and a file that survived it is logged. Nothing
 * sweeps such a file later.
 */
internal class DocumentThumbnailRepair(
    private val dao: DocumentsDao,
    private val documentStore: SecureDocumentStore,
    private val artifactPaths: DocumentArtifactPaths,
    private val pdfSelector: DocumentPdfSelector,
    private val privacyLogger: PrivacyLogger
) {

    suspend fun repairAll(): Int {
        var repairCount = 0
        val repairedMissing = dao.getAllSnapshot().map { entity ->
            val repaired = repairMissing(entity)
            if (repaired !== entity) repairCount += 1
            repaired
        }
        repairCount += repairDuplicates(repairedMissing)
        return repairCount
    }

    private suspend fun repairMissing(entity: DocumentEntity): DocumentEntity {
        val thumbnailPath = artifactPaths.thumbnailPath(entity.thumbnailUri)
        if (!thumbnailPath.isNullOrBlank() && File(thumbnailPath).exists()) {
            return entity
        }
        val regenerated = regenerate(entity) ?: return entity
        return if (adopt(entity, regenerated)) entity.copy(thumbnailUri = regenerated) else entity
    }

    private suspend fun repairDuplicates(entities: List<DocumentEntity>): Int {
        val duplicateThumbnailUris = entities
            .mapNotNull { it.thumbnailUri?.takeIf { thumbnailUri -> thumbnailUri.isNotBlank() } }
            .groupingBy { it }
            .eachCount()
            .filterValues { count -> count > 1 }
            .keys

        if (duplicateThumbnailUris.isEmpty()) return 0

        var repairCount = 0
        entities.forEach { entity ->
            if (entity.thumbnailUri in duplicateThumbnailUris) {
                val refreshed = regenerate(entity) ?: return@forEach
                if (adopt(entity, refreshed)) repairCount += 1
            }
        }
        return repairCount
    }

    /** Writes [rendered] over the column value [entity] was read with; `false` when the row moved on. */
    private suspend fun adopt(entity: DocumentEntity, rendered: String): Boolean {
        val won = try {
            dao.replaceThumbnail(entity.id, expected = entity.thumbnailUri, thumbnailUri = rendered) == 1
        } catch (failure: Throwable) {
            withContext(NonCancellable) { releaseUnlessAdopted(entity.id, rendered) }
            throw failure
        }
        if (!won) release(rendered)
        return won
    }

    /** After a write whose outcome is unknown: releases [rendered] only if the row reads back without it. */
    private suspend fun releaseUnlessAdopted(id: Long, rendered: String) {
        val stored = try {
            dao.storedThumbnailLocator(id)
        } catch (_: Exception) {
            currentCoroutineContext().ensureActive()
            privacyLogger.warn(SafeErrorCode.of("thumbnail_repair_outcome_unknown"))
            return
        }
        if (stored != rendered) release(rendered)
    }

    private fun release(rendered: String) {
        documentStore.deleteArtifact(rendered)
        if (documentStore.exists(rendered)) {
            privacyLogger.error(SafeErrorCode.of("thumbnail_repair_release_failed"))
        }
    }

    /**
     * Regenerates the thumbnail of [entity] and returns the value its column should hold, or `null`
     * when nothing may be written. A column that already holds a ref is left alone: the artifact is
     * the materialiser's (slice 4E), and writing a path back would drop its identity.
     */
    private suspend fun regenerate(entity: DocumentEntity): String? {
        if (artifactPaths.isThumbnailRegistered(entity.thumbnailUri)) return null
        val pdfPath = artifactPaths.pdfPath(pdfSelector.storedPdf(entity, DocumentPdfPurpose.THUMBNAIL)) ?: return null
        if (!documentStore.exists(pdfPath)) return null
        return documentStore.generateThumbnail(pdfPath)
    }
}
