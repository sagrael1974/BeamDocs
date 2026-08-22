package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * Owns the readable-thumbnail cache for the document list: which refs the visible library currently
 * carries, which requests are in flight and which readable paths were resolved. Kept out of the
 * ViewModel so the list state pipeline only feeds it and reads its flow.
 *
 * The resolve itself runs on the repository-owned IO dispatcher; this class only holds state and
 * launches into [scope].
 *
 * **Presence is reported, not polled.** [requestThumbnail] never stats the readable copy: the image
 * loader already reads the file on its own dispatcher and its cache key tracks the file, so a copy
 * evicted by the cache TTL surfaces as a failed load. [onThumbnailLoadFailed] is that report, and
 * it buys exactly one re-resolve per ref so a permanently unreadable thumbnail cannot loop.
 */
class DocumentThumbnailResolver(
    private val scope: CoroutineScope,
    private val repository: DocumentsRepository
) {

    private val _resolvedThumbnails = MutableStateFlow<Map<Long, ResolvedThumbnail>>(emptyMap())
    val resolvedThumbnails: StateFlow<Map<Long, ResolvedThumbnail>> = _resolvedThumbnails.asStateFlow()

    private val _inFlightThumbnails = MutableStateFlow<Set<ThumbnailRequestKey>>(emptySet())
    val inFlightThumbnails: StateFlow<Set<ThumbnailRequestKey>> = _inFlightThumbnails.asStateFlow()

    private val currentThumbnailRefs = MutableStateFlow<Map<Long, String?>>(emptyMap())
    private val spentRetries = MutableStateFlow<Set<ThumbnailRequestKey>>(emptySet())
    private val resolveSemaphore = Semaphore(THUMBNAIL_RESOLVE_CONCURRENCY)

    fun requestThumbnail(documentId: Long, thumbnailRef: String?) {
        val ref = thumbnailRef?.takeIf { it.isNotBlank() } ?: return
        if (_resolvedThumbnails.value[documentId]?.ref == ref) return
        launchResolve(documentId = documentId, ref = ref, generation = 0)
    }

    /**
     * The loader could not read the readable copy behind [thumbnailRef]. Re-resolves once, which
     * decrypts a fresh copy, and bumps the generation so the list restarts the load. A second
     * failure for the same ref is left alone: the placeholder is then the honest answer.
     */
    fun onThumbnailLoadFailed(documentId: Long, thumbnailRef: String) {
        val ref = thumbnailRef.takeIf { it.isNotBlank() } ?: return
        val resolved = _resolvedThumbnails.value[documentId] ?: return
        if (resolved.ref != ref) return
        if (currentThumbnailRefs.value[documentId] != ref) return

        val key = ThumbnailRequestKey(documentId = documentId, ref = ref)
        if (key in spentRetries.value) return
        spentRetries.update { it + key }

        _resolvedThumbnails.update { current -> current - documentId }
        launchResolve(documentId = documentId, ref = ref, generation = resolved.generation + 1)
    }

    private fun launchResolve(documentId: Long, ref: String, generation: Int) {
        val key = ThumbnailRequestKey(documentId = documentId, ref = ref)
        if (key in _inFlightThumbnails.value) return

        _inFlightThumbnails.update { it + key }
        scope.launch {
            try {
                val readablePath = resolveSemaphore.withPermit {
                    repository.resolveReadableThumbnail(ref)
                } ?: return@launch
                if (currentThumbnailRefs.value[documentId] == ref) {
                    _resolvedThumbnails.update { current ->
                        current + (
                            documentId to ResolvedThumbnail(
                                ref = ref,
                                readablePath = readablePath,
                                generation = generation
                            )
                            )
                    }
                }
            } finally {
                _inFlightThumbnails.update { it - key }
            }
        }
    }

    fun invalidateReadableThumbnailCache() {
        _resolvedThumbnails.value = emptyMap()
        spentRetries.value = emptySet()
    }

    /**
     * [isCompleteLibrary] must be false when [documents] is only a slice of the library (e.g. the
     * home preview). A partial list may only refresh the refs it knows about – pruning by it would
     * evict the resolved thumbnails of every other document and make [requestThumbnail] drop their
     * results as stale.
     */
    fun updateCurrentThumbnailRefs(
        documents: List<DocumentItem>,
        isCompleteLibrary: Boolean
    ) {
        val refsById = documents.associate { document -> document.id to document.thumbnailRef }
        spentRetries.update { spent ->
            spent.filter { request ->
                !refsById.containsKey(request.documentId) || refsById[request.documentId] == request.ref
            }.toSet()
        }
        if (!isCompleteLibrary) {
            currentThumbnailRefs.update { current -> current + refsById }
            return
        }
        currentThumbnailRefs.value = refsById
        val currentIds = refsById.keys
        _resolvedThumbnails.update { resolved ->
            resolved.filterKeys { id -> id in currentIds }
        }
        _inFlightThumbnails.update { inFlight ->
            inFlight.filter { request -> request.documentId in currentIds }.toSet()
        }
        spentRetries.update { spent ->
            spent.filter { request -> request.documentId in currentIds }.toSet()
        }
    }
}

data class ThumbnailRequestKey(
    val documentId: Long,
    val ref: String
)

private const val THUMBNAIL_RESOLVE_CONCURRENCY = 3
