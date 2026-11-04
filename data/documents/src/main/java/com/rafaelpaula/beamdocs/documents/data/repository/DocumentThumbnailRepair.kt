package com.rafaelpaula.beamdocs.documents.data.repository

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentThumbnailReplacer
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactPaths
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentPdfSelector
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfPurpose
import com.rafaelpaula.beamdocs.documents.domain.usecase.DocumentThumbnailRepairer
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Moves every thumbnail that is missing or still named by a path onto a fresh ref.
 *
 * A thumbnail can always be rendered again, so a path-shaped column is treated like a missing one:
 * that is what lets `documents.thumbnailUri` drain, because nothing else ever mints a thumbnail ref.
 * A column that already holds a ref is left alone, even when its file is gone: the artifact is the
 * registry's. [DocumentThumbnailReplacer] owns the write, the old file and the rendered file.
 *
 * **A row whose PDF is still a path is not converted.** `isRegistryOwned` is true for either column,
 * so a thumbnail ref would take the row out of the storage migration while its PDF may still be
 * plaintext. Selecting the source mints the PDF's pending ref instead, the materializer moves the
 * PDF, and a later run converts the thumbnail.
 *
 * **Dispatcher:** [CoroutineDispatchers.io] for the render and the file checks.
 */
@Singleton
class DocumentThumbnailRepair @Inject constructor(
    private val dao: DocumentsDao,
    private val documentStore: SecureDocumentStore,
    private val artifactPaths: DocumentArtifactPaths,
    private val pdfSelector: DocumentPdfSelector,
    private val replacer: DocumentThumbnailReplacer,
    private val dispatchers: CoroutineDispatchers
) : DocumentThumbnailRepairer {

    override suspend fun repairAll(): Int = withContext(dispatchers.io) {
        dao.getAllSnapshot().count { entity -> repair(entity) }
    }

    private suspend fun repair(entity: DocumentEntity): Boolean {
        if (artifactPaths.isThumbnailRegistered(entity.thumbnailUri)) return false
        if (!artifactPaths.isPdfRegistered(pdfSelector.storedPdf(entity, DocumentPdfPurpose.ORIGINAL_PREVIEW))) {
            pdfSelector.select(entity, DocumentPdfPurpose.ORIGINAL_PREVIEW)
            return false
        }
        val rendered = render(entity) ?: return false
        return replacer.replace(entity, rendered)
    }

    private suspend fun render(entity: DocumentEntity): String? {
        val pdfPath = artifactPaths.pdfPath(pdfSelector.storedPdf(entity, DocumentPdfPurpose.THUMBNAIL)) ?: return null
        if (!documentStore.exists(pdfPath)) return null
        return documentStore.generateThumbnail(pdfPath)
    }
}
