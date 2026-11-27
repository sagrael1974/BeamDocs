package com.rafaelpaula.beamdocs.signatures.data

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.EditingBaseStore
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentEditingBaseAccess
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfAccess
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfPurpose
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfReadResult
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Writes the editing base: the source with a layout and no stamps, through the save's own writer. */
fun interface EditingBaseWriter {
    suspend fun write(source: File, output: File, layout: PageLayout)
}

class PageLayoutEditingBaseWriter @Inject constructor(
    private val writer: PageLayoutPdfWriter
) : EditingBaseWriter {
    override suspend fun write(source: File, output: File, layout: PageLayout) {
        writer.write(source, output, layout, emptyList())
    }
}

/**
 * The derived editing base (page tools R3a, `BeamDocs_Security_Privacy_Architecture.md` -> Derived
 * editing base). The source layout reads the raw [DocumentPdfPurpose.EDITOR] source and builds
 * nothing. A reordered or rotated revision gets one plaintext base per document revision in
 * [EditingBaseStore]'s private directory, built once (single flight) by the writer a revision save
 * uses, into a temp file that is published only when the write succeeded and no App Lock wipe or
 * [release] ran meanwhile. A base whose file is gone is built again.
 */
@Singleton
class DerivedEditingBaseProvider @Inject constructor(
    private val pdfAccess: DocumentPdfAccess,
    private val layouts: CommittedLayoutSource,
    private val writer: EditingBaseWriter,
    private val store: EditingBaseStore,
    private val privacyLogger: PrivacyLogger,
    private val dispatchers: CoroutineDispatchers
) : DocumentEditingBaseAccess {

    private val buildLock = Mutex()
    private val lock = Any()
    private val entries = HashMap<Long, Entry>()
    private val releaseCounts = HashMap<Long, Long>()
    private val releaseScope = CoroutineScope(SupervisorJob() + dispatchers.io)

    override suspend fun pdfPath(documentId: Long): String? = when (val base = resolve(documentId)) {
        Base.RawSource -> pdfAccess.pdfPath(documentId, DocumentPdfPurpose.EDITOR)
        is Base.Built -> base.file.absolutePath
        Base.Unavailable -> null
    }

    override suspend fun <T> withPdf(documentId: Long, block: suspend (File) -> T): DocumentPdfReadResult<T> =
        when (val base = resolve(documentId)) {
            Base.RawSource -> pdfAccess.withPdf(documentId, DocumentPdfPurpose.EDITOR, block)
            is Base.Built -> DocumentPdfReadResult.Read(block(base.file))
            Base.Unavailable -> DocumentPdfReadResult.Unavailable
        }

    override suspend fun committedLayout(documentId: Long): PageLayout? = withContext(dispatchers.io) {
        (layouts.read(documentId) as? CommittedLayout.Applied)?.layout
    }

    override fun release(documentId: Long) {
        val released = synchronized(lock) {
            releaseCounts[documentId] = (releaseCounts[documentId] ?: 0L) + 1
            entries.remove(documentId)
        } ?: return
        releaseScope.launch { released.file.delete() }
    }

    /**
     * The wipe epoch is taken when the request is made, before it queues on the build lock: an
     * App Lock wipe refuses every request made before it, building or waiting, so no plaintext base
     * exists after the wipe until a request made after it builds one.
     */
    private suspend fun resolve(documentId: Long): Base {
        val requestEpoch = store.epoch()
        return withContext(dispatchers.io) {
            when (val committed = layouts.read(documentId)) {
                CommittedLayout.Source -> Base.RawSource
                CommittedLayout.Unreadable -> Base.Unavailable.also {
                    privacyLogger.error(SafeErrorCode.of("editing_base_layout_unreadable"))
                }
                is CommittedLayout.Applied -> buildLock.withLock { cachedOrBuilt(documentId, committed, requestEpoch) }
            }
        }
    }

    private suspend fun cachedOrBuilt(documentId: Long, committed: CommittedLayout.Applied, requestEpoch: Long): Base {
        if (store.epoch() != requestEpoch) {
            return Base.Unavailable.also { privacyLogger.warn(SafeErrorCode.of("editing_base_wiped_before_build")) }
        }
        val releasesAtStart = synchronized(lock) {
            val entry = entries[documentId]
            // A base of an earlier wipe epoch is never live (EditingBaseStore.isLive).
            if (entry != null && entry.revision == committed.revision && store.isLive(entry.file, entry.epoch)) {
                return Base.Built(entry.file)
            }
            // An older revision's base, or one a wipe or sweep removed, makes way for a new build.
            entries.remove(documentId)?.file?.delete()
            releaseCounts[documentId] ?: 0L
        }
        val temp = writeTemp(documentId, committed.layout) ?: return Base.Unavailable
        synchronized(lock) {
            if ((releaseCounts[documentId] ?: 0L) != releasesAtStart) {
                temp.delete()
                return Base.Unavailable
            }
            val published = store.publish(requestEpoch, temp) ?: return Base.Unavailable.also {
                privacyLogger.warn(SafeErrorCode.of("editing_base_wiped_during_build"))
            }
            entries[documentId] = Entry(committed.revision, requestEpoch, published)
            return Base.Built(published)
        }
    }

    /** The finished temp file, or `null` with nothing left on disk; cancellation leaves nothing either. */
    private suspend fun writeTemp(documentId: Long, layout: PageLayout): File? {
        val temp = store.newTempFile()
        try {
            val read = pdfAccess.withPdf(documentId, DocumentPdfPurpose.EDITOR) { source ->
                writer.write(source, temp, layout)
            }
            if (read is DocumentPdfReadResult.Read) return temp
            temp.delete()
            privacyLogger.error(SafeErrorCode.of("editing_base_source_unavailable"))
            return null
        } catch (cancellation: CancellationException) {
            temp.delete()
            throw cancellation
        } catch (_: OutOfMemoryError) {
            temp.delete()
            privacyLogger.error(SafeErrorCode.of("editing_base_out_of_memory"))
            return null
        } catch (_: Exception) {
            temp.delete()
            privacyLogger.error(SafeErrorCode.of("editing_base_write_refused"))
            return null
        } catch (error: Throwable) {
            temp.delete()
            throw error
        }
    }

    private class Entry(val revision: Long, val epoch: Long, val file: File)

    private sealed interface Base {
        data object RawSource : Base
        class Built(val file: File) : Base
        data object Unavailable : Base
    }
}
