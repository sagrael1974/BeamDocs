package com.rafaelpaula.beamdocs.core.file

import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import com.rafaelpaula.beamdocs.core.common.ElapsedRealtime
import java.time.Clock
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.ComparableTimeMark
import kotlin.time.TimeSource

/**
 * Removes plaintext operation files that an earlier process left in private app storage.
 *
 * A file may outlive its operation because of process death or incomplete cleanup. Time-based
 * families must leave existing files intact and give new writes fresh modification times. The
 * sweep deletes only files with a readable last-modified time earlier than [processStartMillis]
 * minus [PROCESS_LEFTOVER_MARGIN_MILLIS]. That margin protects writes made after a small clock
 * rollback. A `null` boundary (the wall clock moved back past the margin) skips those families.
 *
 * Families whose writer tracks its runs in this process ([LiveRunLeftoverOwner], SEC2e2) are swept
 * by liveness instead, whatever the boundary: they need no clock.
 */
interface ProcessLeftoverSweep {
    suspend fun sweep(processStartMillis: Long?): ProcessLeftoverSweepResult
}

/**
 * A writer that registers each of its runs in this process before the run's first byte (SEC2e2).
 * A file of a run that is not active in this process is dead: the app has one process, so no other
 * process can own it. The owner lists its directory and checks liveness under its own lock, so a
 * run registering meanwhile is never touched; no time boundary is involved.
 */
interface LiveRunLeftoverOwner {
    /** Removes the owner's files whose run is not active; counts only, [ProcessLeftoverSweepResult.kept] for live runs. */
    fun sweepDeadRuns(cacheDir: File): ProcessLeftoverSweepResult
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
 * One writer's plaintext operation files. The writer recognises its own names; the sweep
 * looks only at direct children of [directoryIn] that [isLeftoverName] accepts.
 */
interface ProcessLeftoverOwner {
    fun directoryIn(cacheDir: File, filesDir: File): File
    fun isLeftoverName(fileName: String): Boolean
}

/**
 * The wall-clock time this process started, fixed once in `Application.onCreate` and only read
 * afterwards: the sweep receives it and never takes the clock itself, so a sweep that runs late
 * cannot move its own boundary forward over files this process wrote.
 *
 * The margin covers a wall clock moved back by up to [PROCESS_LEFTOVER_MARGIN_MILLIS]. A larger
 * step back would make this process's own temps look older than the boundary, so
 * [millisOrNull] answers `null` (no sweep) when the wall clock has fallen behind the elapsed real
 * time since [record] by more than the margin.
 */
@Singleton
class ProcessStartBoundary @Inject constructor(
    private val clock: Clock,
    @param:ElapsedRealtime private val elapsedRealtime: TimeSource.WithComparableMarks
) {
    private val recorded = AtomicReference<Recorded?>(null)

    /** Stores the current wall-clock time on the first call; every later call keeps the first value. */
    fun record() {
        recorded.compareAndSet(null, Recorded(clock.millis(), elapsedRealtime.markNow()))
    }

    /** The recorded boundary, or `null` when none was recorded or the wall clock moved back past the margin. */
    fun millisOrNull(): Long? {
        val start = recorded.get() ?: return null
        val wallElapsedMillis = clock.millis() - start.wallMillis
        val realElapsedMillis = start.mark.elapsedNow().inWholeMilliseconds
        if (realElapsedMillis - wallElapsedMillis > PROCESS_LEFTOVER_MARGIN_MILLIS) return null
        return start.wallMillis
    }

    private class Recorded(val wallMillis: Long, val mark: ComparableTimeMark)
}

/**
 * The mechanics every owner shares: direct children only, regular files only (never a link,
 * never a directory, no recursion), and a deletion through [deleteFile] so a failure is counted.
 */
internal class ProcessLeftoverDirectorySweep(
    private val deleteFile: (File) -> Boolean
) {
    fun sweep(
        owner: ProcessLeftoverOwner,
        cacheDir: File,
        filesDir: File,
        processStartMillis: Long
    ): ProcessLeftoverSweepResult {
        val cutoff = processStartMillis - PROCESS_LEFTOVER_MARGIN_MILLIS
        val directory = owner.directoryIn(cacheDir, filesDir)
        if (!Files.isDirectory(directory.toPath(), LinkOption.NOFOLLOW_LINKS)) {
            return ProcessLeftoverSweepResult.NONE
        }
        val children = directory.listFiles() ?: return ProcessLeftoverSweepResult.NONE
        var removed = 0
        var kept = 0
        var failed = 0
        children.forEach { file ->
            if (!owner.isLeftoverName(file.name)) return@forEach
            // One file that cannot be inspected or deleted is counted and does not end the family.
            try {
                if (!Files.isRegularFile(file.toPath(), LinkOption.NOFOLLOW_LINKS)) return@forEach
                val modified = file.lastModified()
                if (modified <= 0L || modified >= cutoff) {
                    kept += 1
                    return@forEach
                }
                if (deleteFile(file)) removed += 1 else failed += 1
            } catch (e: Exception) {
                failed += 1
            }
        }
        return ProcessLeftoverSweepResult(removed = removed, kept = kept, failed = failed)
    }
}

/** How far before the process start a leftover must be: covers a wall clock moved back meanwhile. */
const val PROCESS_LEFTOVER_MARGIN_MILLIS: Long = 10 * 60 * 1000L

/** `UUID.randomUUID().toString()`, the suffix most temp families carry. */
internal const val RANDOM_UUID_PATTERN: String =
    "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"
