package com.rafaelpaula.beamdocs.documents.ui.list

/**
 * A readable thumbnail the list may hand to the image loader.
 *
 * [generation] exists because a re-resolve returns the *same* [readablePath]: the readable cache
 * file name is derived from the secure source, so the string alone can never tell the loader that
 * the bytes behind it changed. The list keys the thumbnail on it, which is what restarts a load
 * that already failed. It is not part of any image request.
 */
data class ResolvedThumbnail(
    val ref: String,
    val readablePath: String,
    val generation: Int = 0
)
