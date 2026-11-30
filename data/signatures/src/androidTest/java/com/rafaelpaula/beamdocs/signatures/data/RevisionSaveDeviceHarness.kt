package com.rafaelpaula.beamdocs.signatures.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.PdfFileManager
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.SecureTextArtifactKind
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRestoreResult
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem
import com.rafaelpaula.beamdocs.core.platform.signatures.SignatureSource
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.data.artifact.CommittedRevision
import com.rafaelpaula.beamdocs.documents.data.artifact.CommittedRevisionRead
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentRevisionOutcome
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentRevisionOutput
import com.rafaelpaula.beamdocs.documents.data.artifact.RevisionSignature
import com.rafaelpaula.beamdocs.documents.domain.model.LatestScanSummary
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfAccess
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfPurpose
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfReadResult
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRevisionSnapshot
import com.rafaelpaula.beamdocs.documents.domain.repository.SelectedDocumentPdf
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableDocumentElements
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableDocumentElementsCodec
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionElement
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionLoadOutcome
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionSaveOutcome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.time.Clock

/**
 * The production revision save on a device: [DocumentRevisionSigningRepository] over the real
 * [PdfRevisionRenderer], [SourcePdfStamper], overlay, raster and [PageLayoutPdfWriter]. Only the
 * edges are local: the source file, the committed revision, a plaintext output directory and a
 * publisher that adopts the rendered files. Every save checks the source stays byte for byte.
 */
internal class RevisionSaveDeviceHarness(context: Context, private val directory: File) {

    private val dispatchers = CoroutineDispatchers(Dispatchers.Main, Dispatchers.IO, Dispatchers.Default)
    private val logger = PrivacyLogger()
    private val pdfFiles = PdfFileManager(context, logger, Clock.systemUTC())
    val outputDirectory = File(directory, "out").apply { mkdirs() }
    private val thumbnails = mutableListOf<File>()

    private lateinit var source: File
    private var document = DocumentItem(id = DOCUMENT_ID, fileName = "synthetic.pdf", fileUri = "", thumbnailUri = null, createdAt = 1, pageCount = 0)
    var committed = CommittedRevision(0, SOURCE, null, null, null)
        private set

    /** The published revisions: output PDF, its thumbnail and the payload the commit stored. */
    val published = mutableListOf<Published>()

    private val overlay = OverlaySigningStrategy(PdfBoxInitializer(context, logger), dispatchers)
    private val stamper = SourcePdfStamper(
        documentStore = Store(),
        stampBitmapLoader = StampBitmapLoader(Signatures(), TextStampRenderer(dispatchers)),
        overlaySigningStrategy = overlay,
        rasterSigningStrategy = RasterSigningStrategy(dispatchers),
        pageLayoutPdfWriter = PageLayoutPdfWriter(PdfBoxInitializer(context, logger), overlay, dispatchers),
        privacyLogger = logger
    )
    private val repository = DocumentRevisionSigningRepository(
        documentsRepository = Documents(),
        revisions = { CommittedRevisionRead.Read(committed.copyPayload()) },
        renderer = PdfRevisionRenderer(Access(), stamper, Store(), logger, dispatchers),
        publisher = { request ->
            val output = request.output as DocumentRevisionOutput.Edited
            val revision = request.expectedRevision + 1
            val snapshot = SNAPSHOT.takeIf { output.signature != RevisionSignature.None }
            val payload = requireNotNull(output.payload(revision, snapshot)) { "payload must encode" }
            // The save zeroes its PNG after publishing; the commit keeps what it wrote, as the store does.
            val png = (output.signature as? RevisionSignature.New)?.pngBytes?.copyOf() ?: committed.signaturePng
            published += Published(File(output.currentPdfSourcePath), output.thumbnailSourcePath?.let(::File), payload)
            committed = CommittedRevision(revision, SOURCE, payload, snapshot ?: committed.signature, png)
            DocumentRevisionOutcome.Committed(revision)
        },
        savedSignatures = Signatures(),
        privacyLogger = logger
    )

    /** Starts a document whose immutable source is [pdf]; nothing is committed yet. */
    fun open(pdf: File, pageCount: Int) {
        source = pdf
        document = document.copy(pageCount = pageCount)
        committed = CommittedRevision(0, SOURCE, null, null, null)
    }

    /** Reopens the committed revision as Fill does. */
    suspend fun load(): RevisionLoadOutcome = repository.loadRevision(DOCUMENT_ID)

    suspend fun save(layout: PageLayout, elements: List<RevisionElement>): RevisionSaveOutcome {
        val before = sha256(source)
        val outcome = repository.saveRevision(DOCUMENT_ID, committed.revision, layout, elements)
        assertArrayEquals("the source stays byte for byte", before, sha256(source))
        return outcome
    }

    fun payloadOf(published: Published, revision: Long): EditableDocumentElements =
        requireNotNull(EditableDocumentElementsCodec.decode(published.payload.copyOf(), SOURCE, revision, document.pageCount))

    fun cleanUp() {
        thumbnails.forEach(File::delete)
        directory.deleteRecursively()
    }

    class Published(val pdf: File, val thumbnail: File?, val payload: ByteArray)

    /** Each read decrypts anew: fresh payload and signature arrays the caller owns and wipes. */
    private fun CommittedRevision.copyPayload() =
        CommittedRevision(revision, source, elements?.copyOf(), signature, signaturePng?.copyOf())

    private fun sha256(file: File): ByteArray = MessageDigest.getInstance("SHA-256").digest(file.readBytes())

    private inner class Access : DocumentPdfAccess {
        override suspend fun <T> withPdf(
            documentId: Long,
            purpose: DocumentPdfPurpose,
            block: suspend (File) -> T
        ): DocumentPdfReadResult<T> {
            assertEquals("a revision renders from the raw source", DocumentPdfPurpose.EDITOR, purpose)
            return DocumentPdfReadResult.Read(block(source))
        }

        override suspend fun select(documentId: Long, purpose: DocumentPdfPurpose): SelectedDocumentPdf? = unsupported()
        override suspend fun revisionSnapshot(documentId: Long): DocumentRevisionSnapshot? = unsupported()
        override suspend fun pdfPath(documentId: Long, purpose: DocumentPdfPurpose): String? = unsupported()
    }

    private inner class Store : SecureDocumentStore {
        override fun createDocumentFile(fileName: String): File = File.createTempFile("revision_", ".pdf", outputDirectory)
        override fun validatePdf(pdfPath: String): PdfValidationResult = pdfFiles.validatePdfFile(pdfPath)
        override fun generateThumbnail(pdfPath: String): String? =
            pdfFiles.generateThumbnail(pdfPath)?.also { thumbnails += File(it) }
        override fun deleteArtifact(path: String): Boolean = File(path).let { it.delete() || !it.exists() }

        override fun savePdf(sourceUri: OperationalUri, fileName: String): String? = unsupported()
        override fun <T> withReadablePdf(pdfPath: String, purpose: ReadablePdfPurpose, block: (File) -> T): T? = unsupported()
        override suspend fun <T> withReadablePdfSuspending(
            pdfPath: String,
            purpose: ReadablePdfPurpose,
            block: suspend (File) -> T
        ): T? = unsupported()
        override fun createShareablePdfCopy(pdfPath: String, purpose: ReadablePdfPurpose): File? = unsupported()
        override fun isSecurePath(path: String): Boolean = unsupported()
        override fun exists(path: String): Boolean = unsupported()
        override fun saveTextArtifact(documentId: Long, kind: SecureTextArtifactKind, text: String): String? = unsupported()
        override fun readTextArtifact(ref: String?): String? = unsupported()
        override fun deleteTextArtifact(ref: String?): Boolean = unsupported()
    }

    private inner class Documents : DocumentQueries {
        override suspend fun getDocument(id: Long): DocumentItem? = document.takeIf { id == DOCUMENT_ID }

        override fun getDocuments(): Flow<List<DocumentItem>> = unsupported()
        override fun getRecentDocuments(limit: Int): Flow<List<DocumentItem>> = unsupported()
        override fun getDocumentCount(): Flow<Int> = unsupported()
        override fun observeUnfiledCount(): Flow<Int> = unsupported()
        override fun observeLatestScan(): Flow<LatestScanSummary?> = unsupported()
        override suspend fun getDocumentSnapshot(id: Long, resolveReadableThumbnail: Boolean): DocumentItem? = unsupported()
        override fun getDocumentFlow(id: Long, resolveReadableThumbnail: Boolean): Flow<DocumentItem?> = unsupported()
        override suspend fun resolveReadableThumbnail(thumbnailRef: String?): String? = unsupported()
        override suspend fun getDocumentCountByFolder(folderId: Long): Int = unsupported()
    }

    private class Signatures : SavedSignatureRepository {
        override val savedSignatureFlow: Flow<SignatureItem?> get() = unsupported()
        override suspend fun loadSignatureBytes(ref: String): ByteArray? = SIGNATURE_PNG.takeIf { ref == SIGNATURE_REF }?.copyOf()

        override suspend fun getDefaultSignature(): SignatureItem? = unsupported()
        override suspend fun saveAsDefault(source: SignatureSource): SignatureItem? = unsupported()
        override suspend fun prepareTransient(source: SignatureSource): SignatureItem? = unsupported()
        override suspend fun promoteToDefault(transient: SignatureItem): SignatureItem? = unsupported()
        override suspend fun deleteDefaultSignature() = unsupported()
        override suspend fun clearTransient() = unsupported()
        override suspend fun restoreDefaultIfAbsent(png: ByteArray): SavedSignatureRestoreResult = unsupported()
    }

    companion object {
        const val DOCUMENT_ID = 41L
        const val SIGNATURE_REF = "synthetic-signature"
        const val SIGNATURE_WIDTH = 240
        const val SIGNATURE_HEIGHT = 80
        val SOURCE = DocumentPdfRef(ArtifactId("00000000-0000-4000-8000-0000000000a1"))
        val SNAPSHOT = DocumentThumbnailRef(ArtifactId("00000000-0000-4000-8000-0000000000a2"))

        /** Left half blue, right half green: the colours show position and orientation in a render. */
        val SIGNATURE_PNG: ByteArray by lazy {
            val bitmap = Bitmap.createBitmap(SIGNATURE_WIDTH, SIGNATURE_HEIGHT, Bitmap.Config.ARGB_8888)
            for (x in 0 until SIGNATURE_WIDTH) {
                val color = if (x < SIGNATURE_WIDTH / 2) Color.rgb(20, 20, 220) else Color.rgb(20, 180, 20)
                for (y in 0 until SIGNATURE_HEIGHT) bitmap.setPixel(x, y, color)
            }
            ByteArrayOutputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                bitmap.recycle()
                out.toByteArray()
            }
        }

        private fun unsupported(): Nothing = throw UnsupportedOperationException()
    }
}
