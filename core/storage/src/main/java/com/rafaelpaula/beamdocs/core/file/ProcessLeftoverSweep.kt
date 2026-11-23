package com.rafaelpaula.beamdocs.core.file

import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Removes the plaintext temps that an earlier, killed process left in `cacheDir` (SEC2e).
 *
 * Every writer deletes its own temp in a `finally`, so a temp outlives its writer only when the
 * process dies in between. Only families whose names are never reused are swept, and only files
 * whose last-modified time is readable and earlier than [processStartMillis] minus
 * [PROCESS_LEFTOVER_MARGIN_MILLIS]: a file written by this process, even after the wall clock moved
 * back inside the margin, is kept.
 */
interface ProcessLeftoverSweep {
    suspend fun sweep(processStartMillis: Long): ProcessLeftoverSweepResult
}

/** Counts only: no name or path ever leaves the sweep. [kept] counts the app's own names only. */
data class ProcessLeftoverSweepResult(
    val removed: Int,
    val kept: Int,
    val failed: Int
) {
    operator fun plus(other: ProcessLeftoverSweepResult): ProcessLeftoverSweepResult =
        ProcessLeftoverSweepResult(removed + other.removed, kept + other.kept, failed + other.failed)

    companion object {
        val NONE = ProcessLeftoverSweepResult(removed = 0, kept = 0, failed = 0)
    }
}

/**
 * One writer's never-reused plaintext temp names. The writer recognises its own names; the sweep
 * looks only at direct children of [directoryIn] that [isLeftoverName] accepts.
 */
interface ProcessLeftoverOwner {
    fun directoryIn(cacheDir: File): File
    fun isLeftoverName(fileName: String): Boolean
}

/**
 * The wall-clock time this process started, fixed once in `Application.onCreate` and only read
 * afterwards: the sweep receives it and never takes the clock itself, so a sweep that runs late
 * cannot move its own boundary forward over files this process wrote.
 */
@Singleton
class ProcessStartBoundary @Inject constructor() {
    private val millis = AtomicLong(UNSET)

    /** Stores [nowMillis] on the first call; every later call keeps the first value. */
    fun record(nowMillis: Long) {
        millis.compareAndSet(UNSET, nowMillis)
    }

    fun millisOrNull(): Long? = millis.get().takeIf { it != UNSET }

    private companion object {
        const val UNSET = Long.MIN_VALUE
    }
}

/**
 * The mechanics every owner shares: direct children only, regular files only (never a link,
 * never a directory, no recursion), and a deletion through [deleteFile] so a failure is counted.
 */
internal class ProcessLeftoverDirectorySweep(
    private val deleteFile: (File) -> Boolean
) {
    fun sweep(owner: ProcessLeftoverOwner, cacheDir: File, processStartMillis: Long): ProcessLeftoverSweepResult {
        val cutoff = processStartMillis - PROCESS_LEFTOVER_MARGIN_MILLIS
        val children = owner.directoryIn(cacheDir).listFiles() ?: return ProcessLeftoverSweepResult.NONE
        var removed = 0
        var kept = 0
        var failed = 0
        children.forEach { file ->
            if (!owner.isLeftoverName(file.name)) return@forEach
            if (!Files.isRegularFile(file.toPath(), LinkOption.NOFOLLOW_LINKS)) return@forEach
            val modified = file.lastModified()
            if (modified <= 0L || modified >= cutoff) {
                kept += 1
                return@forEach
            }
            if (runCatching { deleteFile(file) }.getOrDefault(false)) removed += 1 else failed += 1
        }
        return ProcessLeftoverSweepResult(removed = removed, kept = kept, failed = failed)
    }
}

/** How far before the process start a leftover must be: covers a wall clock moved back meanwhile. */
const val PROCESS_LEFTOVER_MARGIN_MILLIS: Long = 10 * 60 * 1000L

/** `UUID.randomUUID().toString()`, the suffix most temp families carry. */
internal const val RANDOM_UUID_PATTERN: String =
    "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"
