package com.rafaelpaula.beamdocs.signatures.domain.render

/**
 * The width/height ratio a line of stamp text renders at, so the signing surface can size the
 * element's box exactly like the stamp the save will draw. Implemented by the renderer that draws
 * the stamp; the text is never logged.
 */
fun interface TextStampMeasurer {
    fun aspectRatio(text: String): Float
}
