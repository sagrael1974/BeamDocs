package com.rafaelpaula.beamdocs.signatures.data

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * The one writer of the signature files. Every change to them runs under a single lock, so a
 * save from Settings, a promote from signing, a migration and a delete never interleave.
 *
 * [SignatureFileScope.replace] writes a complete successor next to the target and only then moves
 * it over the target in one step. Until that move succeeds the target keeps its previous content:
 * a failed render, a failed encryption, a refused move or a process death mid-write all leave the
 * old signature readable.
 *
 * The block is blocking file work and is not itself cancellable. Cancellation is honoured while a
 * caller waits for the lock, which is before anything has been written.
 */
internal class SignatureFileWriter(
    move: (staging: File, target: File) -> Unit = ::moveAtomically
) {
    private val mutex = Mutex()
    private val scope = SignatureFileScope(move)

    suspend fun <T> locked(block: SignatureFileScope.() -> T): T = mutex.withLock { scope.block() }
}

/** File operations for callers holding the [SignatureFileWriter] lock; obtained only through it. */
internal class SignatureFileScope internal constructor(
    private val move: (staging: File, target: File) -> Unit
) {
    /**
     * Replaces [target] with what [write] puts into the staging file it is handed. Any failure
     * propagates after the staging file is removed, with [target] untouched.
     */
    fun replace(target: File, write: (staging: File) -> Unit) {
        val staging = stagingFileFor(target)
        // Only a writer that died before its move leaves this behind; the lock rules out a live one.
        staging.deleteRecursively()
        try {
            target.parentFile?.mkdirs()
            write(staging)
            check(staging.isFile) { "signature_staging_missing" }
            move(staging, target)
        } finally {
            staging.deleteRecursively()
        }
    }
}

internal fun stagingFileFor(target: File): File = File(target.parentFile, "${target.name}.part")

private fun moveAtomically(staging: File, target: File) {
    Files.move(
        staging.toPath(),
        target.toPath(),
        StandardCopyOption.ATOMIC_MOVE,
        StandardCopyOption.REPLACE_EXISTING
    )
}
