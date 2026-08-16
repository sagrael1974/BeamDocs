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
    private val resolveSemaphore = Semaphore(THUMBNAIL_RESOLVE_CONCURRENCY)

    fun requestThumbnail(documentId: Long, thumbnailRef: String?) {
        val ref = thumbnailRef?.takeIf { it.isNotBlank() } ?: return
        val key = ThumbnailRequestKey(documentId = documentId, ref = ref)
        val currentResolved = _resolvedThumbnails.value[documentId]
        if (currentResolved?.ref == ref && currentResolved.isReadableCachePresent()) return
        if (currentResolved?.ref == ref) {
            _resolvedThumbnails.update { current -> current - documentId }
        }
        if (key in _inFlightThumbnails.value) return

        _inFlightThumbnails.update { it + key }
        scope.launch {
            try {
                val readablePath = resolveSemaphore.withPermit {
                    repository.resolveReadableThumbnail(ref)
                } ?: return@launch
                if (currentThumbnailRefs.value[documentId] == ref) {
                    _resolvedThumbnails.update { current ->
                        current + (documentId to ResolvedThumbnail(ref = ref, readablePath = readablePath))
                    }
                }
            } finally {
                _inFlightThumbnails.update { it - key }
            }
        }
    }

    fun invalidateReadableThumbnailCache() {
        _resolvedThumbnails.value = emptyMap()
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
    }
}

data class ThumbnailRequestKey(
    val documentId: Long,
    val ref: String
)

private const val THUMBNAIL_RESOLVE_CONCURRENCY = 3
