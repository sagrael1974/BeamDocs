package com.rafaelpaula.beamdocs.core.file

import android.content.Context
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.Constants.DOCUMENTS_DIR
import com.rafaelpaula.beamdocs.core.common.ElapsedRealtime
import com.rafaelpaula.beamdocs.core.common.runCatchingNonSuspending
import com.rafaelpaula.beamdocs.core.privacy.DocumentRef
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import java.time.Clock
import java.util.ArrayList
import kotlin.time.ComparableTimeMark
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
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
    private val clock: () -> Long,
    private val elapsedRealtime: TimeSource.WithComparableMarks,
    private val shareUriFactory: PreparedShareUriFactory,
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
        dispatchers: CoroutineDispatchers,
        cipher: DocumentEnvelopeCipher,
        clock: Clock,
        @ElapsedRealtime elapsedRealtime: TimeSource.WithComparableMarks
    ) : this(
        context = context,
        documentStore = documentStore,
        privacyLogger = privacyLogger,
        ioDispatcher = dispatchers.io,
        clock = clock::millis,
        elapsedRealtime = elapsedRealtime,
        shareUriFactory = PreparedShareUriFactory(
            context = context,
            nameStore = EncryptedShareDisplayNameStore(context.cacheDir, cipher, clock)
        )
    )

    private val timing = ShareTimingLog(privacyLogger)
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
                ?: createPreparedShare(document, ReadablePdfPurpose.SHARE).readyShare()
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
        val startedAt = TimeSource.Monotonic.markNow()
        val key = ShareDocumentKey.from(document)
        validPreparedShare(document)?.let { preparedShare ->
            timing.logSharePrepareTiming(document, startedAt, "cache", preparedShare.isFastPath)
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
                val prepared = runCatchingNonSuspending {
                    createPreparedShare(document, ReadablePdfPurpose.SHARE).readyShare()
                        ?: error("share_prepare_unavailable")
                }
                // Cancelled by clearPreparedShare while the blocking work ran: nobody will send this
                // name, so its token goes now instead of lingering for the metadata TTL.
                prepared.getOrNull()?.let { share -> if (!isActive) shareUriFactory.discard(share.shareUri) }
                prepared
            }
            inFlightPreparations[key] = created
            created to null
        }

        deferred.second?.let { preparedShare ->
            timing.logSharePrepareTiming(document, startedAt, "cache", preparedShare.isFastPath)
            return SharePreparationState.Ready(key, preparedShare.isFastPath)
        }

        val preparation = deferred.first ?: return SharePreparationState.Failed(key)
        val result = try {
            preparation.await()
        } catch (cancelled: CancellationException) {
            // The caller's own cancellation propagates; a preparation cancelled under it is a failure.
            currentCoroutineContext().ensureActive()
            Result.failure(cancelled)
        }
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
                timing.logSharePrepareTiming(document, startedAt, status, preparedShare.isFastPath)
                SharePreparationState.Ready(key, preparedShare.isFastPath)
            },
            onFailure = {
                privacyLogger.warn(SafeErrorCode.of("share_prepare_failed"), documentMetadata(document))
                timing.logSharePrepareTiming(document, startedAt, "failed", isFastPath = false)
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
     *
     * All or nothing for the names: when one name cannot be published, or the caller is cancelled,
     * the names this call already published are discarded and no Intent is built. The shared PDFs
     * and every earlier share's names stay untouched.
     */
    suspend fun buildBulkShareIntentAsync(documents: List<ShareableDocument>): Intent? =
        withContext(ioDispatcher) {
            if (documents.isEmpty()) return@withContext null
            val published = ArrayList<PreparedShareUri>()
            var handedOff = false
            try {
                for (document in documents) {
                    ensureActive()
                    when (val preparation = prepareBulkItem(document)) {
                        is SharePreparation.Ready -> published += preparation.share.shareUri
                        SharePreparation.NameUnavailable -> return@withContext null
                        SharePreparation.FileUnavailable, null -> Unit
                    }
                }
                ensureActive()
                if (published.isEmpty()) return@withContext null
                bulkShareIntentFactory(
                    ArrayList(published.map(PreparedShareUri::uri)),
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                ).also { handedOff = true }
            } finally {
                if (!handedOff) published.forEach(shareUriFactory::discard)
            }
        }

    private fun prepareBulkItem(document: ShareableDocument): SharePreparation? =
        try {
            createPreparedShare(document, ReadablePdfPurpose.SHARE).also { preparation ->
                if (preparation == SharePreparation.FileUnavailable) {
                    privacyLogger.warn(SafeErrorCode.of("bulk_share_file_unavailable"), documentMetadata(document))
                }
            }
        } catch (e: Exception) {
            privacyLogger.error(
                SafeErrorCode.of("bulk_share_intent_failed"),
                documentMetadata(document)
            )
            null
        }

    /**
     * Build an ACTION_VIEW intent to open the PDF in an external viewer.
     * Returns null if the file is missing.
     */
    suspend fun buildViewIntentAsync(document: ShareableDocument): Intent? =
        try {
            withOwnedShareUri(document, ReadablePdfPurpose.VIEW, SafeErrorCode.of("view_file_unavailable")) { uri ->
                viewIntentFactory(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            privacyLogger.error(
                SafeErrorCode.of("view_intent_failed"),
                documentMetadata(document)
            )
            null
        }

    suspend fun buildPrintAdapterAsync(
        document: ShareableDocument,
        jobName: String
    ): PdfPrintDocumentAdapter? =
        withOwnedShareUri(document, ReadablePdfPurpose.PRINT, SafeErrorCode.of("print_file_unavailable")) { uri ->
            PdfPrintDocumentAdapter(context, uri, jobName)
        }

    /**
     * Prepares a fresh share URI for one open-with or print hand-off and gives it to [build]. The
     * URI's name is discarded again when [build] yields nothing, throws or the caller is cancelled,
     * so only a URI that actually left carries a live name.
     */
    private suspend fun <T : Any> withOwnedShareUri(
        document: ShareableDocument,
        purpose: ReadablePdfPurpose,
        unavailableCode: SafeErrorCode,
        build: (Uri) -> T?
    ): T? = withContext(ioDispatcher) {
        val shareUri = createPreparedShare(document, purpose).readyShare()?.shareUri
            ?: return@withContext null.also {
                privacyLogger.warn(unavailableCode, documentMetadata(document))
            }
        var handedOff = false
        try {
            build(shareUri.uri)?.also {
                ensureActive()
                handedOff = true
            }
        } finally {
            if (!handedOff) shareUriFactory.discard(shareUri)
        }
    }

    private fun buildSendIntent(document: ShareableDocument, preparedShare: PreparedShare): Intent =
        sendIntentFactory(
            preparedShare.mimeType,
            preparedShare.uri,
            document.fileName,
            Intent.FLAG_GRANT_READ_URI_PERMISSION
        )

    /**
     * The one place a share, bulk-share, open-with or print hand-off gets its file and URI. Each
     * [SharePreparation.Ready] carries a freshly published name; a caller that drops it discards it.
     */
    private fun createPreparedShare(document: ShareableDocument, purpose: ReadablePdfPurpose): SharePreparation {
        val startedAt = TimeSource.Monotonic.markNow()
        val key = ShareDocumentKey.from(document)
        val sourceFingerprint = sourceFingerprint(document.pdfPath) ?: return SharePreparation.FileUnavailable
        val sourceFile = File(document.pdfPath)
        val fastPathFile = sourceFile.takeIf {
            !sourceFingerprint.isSecure && isShareablePdfFile(it)
        }
        val materializeStartedAt = TimeSource.Monotonic.markNow()
        val shareFile = fastPathFile ?: documentStore.createShareablePdfCopy(document.pdfPath, purpose)
        timing.logShareMaterializeTiming(
            document = document,
            startedAt = materializeStartedAt,
            purpose = purpose,
            status = if (shareFile == null) "unavailable" else "ready",
            fastPath = fastPathFile != null
        )
        if (shareFile == null || !isShareablePdfFile(shareFile)) {
            privacyLogger.warn(SafeErrorCode.of("share_file_unavailable"), documentMetadata(document))
            timing.logShareCreateTiming(document, startedAt, purpose, status = "file_unavailable", fastPath = fastPathFile != null)
            return SharePreparation.FileUnavailable
        }
        val uriStartedAt = TimeSource.Monotonic.markNow()
        val shareUri = when (val created = shareUriFactory.create(shareFile, document.displayName)) {
            is PreparedShareUriResult.Created -> created.shareUri
            PreparedShareUriResult.UriUnavailable -> {
                timing.logShareUriTiming(document, uriStartedAt, purpose, status = "failed")
                timing.logShareCreateTiming(document, startedAt, purpose, status = "uri_failed", fastPath = fastPathFile != null)
                return SharePreparation.FileUnavailable
            }
            PreparedShareUriResult.NameUnavailable -> {
                privacyLogger.warn(SafeErrorCode.of("share_name_unavailable"), documentMetadata(document))
                timing.logShareUriTiming(document, uriStartedAt, purpose, status = "name_failed")
                timing.logShareCreateTiming(document, startedAt, purpose, status = "name_failed", fastPath = fastPathFile != null)
                return SharePreparation.NameUnavailable
            }
        }
        timing.logShareUriTiming(document, uriStartedAt, purpose, status = "ready")
        timing.logShareCreateTiming(document, startedAt, purpose, status = "ready", fastPath = fastPathFile != null)
        return SharePreparation.Ready(
            PreparedShare(
                key = key,
                file = shareFile,
                shareUri = shareUri,
                mimeType = PDF_MIME_TYPE,
                sourceFingerprint = sourceFingerprint,
                createdAt = elapsedRealtime.markNow(),
                isFastPath = fastPathFile != null
            )
        )
    }

    private fun SharePreparation.readyShare(): PreparedShare? = (this as? SharePreparation.Ready)?.share

    private fun validPreparedShare(document: ShareableDocument): PreparedShare? =
        synchronized(stateLock) {
            validPreparedShareLocked(document)
        }

    private fun validPreparedShareLocked(document: ShareableDocument): PreparedShare? {
        val key = ShareDocumentKey.from(document)
        val preparedShare = preparedShares[key] ?: return null
        // Two clocks on purpose: the in-memory TTL is a duration in this process on the
        // elapsed-realtime source (monotonic, so a clock set back cannot keep a share alive, and
        // counting deep sleep, so a device asleep for an hour does not keep it alive either), while
        // the URI's name expires at a wall-clock instant the provider in another process checks too.
        if (elapsedRealtime.markNow() - preparedShare.createdAt > PREPARED_SHARE_TTL_MILLIS.milliseconds ||
            clock() >= preparedShare.shareUri.expiresAtMillis
        ) {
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

    private data class SourceFingerprint(
        val length: Long,
        val lastModified: Long,
        val isSecure: Boolean
    )

    /**
     * A reused share keeps its [shareUri] and so its token: the recipient of an earlier Intent and
     * of the next one read the same live name. An evicted share's name is left to expire, because
     * its URI may already have left the app.
     */
    private data class PreparedShare(
        val key: ShareDocumentKey,
        val file: File,
        val shareUri: PreparedShareUri,
        val mimeType: String,
        val sourceFingerprint: SourceFingerprint,
        val createdAt: ComparableTimeMark,
        val isFastPath: Boolean
    ) {
        val uri: Uri get() = shareUri.uri
    }

    private sealed interface SharePreparation {
        class Ready(val share: PreparedShare) : SharePreparation

        /** No readable PDF inside the provider roots, or no content URI for it. */
        data object FileUnavailable : SharePreparation

        /** The recipient name could not be published; nothing may be sent under a wrong name. */
        data object NameUnavailable : SharePreparation
    }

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
