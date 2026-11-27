package com.rafaelpaula.beamdocs.core.file

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The private directory of the derived editing base (page tools R3a): `cacheDir/EditingBase/`.
 * The plaintext base and its temp file exist only here. It is deliberately not a `FileProvider`
 * root (`file_paths.xml`) and not one of `ShareManager`'s document roots, so nothing in it can
 * be shared, printed or opened in another app.
 *
 * The App Lock wipe ([wipe]) and a publish ([publish]) take the same lock, and every wipe moves
 * [epoch] on: a base whose build started before a wipe is deleted instead of published.
 */
@Singleton
class EditingBaseStore(private val directoryOf: () -> File) {

    @Inject
    constructor(@ApplicationContext context: Context) : this({ File(context.cacheDir, DIRECTORY) })

    private val lock = Any()
    private var currentEpoch = 0L

    val directory: File get() = directoryOf()

    /** The wipe generation a build starts in; pass it to [publish]. */
    fun epoch(): Long = synchronized(lock) { currentEpoch }

    /** A fresh temp name for one build; nothing is written yet. */
    fun newTempFile(): File = File(directory.apply { mkdirs() }, "$PREFIX${UUID.randomUUID()}$TEMP_SUFFIX")

    /**
     * Moves the finished [temp] to a fresh base name, unless a wipe ran since [startedInEpoch];
     * then, or when the move fails, [temp] is deleted and the result is `null`.
     */
    fun publish(startedInEpoch: Long, temp: File): File? = synchronized(lock) {
        val target = File(directory, "$PREFIX${UUID.randomUUID()}$BASE_SUFFIX")
        if (startedInEpoch == currentEpoch && temp.isFile && temp.renameTo(target)) {
            target
        } else {
            temp.delete()
            null
        }
    }

    /** Whether [file] is a published base of the current epoch that still exists. */
    fun isLive(file: File, publishedInEpoch: Long): Boolean =
        synchronized(lock) { publishedInEpoch == currentEpoch } && file.isFile

    /** Deletes every file in the directory and invalidates builds in flight (App Lock). */
    fun wipe(): WipeResult = synchronized(lock) {
        currentEpoch += 1
        var deleted = 0
        var failed = 0
        directory.listFiles()?.forEach { file ->
            when {
                file.isFile && file.delete() -> deleted += 1
                file.isDirectory && file.deleteRecursively() -> Unit
                else -> failed += 1
            }
        }
        WipeResult(deletedFiles = deleted, failedDeletes = failed)
    }

    /** Counts only: no name or path leaves the wipe. */
    data class WipeResult(val deletedFiles: Int, val failedDeletes: Int)

    companion object {
        /** Not exported: see the class comment. Guarded by `FileProviderHardeningConfigTest`. */
        const val DIRECTORY = "EditingBase"
        private const val PREFIX = "base-"
        private const val TEMP_SUFFIX = ".tmp"
        private const val BASE_SUFFIX = ".pdf"
    }
}
