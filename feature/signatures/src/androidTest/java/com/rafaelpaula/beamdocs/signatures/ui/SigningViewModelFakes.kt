package com.rafaelpaula.beamdocs.signatures.ui

import com.rafaelpaula.beamdocs.core.platform.StringResourceProvider
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRestoreResult
import com.rafaelpaula.beamdocs.core.platform.signatures.SignatureSource
import com.rafaelpaula.beamdocs.documents.domain.model.LatestScanSummary
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerOutput
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerOutputCleaner
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerOutputCleanup
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionElement
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionLoadOutcome
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionSaveOutcome
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureFieldSuggestion
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePagePreview
import com.rafaelpaula.beamdocs.signatures.domain.render.TextStampMeasurer
import com.rafaelpaula.beamdocs.signatures.domain.render.TextStampPreviewRenderer
import com.rafaelpaula.beamdocs.signatures.domain.repository.DocumentRevisionRepository
import com.rafaelpaula.beamdocs.signatures.domain.repository.PdfSigningRepository
import com.rafaelpaula.beamdocs.signatures.usecase.DetectSignatureFieldUseCase
import com.rafaelpaula.beamdocs.signatures.usecase.LoadSigningSessionUseCase
import com.rafaelpaula.beamdocs.signatures.usecase.SaveDocumentRevisionUseCase
import com.rafaelpaula.beamdocs.signatures.usecase.SelectSigningSignatureUseCase
import com.rafaelpaula.beamdocs.signatures.usecase.TextStampImageUseCase
import java.time.Clock
import kotlinx.coroutines.flow.Flow

/**
 * A production [SignDocumentViewModel] over explicit fakes, for device tests that drive the real
 * session binding. Only [signatures] records anything; every other dependency fails loudly if
 * the test reaches it, so a test cannot pass by touching a path it did not mean to.
 */
internal fun fakeSignDocumentViewModel(signatures: SavedSignatureRepository): SignDocumentViewModel {
    val documents = UnsupportedDocumentQueries()
    val pdfSigning = UnsupportedPdfSigningRepository()
    val revisions = UnsupportedDocumentRevisionRepository()
    return SignDocumentViewModel(
        loadSigningSessionUseCase = LoadSigningSessionUseCase(documents, signatures, pdfSigning, revisions),
        detectSignatureFieldUseCase = DetectSignatureFieldUseCase(pdfSigning),
        selectSigningSignatureUseCase = SelectSigningSignatureUseCase(signatures, UnsupportedScannerOutputCleaner()),
        saveDocumentRevisionUseCase = SaveDocumentRevisionUseCase(revisions),
        savedSignatureRepository = signatures,
        stringResourceProvider = UnsupportedStringResourceProvider(),
        textStampImages = TextStampImageUseCase(
            measurer = TextStampMeasurer { unsupported() },
            previewRenderer = TextStampPreviewRenderer { unsupported() }
        ),
        clock = Clock.systemUTC()
    )
}

/** Records every signature the session tries to import; reading anything else is unsupported. */
internal class RecordingSavedSignatureRepository : SavedSignatureRepository {
    val imports = mutableListOf<SignatureSource>()

    override val savedSignatureFlow: Flow<SignatureItem?> get() = unsupported()
    override suspend fun getDefaultSignature(): SignatureItem? = unsupported()
    override suspend fun loadSignatureBytes(ref: String): ByteArray? = unsupported()
    override suspend fun saveAsDefault(source: SignatureSource): SignatureItem? {
        imports += source
        return null
    }
    override suspend fun prepareTransient(source: SignatureSource): SignatureItem? {
        imports += source
        return null
    }
    override suspend fun promoteToDefault(transient: SignatureItem): SignatureItem? = unsupported()
    override suspend fun deleteDefaultSignature() = unsupported()
    override suspend fun clearTransient() = unsupported()
    override suspend fun restoreDefaultIfAbsent(png: ByteArray): SavedSignatureRestoreResult = unsupported()
}

private class UnsupportedDocumentQueries : DocumentQueries {
    override fun getDocuments(): Flow<List<DocumentItem>> = unsupported()
    override fun getRecentDocuments(limit: Int): Flow<List<DocumentItem>> = unsupported()
    override fun getDocumentCount(): Flow<Int> = unsupported()
    override fun observeUnfiledCount(): Flow<Int> = unsupported()
    override fun observeLatestScan(): Flow<LatestScanSummary?> = unsupported()
    override suspend fun getDocument(id: Long): DocumentItem? = unsupported()
    override suspend fun getDocumentSnapshot(id: Long, resolveReadableThumbnail: Boolean): DocumentItem? =
        unsupported()
    override fun getDocumentFlow(id: Long, resolveReadableThumbnail: Boolean): Flow<DocumentItem?> = unsupported()
    override suspend fun resolveReadableThumbnail(thumbnailRef: String?): String? = unsupported()
    override suspend fun getDocumentCountByFolder(folderId: Long): Int = unsupported()
}

private class UnsupportedPdfSigningRepository : PdfSigningRepository {
    override suspend fun renderPage(documentId: Long, pageIndex: Int, targetWidth: Int): SignaturePagePreview? =
        unsupported()
    override suspend fun findSignatureField(pagePreview: SignaturePagePreview): SignatureFieldSuggestion? =
        unsupported()
}

private class UnsupportedDocumentRevisionRepository : DocumentRevisionRepository {
    override suspend fun loadRevision(documentId: Long): RevisionLoadOutcome = unsupported()
    override suspend fun saveRevision(
        documentId: Long,
        expectedRevision: Long,
        layout: PageLayout,
        elements: List<RevisionElement>
    ): RevisionSaveOutcome = unsupported()
}

private class UnsupportedScannerOutputCleaner : ScannerOutputCleaner {
    override suspend fun discard(output: ScannerOutput): ScannerOutputCleanup = unsupported()
}

private class UnsupportedStringResourceProvider : StringResourceProvider {
    override fun getString(resId: Int): String = unsupported()
    override fun getString(resId: Int, vararg formatArgs: Any): String = unsupported()
}

private fun unsupported(): Nothing = throw UnsupportedOperationException("Not used by this test")
