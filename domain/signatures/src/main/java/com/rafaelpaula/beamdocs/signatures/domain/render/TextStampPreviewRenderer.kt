package com.rafaelpaula.beamdocs.signatures.domain.render

/**
 * The pixels a line of stamp text will be stamped with, as PNG, so the signing surface shows
 * exactly what the save draws. Implemented by the renderer that draws the stamp, which also owns
 * the dispatcher the rendering runs on; the text is never logged.
 */
fun interface TextStampPreviewRenderer {
    suspend fun renderPng(text: String): ByteArray
}
