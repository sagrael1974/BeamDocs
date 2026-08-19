package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailEvent
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * The one-shot event channel of the document detail workspace.
 *
 * The ViewModel owns the instance and exposes [events]; the detail action classes receive it as a
 * call parameter so an action that emits several events emits them in its own order. Ordering is
 * the reason this is a shared emitter rather than a return value: the post-scan save sends its
 * navigation event *before* it records learning, and the A4 copy sends its outcome only after the
 * progress flag has been cleared.
 */
class DocumentDetailEventEmitter {

    private val channel = Channel<DocumentDetailEvent>(Channel.BUFFERED)

    val events: Flow<DocumentDetailEvent> = channel.receiveAsFlow()

    suspend fun send(event: DocumentDetailEvent) {
        channel.send(event)
    }

    fun trySend(event: DocumentDetailEvent) {
        channel.trySend(event)
    }
}
