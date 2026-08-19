package com.rafaelpaula.beamdocs.documents.ui.list

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * The one-shot event channel of the documents list.
 *
 * The ViewModel owns the instance and exposes [events]; the list action classes receive it as a
 * call parameter so an action that emits several events emits them in its own order. Ordering is
 * behaviour here: a move clears the selection only after it has announced the move, and a folder
 * delete resets the active filter before it announces the deletion.
 *
 * Backed by a buffered [MutableSharedFlow] rather than a channel because `DocumentsRouteEvents`
 * subscribes to it as a flow and must not consume events away from a second collector.
 */
class DocumentsListEventEmitter {

    private val sharedFlow = MutableSharedFlow<DocumentsEvent>(extraBufferCapacity = 10)

    val events: SharedFlow<DocumentsEvent> = sharedFlow.asSharedFlow()

    suspend fun send(event: DocumentsEvent) {
        sharedFlow.emit(event)
    }
}
