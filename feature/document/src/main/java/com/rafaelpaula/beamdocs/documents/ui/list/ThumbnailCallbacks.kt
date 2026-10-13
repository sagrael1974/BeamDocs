package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.runtime.Stable
import com.rafaelpaula.beamdocs.core.ui.callback.noOp2

/**
 * What a document card reports about its thumbnail. Grouped rather than threaded as separate
 * lambdas so every surface between the route and the card keeps its parameter count.
 *
 * [onLoadFailed] is the replacement for the main-thread `File.isFile` check the resolver used to
 * run: the image loader already stats the file off the main thread, so presence is reported by the
 * failed load instead of being guessed before one.
 *
 * [startup] is set only under the start-up splash: the cards then report whether they show their
 * final thumbnail.
 */
@Stable
internal data class ThumbnailCallbacks(
    val onRequest: (documentId: Long, thumbnailRef: String?) -> Unit = noOp2(),
    val onLoadFailed: (documentId: Long, thumbnailRef: String) -> Unit = noOp2(),
    val startup: StartupThumbnails? = null
)
