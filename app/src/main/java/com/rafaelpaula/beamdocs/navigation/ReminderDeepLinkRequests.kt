package com.rafaelpaula.beamdocs.navigation

import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * One pending "open this document" request, carried from a tapped reminder notification to the
 * navigation effect that acts on it.
 *
 * The [token] exists because the same document can be requested twice: it identifies the request,
 * not the document, so a stale effect cannot drop a newer request.
 */
data class ReminderDeepLinkRequest(
    val documentId: Long,
    val token: Long
)

/**
 * Holds the last reminder notification the user tapped until the shell is in a state where it can
 * actually navigate.
 *
 * The activity may receive the intent long before that: while App Lock is up, while the welcome
 * flow is showing, or while a scan is still being reviewed. Dropping the request in those states
 * would silently swallow the tap, so it is kept and consumed later. The last tap wins - a new
 * request replaces an unconsumed one.
 */
@Singleton
class ReminderDeepLinkRequests @Inject constructor() {

    private val tokens = AtomicLong()
    private val _pending = MutableStateFlow<ReminderDeepLinkRequest?>(null)
    val pending: StateFlow<ReminderDeepLinkRequest?> = _pending.asStateFlow()

    fun submit(documentId: Long) {
        _pending.value = ReminderDeepLinkRequest(
            documentId = documentId,
            token = tokens.incrementAndGet()
        )
    }

    /**
     * Clears the request identified by [token]. A request that arrived after the caller read the
     * state survives, so the newer tap still gets its navigation.
     */
    fun consumeIfMatches(token: Long) {
        _pending.update { current -> current?.takeUnless { it.token == token } }
    }
}
