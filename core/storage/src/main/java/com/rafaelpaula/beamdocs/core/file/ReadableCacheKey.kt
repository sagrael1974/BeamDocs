package com.rafaelpaula.beamdocs.core.file

import java.security.MessageDigest

/**
 * A short, stable name fragment for the readable copy of a secure artifact.
 *
 * The readable caches key their files by source path, and the source path is a document path: it
 * must not appear in a cache file name that another component could list. A truncated digest is
 * enough to keep two sources apart while carrying nothing back.
 */
internal fun String.readableCacheKey(): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(toByteArray(Charsets.UTF_8))
    return digest.take(12).joinToString(separator = "") { byte -> "%02x".format(byte) }
}
