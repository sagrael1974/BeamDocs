package com.rafaelpaula.beamdocs.core.file

import android.content.Context
import com.rafaelpaula.beamdocs.core.common.Constants.DOCUMENTS_DIR
import com.rafaelpaula.beamdocs.core.common.Constants.THUMBNAILS_DIR
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * App-private locations the legacy deletion path is allowed to touch.
 *
 * Split out of the policy so the decision is testable without a [Context]: production derives the
 * directories from `filesDir`, tests hand it temporary directories.
 */
interface LegacyDeletionStorageLayout {
    /** Directories a legacy PDF or thumbnail locator may point into. */
    fun legacyRoots(): List<File>

    /** Directory holding encrypted deletion-intent payloads. */
    fun payloadDir(): File

    /**
     * Directory holding encrypted OCR text artifacts.
     *
     * Deliberately not one of [legacyRoots]: a stored locator may never resolve into it, and
     * that stays true. The orphan sweep reaches these files by listing this directory and
     * reading the owner out of each name, never by following a value out of the database.
     */
    fun textArtifactDir(): File
}

@Singleton
class AndroidLegacyDeletionStorageLayout @Inject constructor(
    @ApplicationContext private val context: Context
) : LegacyDeletionStorageLayout {

    /**
     * Every directory this app has ever written a document PDF or thumbnail into: the two
     * plaintext directories of the original storage layout and the two encrypted ones that
     * replaced them. Text artifacts are absent on purpose — they are removed through
     * [SecureDocumentStore.deleteTextArtifact], never through this path.
     */
    override fun legacyRoots(): List<File> = listOf(
        File(context.filesDir, DOCUMENTS_DIR),
        File(context.filesDir, THUMBNAILS_DIR),
        File(context.filesDir, SecureDocumentNaming.DOCUMENTS_DIRECTORY),
        File(context.filesDir, SecureDocumentNaming.THUMBNAILS_DIRECTORY)
    )

    override fun payloadDir(): File = File(context.filesDir, PAYLOAD_DIR)

    override fun textArtifactDir(): File =
        File(context.filesDir, SecureTextArtifactNaming.DIRECTORY)

    private companion object {
        const val PAYLOAD_DIR = "LegacyDeletionIntents"
    }
}

/**
 * Decides whether a legacy locator names something this app may delete.
 *
 * A locator recorded before the artifact registry existed is a raw path, and the deletion path
 * acts on it long after the row that produced it is gone. Nothing downstream re-checks it, so the
 * check happens here, once, and answers with a canonical [File] or with nothing:
 *
 * - `file://` is unwrapped; every other scheme (`content://` above all) is rejected — those point
 *   outside app-private storage and are never ours to delete.
 * - the path is canonicalized, so aliases (`a/./b`, `a/../a/b`) and symlinks collapse to one
 *   answer; a symlink that resolves outside every root is therefore rejected by the root check.
 * - an existing non-regular file (a directory above all) is rejected.
 *
 * A path that does not exist is accepted: the file may already be gone, and the recovery that
 * follows must be able to close such an intent instead of retrying it forever.
 */
@Singleton
class LegacyDeletionTargetPolicy @Inject constructor(
    private val layout: LegacyDeletionStorageLayout
) {
    /** The canonical file [locator] names, or `null` when it may not be deleted. */
    fun canonicalTargetOf(locator: String): File? {
        val rawPath = pathOf(locator) ?: return null
        val target = runCatching { File(rawPath).canonicalFile }.getOrNull() ?: return null
        if (target.exists() && !target.isFile) return null
        return target.takeIf { isUnderAllowedRoot(it) }
    }

    /** Whether any of [locators] names [target], aliases included. */
    fun anyNames(locators: Iterable<String>, target: File): Boolean =
        locators.any { locator -> canonicalTargetOf(locator) == target }

    private fun pathOf(locator: String): String? {
        val trimmed = locator.trim()
        if (trimmed.isBlank()) return null
        val schemeSeparator = trimmed.indexOf(SCHEME_SEPARATOR)
        if (schemeSeparator < 0) return trimmed
        val scheme = trimmed.substring(0, schemeSeparator)
        if (!scheme.equals(FILE_SCHEME, ignoreCase = true)) return null
        // No host form was ever written, so everything after the scheme is the path itself.
        // A relative remainder canonicalizes against the working directory and is then
        // rejected by the root check, so it needs no separate rule here.
        return trimmed.substring(schemeSeparator + SCHEME_SEPARATOR.length)
            .takeIf { it.isNotBlank() }
    }

    private fun isUnderAllowedRoot(target: File): Boolean =
        layout.legacyRoots().any { root ->
            val canonicalRoot = runCatching { root.canonicalFile }.getOrNull() ?: return@any false
            target != canonicalRoot && target.toPath().startsWith(canonicalRoot.toPath())
        }

    private companion object {
        const val SCHEME_SEPARATOR = "://"
        const val FILE_SCHEME = "file"
    }
}
