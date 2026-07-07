package com.rafaelpaula.beamdocs.documents.ui.list

import java.io.File

data class ResolvedThumbnail(
    val ref: String,
    val readablePath: String
)

fun ResolvedThumbnail.isReadableCachePresent(): Boolean {
    if (readablePath.startsWith("content://") || readablePath.startsWith("file://")) return true
    return File(readablePath).isFile
}
