package com.rafaelpaula.beamdocs.backup.data

import com.rafaelpaula.beamdocs.core.file.LiveRunLeftoverOwner
import com.rafaelpaula.beamdocs.core.file.ProcessLeftoverSweepResult
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The process-wide registry of active restore runs and the only owner of the restore staging
 * directory, `cacheDir/BdbakRestoreStaging` (SEC2e2).
 *
 * Each run registers a random `runId` before its first byte ([begin]) and names its decrypted
 * entries `<runId>-<n>.pdf`. [end] deletes every file carrying its `runId`, including one whose
 * write failed halfway, then unregisters; the directory itself stays. Runs therefore never touch
 * each other's files: a cancelled run still in blocking IO cannot wipe a newer one.
 *
 * A staging file whose run is not active in this process is dead, whatever its age: the app has one
 * process. [sweepDeadRuns] removes such files, and the `entry_<n>.pdf` names of builds before
 * SEC2e2, at restore start and in the startup maintenance. Listing, the liveness check and the
 * deletion run under the registry lock, so a run registering meanwhile is never touched.
 *
 * Restore staging is deliberately left out of the App Lock wipe (decision A): a restore keeps
 * running while the app is in the background.
 */
@Singleton
class RestoreStagingRuns internal constructor(
    private val privacyLogger: PrivacyLogger,
    private val writeFile: (File, ByteArray) -> Unit,
    private val deleteFile: (File) -> Boolean
) : LiveRunLeftoverOwner {

    @Inject
    constructor(privacyLogger: PrivacyLogger) : this(privacyLogger, File::writeBytes, File::delete)

    private val lock = Any()
    private val active = HashSet<String>()

    /** Registers a new run before anything is written; the caller [end]s it in a `finally`. */
    internal fun begin(cacheDir: File): RestoreStagingRun {
        val runId = UUID.randomUUID().toString()
        synchronized(lock) { active += runId }
        return RestoreStagingRun(runId, stagingDirectory(cacheDir), writeFile)
    }

    /** Deletes every file of [run] by its `runId`, a half-written one included, then unregisters it. */
    internal fun end(run: RestoreStagingRun) {
        try {
            run.directory.listFiles()
                ?.filter { file -> runIdOf(file.name) == run.runId }
                ?.forEach { file -> runCatching { deleteFile(file) } }
        } finally {
            synchronized(lock) { active -= run.runId }
        }
    }

    override fun sweepDeadRuns(cacheDir: File): ProcessLeftoverSweepResult {
        val result = synchronized(lock) { sweepLocked(stagingDirectory(cacheDir)) }
        privacyLogger.debug(
            SafeErrorCode.of(SWEEP_EVENT),
            PrivacyMetadata.of(
                "removed" to PrivacySafeString.count(result.removed),
                "kept" to PrivacySafeString.count(result.kept),
                "failed" to PrivacySafeString.count(result.failed)
            )
        )
        return result
    }

    private fun sweepLocked(directory: File): ProcessLeftoverSweepResult {
        val children = directory.listFiles() ?: return ProcessLeftoverSweepResult.NONE
        var removed = 0
        var kept = 0
        var failed = 0
        children.forEach { file ->
            val owned = runIdOf(file.name) ?: return@forEach
            try {
                if (!Files.isRegularFile(file.toPath(), LinkOption.NOFOLLOW_LINKS)) return@forEach
                if (owned != LEGACY_RUN && owned in active) {
                    kept += 1
                } else if (deleteFile(file)) {
                    removed += 1
                } else {
                    failed += 1
                }
            } catch (e: Exception) {
                failed += 1
            }
        }
        return ProcessLeftoverSweepResult(removed = removed, kept = kept, failed = failed)
    }

    internal companion object {
        const val STAGING_DIR = "BdbakRestoreStaging"
        const val SWEEP_EVENT = "restore_staging_sweep"

        fun stagingDirectory(cacheDir: File): File = File(cacheDir, STAGING_DIR)

        /** The run a staging name belongs to, [LEGACY_RUN] for the pre-SEC2e2 shape, `null` for a foreign name. */
        fun runIdOf(fileName: String): String? {
            RUN_ENTRY.matchEntire(fileName)?.let { return it.groupValues[1] }
            return if (LEGACY_ENTRY.matches(fileName)) LEGACY_RUN else null
        }

        private const val LEGACY_RUN = ""
        private val RUN_ENTRY =
            Regex("([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})-(?:0|[1-9][0-9]{0,8})\\.pdf")
        private val LEGACY_ENTRY = Regex("entry_[0-9]+\\.pdf")
    }
}

/** One registered restore run: its entries are written only through [writeEntry], under its `runId`. */
internal class RestoreStagingRun(
    val runId: String,
    val directory: File,
    private val writeFile: (File, ByteArray) -> Unit
) {
    /** Writes the [index]th staged entry; on a failure the half-written file is the run's to delete. */
    fun writeEntry(index: Int, bytes: ByteArray): File {
        directory.mkdirs()
        return File(directory, "$runId-$index.pdf").also { file -> writeFile(file, bytes) }
    }
}
