package com.rafaelpaula.beamdocs.core.ui.image

import android.graphics.Bitmap
import android.graphics.BitmapFactory

/** Android bitmap-decoding boundary for UI-facing PNG payloads. */
object PngBitmapDecoder {
    fun decode(bytes: ByteArray): Bitmap? = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
}
