package com.rafaelpaula.beamdocs.core.file

import android.content.Context
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.Constants.DOCUMENTS_DIR
import com.rafaelpaula.beamdocs.core.privacy.DocumentRef
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import java.util.ArrayList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * A document the share, open-with and print paths can work on.
 *
 * [pdfPath] is the file the data layer resolved for this document, never a stored column value:
 * everything here treats it as a path on disk, so a caller that only holds a column has nothing to
 * share (slice 4C-4).
 *
 * [displayName] is the title the document list shows, already resolved by the caller; storage
 * never decides it. [PdfExportFileNamePolicy] turns it into the name a recipient sees.
 */
data class ShareableDocument(
    val id: Long,
    val fileName: String,
    val displayName: String,
    val pdfPath: String
) {
    override fun toString(): String = "ShareableDocument(documentRef=${DocumentRef.fromId(id)})"
}

class ShareDocumentKey internal constructor(
    internal val documentId: Long,
    internal val pdfPath: String,
    internal val fileName: String,
    internal val displayName: String
) {
    override fun equals(other: Any?): Boolean =
        other is ShareDocumentKey &&
            documentId == other.documentId &&
            pdfPath == other.pdfPath &&
            fileName == other.fileName &&
            displayName == other.displayName

    override fun hashCode(): Int {
        var result = documentId.hashCode()
        result = 31 * result + pdfPath.hashCode()
        result = 31 * result + fileName.hashCode()
        result = 31 * result + displayName.hashCode()
        return result
    }

    override fun toString(): String = "ShareDocumentKey(documentRef=${DocumentRef.fromId(documentId)})"

    companion object {
        fun from(document: ShareableDocument): ShareDocumentKey =
            ShareDocumentKey(
                documentId = document.id,
                pdfPath = document.pdfPath,
                fileName = document.fileName,
                displayName = document.displayName
            )
    }
}

sealed interface SharePreparationState {
    data object Idle : SharePreparationState
    data object Preparing : SharePreparationState
    data class Ready(val documentKey: ShareDocumentKey, val isFastPath: Boolean) : SharePreparationState
    data class Failed(val documentKey: ShareDocumentKey) : SharePreparationState
}

@Singleton
class ShareManager internal constructor(
    private val context: Context,
    private val documentStore: SecureDocumentStore,
    private val privacyLogger: PrivacyLogger = PrivacyLogger(),
    private val ioDispatcher: CoroutineDispatcher,
    private val clock: () -> Long = System::currentTimeMillis,
    private val contentUriFactory: (File) -> Uri? = { file ->
        FileProvider.getUriForFile(
            context,
            "${context.packageName}.provider",
            file
        )
    },
    private val sendIntentFactory: (
        mimeType: String,
        streamUri: Uri,
        subject: String,
        grantFlags: Int
    ) -> Intent = { mimeType, streamUri, subject, grantFlags ->
        Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, streamUri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            clipData = ClipData.newUri(context.contentResolver, PDF_CLIP_LABEL, streamUri)
            addFlags(grantFlags)
        }
    },
    private val bulkShareIntentFactory: (
        streamUris: ArrayList<Uri>,
        grantFlags: Int
    ) -> Intent = { streamUris, grantFlags ->
        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = PDF_MIME_TYPE
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, streamUris)
            clipData = streamUris.firstOrNull()?.let { first ->
                ClipData(PDF_CLIP_LABEL, arrayOf(PDF_MIME_TYPE), ClipData.Item(first)).apply {
                    streamUris.drop(1).forEach { uri -> addItem(ClipData.Item(uri)) }
                }
            }
            addFlags(grantFlags)
        }
    },
    private val viewIntentFactory: (
        streamUri: Uri,
        grantFlags: Int
    ) -> Intent = { streamUri, grantFlags ->
        Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(streamUri, PDF_MIME_TYPE)
            clipData = ClipData.newUri(context.contentResolver, PDF_CLIP_LABEL, streamUri)
            addFlags(grantFlags)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
) {
    @Inject
    constructor(
        @ApplicationContext context: Context,
        documentStore: SecureDocumentStore,
        privacyLogger: PrivacyLogger,
        dispatchers: CoroutineDispatchers
    ) : this(
        context = context,
        documentStore = documentStore,
        privacyLogger = privacyLogger,
        ioDispatcher = dispatchers.io
    )

    private val stateLock = Any()
    private val preparedShares = mutableMapOf<ShareDocumentKey, PreparedShare>()
    private val inFlightPreparations = mutableMapOf<ShareDocumentKey, Deferred<Result<PreparedShare>>>()
    private val preparationScope = CoroutineScope(SupervisorJob() + ioDispatcher)

    /**
     * Build a share Intent for the given [document].
     * Returns null if the file is missing or URI creation fails.
     */
    fun buildShareIntent(document: ShareableDocument): Intent? {
        return try {
            val preparedShare = validPreparedShare(document)
                ?: createPreparedShare(document, ReadablePdfPurpose.SHARE)
                ?: return null.also {
                    privacyLogger.warn(SafeErrorCode.of("share_file_unavailable"), documentMetadata(document))
                }
            synchronized(stateLock) {
                preparedShares[ShareDocumentKey.from(document)] = preparedShare
            }
            buildSendIntent(document, preparedShare)
        } catch (e: Exception) {
            privacyLogger.error(
                SafeErrorCode.of("share_intent_failed"),
                documentMetadata(document)
            )
            null
        }
    }

    suspend fun buildShareIntent(document: ShareableDocument, awaitPrepared: Boolean): Intent? {
        if (!awaitPrepared) return withContext(ioDispatcher) { buildShareIntent(document) }
        return when (prepareShare(document)) {
            is SharePreparationState.Ready -> withContext(ioDispatcher) {
                validPreparedShare(document)?.let { preparedShare ->
                    buildSendIntent(document, preparedShare)
                }
            }
            else -> null
        }
    }

    suspend fun prepareShare(document: ShareableDocument): SharePreparationState {
        val startedAt = clock()
        val key = ShareDocumentKey.from(document)
        validPreparedShare(document)?.let { preparedShare ->
            logSharePrepareTiming(document, startedAt, "cache", preparedShare.isFastPath)
            return SharePreparationState.Ready(key, preparedShare.isFastPath)
        }

        var joinedInFlight = false
        val deferred = synchronized(stateLock) {
            validPreparedShareLocked(document)?.let { preparedShare ->
                return@synchronized null to preparedShare
            }
            inFlightPreparations[key]?.let { existing ->
                joinedInFlight = true
                return@synchronized existing to null
            }
            val created = preparationScope.async {
                runCatching {
                    createPreparedShare(document, ReadablePdfPurpose.SHARE)
                        ?: error("share_prepare_unavailable")
                }
            }
            inFlightPreparations[key] = created
            created to null
        }

        deferred.second?.let { preparedShare ->
            logSharePrepareTiming(document, startedAt, "cache", preparedShare.isFastPath)
            return SharePreparationState.Ready(key, preparedShare.isFastPath)
        }

        val preparation = deferred.first ?: return SharePreparationState.Failed(key)
        val result = runCatching { preparation.await() }
            .getOrElse { Result.failure(it) }
        synchronized(stateLock) {
            if (inFlightPreparations[key] === preparation) {
                inFlightPreparations.remove(key)
            }
            result.getOrNull()?.let { preparedShare ->
                preparedShares[key] = preparedShare
            }
        }
        return result.fold(
            onSuccess = { preparedShare ->
                val status = if (joinedInFlight) "joined" else "prepared"
                logSharePrepareTiming(document, startedAt, status, preparedShare.isFastPath)
                SharePreparationState.Ready(key, preparedShare.isFastPath)
            },
            onFailure = {
                privacyLogger.warn(SafeErrorCode.of("share_prepare_failed"), documentMetadata(document))
                logSharePrepareTiming(document, startedAt, "failed", isFastPath = false)
                SharePreparationState.Failed(key)
            }
        )
    }

    fun clearPreparedShare(documentKey: ShareDocumentKey? = null) {
        synchronized(stateLock) {
            if (documentKey == null) {
                preparedShares.clear()
                inFlightPreparations.values.forEach { it.cancel() }
                inFlightPreparations.clear()
            } else {
                preparedShares.remove(documentKey)
                inFlightPreparations.remove(documentKey)?.cancel()
            }
        }
    }

    /**
     * Build a share Intent for multiple [documents] using ACTION_SEND_MULTIPLE.
     * Missing files are skipped silently; returns null when no files can be shared.
     */
    fun buildBulkShareIntent(documents: List<ShareableDocument>): Intent? {
        if (documents.isEmpty()) return null
        val uris: ArrayList<Uri> = ArrayList()
        documents.forEach { document ->
            try {
                buildPdfContentUri(document, SafeErrorCode.of("bulk_share_file_unavailable"))
                    ?.let(uris::add)
            } catch (e: Exception) {
                privacyLogger.error(
                    SafeErrorCode.of("bulk_share_intent_failed"),
                    documentMetadata(document)
                )
            }
        }
        if (uris.isEmpty()) return null
        return bulkShareIntentFactory(uris, Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    suspend fun buildBulkShareIntentAsync(documents: List<ShareableDocument>): Intent? =
        withContext(ioDispatcher) {
            buildBulkShareIntent(documents)
        }

    /**
     * Build an ACTION_VIEW intent to open the PDF in an external viewer.
     * Returns null if the file is missing.
     */
    fun buildViewIntent(document: ShareableDocument): Intent? {
        return try {
            val contentUri = buildPdfContentUri(document, SafeErrorCode.of("view_file_unavailable"))
                ?: return null
            viewIntentFactory(contentUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (e: Exception) {
            privacyLogger.error(
                SafeErrorCode.of("view_intent_failed"),
                documentMetadata(document)
            )
            null
        }
    }

    suspend fun buildViewIntentAsync(document: ShareableDocument): Intent? =
        withContext(ioDispatcher) {
            buildViewIntent(document)
        }

    fun buildPrintAdapter(document: ShareableDocument, jobName: String): PdfPrintDocumentAdapter? {
        val contentUri = buildPdfContentUri(document, SafeErrorCode.of("print_file_unavailable"))
            ?: return null
        return PdfPrintDocumentAdapter(context, contentUri, jobName)
    }

    suspend fun buildPrintAdapterAsync(
        document: ShareableDocument,
        jobName: String
    ): PdfPrintDocumentAdapter? =
        withContext(ioDispatcher) {
            buildPrintAdapter(document, jobName)
        }

    private fun buildPdfContentUri(document: ShareableDocument, unavailableCode: SafeErrorCode): Uri? {
        val purpose = when (unavailableCode.value) {
            "view_file_unavailable" -> ReadablePdfPurpose.VIEW
            "print_file_unavailable" -> ReadablePdfPurpose.PRINT
            else -> ReadablePdfPurpose.SHARE
        }
        val file = createPreparedShare(document, purpose)?.file
            ?: return null.also {
                privacyLogger.warn(unavailableCode, documentMetadata(document))
            }
        if (!isShareablePdfFile(file)) {
            privacyLogger.warn(unavailableCode, documentMetadata(document))
            return null
        }
        return contentUriFactory(file)
    }

    private fun buildSendIntent(document: ShareableDocument, preparedShare: PreparedShare): Intent =
        sendIntentFactory(
            preparedShare.mimeType,
            preparedShare.uri,
            document.fileName,
            Intent.FLAG_GRANT_READ_URI_PERMISSION
        )

    private fun createPreparedShare(document: ShareableDocument, purpose: ReadablePdfPurpose): PreparedShare? {
        val startedAt = clock()
        val key = ShareDocumentKey.from(document)
        val sourceFingerprint = sourceFingerprint(document.pdfPath) ?: return null
        val sourceFile = File(document.pdfPath)
        val fastPathFile = sourceFile.takeIf {
            !sourceFingerprint.isSecure && isShareablePdfFile(it)
        }
        val materializeStartedAt = clock()
        val shareFile = fastPathFile ?: documentStore.createShareablePdfCopy(document.pdfPath, purpose)
        logShareMaterializeTiming(
            document = document,
            startedAtMillis = materializeStartedAt,
            purpose = purpose,
            status = if (shareFile == null) "unavailable" else "ready",
            fastPath = fastPathFile != null
        )
        if (shareFile == null || !isShareablePdfFile(shareFile)) {
            privacyLogger.warn(SafeErrorCode.of("share_file_unavailable"), documentMetadata(document))
            logShareCreateTiming(document, startedAt, purpose, status = "file_unavailable", fastPath = fastPathFile != null)
            return null
        }
        val uriStartedAt = clock()
        val contentUri = contentUriFactory(shareFile) ?: run {
            logShareUriTiming(document, uriStartedAt, purpose, status = "failed")
            logShareCreateTiming(document, startedAt, purpose, status = "uri_failed", fastPath = fastPathFile != null)
            return null
        }
        logShareUriTiming(document, uriStartedAt, purpose, status = "ready")
        logShareCreateTiming(document, startedAt, purpose, status = "ready", fastPath = fastPathFile != null)
        return PreparedShare(
            key = key,
            file = shareFile,
            uri = contentUri,
            mimeType = PDF_MIME_TYPE,
            sourceFingerprint = sourceFingerprint,
            createdAtMillis = clock(),
            isFastPath = fastPathFile != null
        )
    }

    private fun validPreparedShare(document: ShareableDocument): PreparedShare? =
        synchronized(stateLock) {
            validPreparedShareLocked(document)
        }

    private fun validPreparedShareLocked(document: ShareableDocument): PreparedShare? {
        val key = ShareDocumentKey.from(document)
        val preparedShare = preparedShares[key] ?: return null
        val now = clock()
        if (now - preparedShare.createdAtMillis > PREPARED_SHARE_TTL_MILLIS) {
            preparedShares.remove(key)
            return null
        }
        val currentFingerprint = sourceFingerprint(document.pdfPath) ?: run {
            preparedShares.remove(key)
            return null
        }
        if (currentFingerprint != preparedShare.sourceFingerprint || !isShareablePdfFile(preparedShare.file)) {
            preparedShares.remove(key)
            return null
        }
        return preparedShare
    }

    private fun sourceFingerprint(pdfPath: String): SourceFingerprint? {
        val sourceFile = File(pdfPath)
        if (!sourceFile.exists() || !sourceFile.isFile || !sourceFile.canRead()) return null
        return SourceFingerprint(
            length = sourceFile.length(),
            lastModified = sourceFile.lastModified(),
            isSecure = documentStore.isSecurePath(pdfPath)
        )
    }

    private fun isShareablePdfFile(file: File): Boolean {
        if (!file.exists() || !file.isFile || !file.canRead()) return false
        if (!file.extension.equals("pdf", ignoreCase = true)) return false
        val filePath = runCatching { file.canonicalFile.toPath() }.getOrNull() ?: return false
        return allowedDocumentRoots().filter(::isNarrowAllowedRoot).any { root ->
            filePath.startsWith(root)
        }
    }

    private fun isNarrowAllowedRoot(root: java.nio.file.Path): Boolean {
        val rootFile = root.toFile()
        val rootPath = rootFile.absolutePath
        if (root.parent == null) return false
        if (rootPath == File.separator || rootPath == "." || rootPath.endsWith("${File.separator}.")) return false
        return root.fileName?.toString()?.isNotBlank() == true
    }

    private fun allowedDocumentRoots() = buildList {
        add(File(context.filesDir, DOCUMENTS_DIR).canonicalFile.toPath())
        add(File(context.cacheDir, SECURE_DOCUMENT_READ_DIR).canonicalFile.toPath())
        context.getExternalFilesDir(null)?.let { externalFilesDir ->
            add(File(externalFilesDir, DOCUMENTS_DIR).canonicalFile.toPath())
        }
    }

    private fun buildClipData(uris: List<Uri>): ClipData? {
        val first = uris.firstOrNull() ?: return null
        return ClipData(PDF_CLIP_LABEL, arrayOf("application/pdf"), ClipData.Item(first)).apply {
            uris.drop(1).forEach { uri -> addItem(ClipData.Item(uri)) }
        }
    }

    private fun documentMetadata(document: ShareableDocument): PrivacyMetadata =
        PrivacyMetadata.of("documentRef" to DocumentRef.fromId(document.id).asMetadataValue())

    private fun logSharePrepareTiming(
        document: ShareableDocument,
        startedAtMillis: Long,
        status: String,
        isFastPath: Boolean
    ) {
        privacyLogger.debug(
            SafeErrorCode.of("share_prepare_timing"),
            PrivacyMetadata.of(
                "documentRef" to DocumentRef.fromId(document.id).asMetadataValue(),
                "durationMs" to PrivacySafeString.count(clock() - startedAtMillis),
                "status" to PrivacySafeString.safe(status),
                "fastPath" to PrivacySafeString.flag(isFastPath)
            )
        )
    }

    private fun logShareMaterializeTiming(
        document: ShareableDocument,
        startedAtMillis: Long,
        purpose: ReadablePdfPurpose,
        status: String,
        fastPath: Boolean
    ) {
        privacyLogger.debug(
            SafeErrorCode.of("share_materialize_timing"),
            PrivacyMetadata.of(
                "documentRef" to DocumentRef.fromId(document.id).asMetadataValue(),
                "durationMs" to PrivacySafeString.count(clock() - startedAtMillis),
                "purpose" to PrivacySafeString.safe(purpose.name.lowercase()),
                "status" to PrivacySafeString.safe(status),
                "fastPath" to PrivacySafeString.flag(fastPath)
            )
        )
    }

    private fun logShareUriTiming(
        document: ShareableDocument,
        startedAtMillis: Long,
        purpose: ReadablePdfPurpose,
        status: String
    ) {
        privacyLogger.debug(
            SafeErrorCode.of("share_uri_timing"),
            PrivacyMetadata.of(
                "documentRef" to DocumentRef.fromId(document.id).asMetadataValue(),
                "durationMs" to PrivacySafeString.count(clock() - startedAtMillis),
                "purpose" to PrivacySafeString.safe(purpose.name.lowercase()),
                "status" to PrivacySafeString.safe(status)
            )
        )
    }

    private fun logShareCreateTiming(
        document: ShareableDocument,
        startedAtMillis: Long,
        purpose: ReadablePdfPurpose,
        status: String,
        fastPath: Boolean
    ) {
        privacyLogger.debug(
            SafeErrorCode.of("share_create_timing"),
            PrivacyMetadata.of(
                "documentRef" to DocumentRef.fromId(document.id).asMetadataValue(),
                "durationMs" to PrivacySafeString.count(clock() - startedAtMillis),
                "purpose" to PrivacySafeString.safe(purpose.name.lowercase()),
                "status" to PrivacySafeString.safe(status),
                "fastPath" to PrivacySafeString.flag(fastPath)
            )
        )
    }

    private data class SourceFingerprint(
        val length: Long,
        val lastModified: Long,
        val isSecure: Boolean
    )

    private data class PreparedShare(
        val key: ShareDocumentKey,
        val file: File,
        val uri: Uri,
        val mimeType: String,
        val sourceFingerprint: SourceFingerprint,
        val createdAtMillis: Long,
        val isFastPath: Boolean
    )

    private companion object {
        const val PDF_MIME_TYPE = "application/pdf"
        const val PDF_CLIP_LABEL = "pdf"
        const val SECURE_DOCUMENT_READ_DIR = "SecureDocumentRead"
        const val PREPARED_SHARE_TTL_MILLIS = 60_000L
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface ShareManagerEntryPoint {
    fun shareManager(): ShareManager
}

object ShareManagerEntryPoints {
    fun from(context: Context): ShareManager =
        EntryPointAccessors
            .fromApplication(context.applicationContext, ShareManagerEntryPoint::class.java)
            .shareManager()
}
