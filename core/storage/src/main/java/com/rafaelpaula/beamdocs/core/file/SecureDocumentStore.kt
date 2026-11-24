package com.rafaelpaula.beamdocs.core.file

import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import java.io.Closeable
import java.io.File
import java.util.UUID

interface SecureDocumentStore {
    /**
     * Removes expired readable PDF and thumbnail cache entries and expired share-name metadata.
     *
     * Implementations perform blocking file work, so callers must invoke this from their
     * repository-owned IO dispatcher.
     */
    fun cleanupExpiredCaches() = Unit

    fun savePdf(sourceUri: OperationalUri, fileName: String): String?

    fun <T> withReadablePdf(
        pdfPath: String,
        purpose: ReadablePdfPurpose,
        block: (File) -> T
    ): T?

    suspend fun <T> withReadablePdfSuspending(
        pdfPath: String,
        purpose: ReadablePdfPurpose,
        block: suspend (File) -> T
    ): T?

    fun openReadablePdfScope(
        pdfPath: String,
        purpose: ReadablePdfPurpose
    ): ReadablePdfScope? = null

    fun createShareablePdfCopy(pdfPath: String, purpose: ReadablePdfPurpose): File?

    fun isSecurePath(path: String): Boolean

    fun exists(path: String): Boolean

    /** Internal storage lookup for an opaque registry key; callers never derive a path from a ref. */
    fun artifactPath(storageKey: String, kind: ArtifactKind): String? = null

    /**
     * Makes an encrypted, key-addressed copy without changing the source. The materializer commits
     * the database pointer only after this succeeds, then removes the old file as its final step.
     */
    fun copyArtifactToStorageKey(
        sourcePath: String,
        storageKey: String,
        kind: ArtifactKind
    ): SecureArtifactCopyResult = SecureArtifactCopyResult.Failed

    /**
     * Plaintext size of the artifact at [path], without materializing a readable copy. Callers that
     * must declare exact sizes before reading (encrypted backup manifests) rely on this; the
     * envelope overhead is owned here, never by the caller. Returns `null` when the artifact is
     * missing or its on-disk format is unrecognized.
     */
    fun plaintextSizeOf(path: String): Long? =
        File(path).takeIf { it.exists() && it.isFile }?.length()

    fun validatePdf(pdfPath: String): PdfValidationResult

    fun generateThumbnail(pdfPath: String): String?

    fun readableThumbnailPath(thumbnailPath: String): String = thumbnailPath

    fun saveTextArtifact(documentId: Long, kind: SecureTextArtifactKind, text: String): String?

    fun readTextArtifact(ref: String?): String?

    /**
     * Deletes the stored text artifact [ref] names and answers whether nothing of it is left (SEC2j).
     * Like [deleteArtifact], the answer is the end state: a blank value, a value that names no file,
     * a missing file, or a file gone despite a throw is `true` without a log. A value that names an
     * existing file which is not an encrypted text artifact (inline text, a legacy or corrupt value)
     * is never deleted and is `true` without a log: it is not this store's to remove. An encrypted
     * file that stays, a throw that leaves it, or an end state that cannot be read is `false` with
     * one safe code and nothing else.
     */
    fun deleteTextArtifact(ref: String?): Boolean

    fun createDocumentFile(fileName: String): File

    /**
     * Deletes the artifact at [path] and answers whether the file is gone afterwards. The answer
     * follows the end state, not the delete call: a file that was already missing, or that another
     * cleaner removed first, is gone. A failed delete, or an end state that cannot be read, gives
     * `false`.
     */
    fun deleteArtifact(path: String): Boolean
}

sealed interface SecureArtifactCopyResult {
    data object Created : SecureArtifactCopyResult
    data object AlreadyPresent : SecureArtifactCopyResult
    data object SourceMissing : SecureArtifactCopyResult
    data object Failed : SecureArtifactCopyResult
}

class ReadablePdfScope(
    val file: File,
    private val onClose: () -> Unit = {}
) : Closeable {
    override fun close() {
        onClose()
    }
}

enum class ReadablePdfPurpose {
    BACKUP,
    OCR,
    POST_SCAN_PREVIEW,
    VIEWER_SESSION,
    SIGNING,
    SHARE,
    EXPORT,
    VIEW,
    PRINT,
    VALIDATION,
    THUMBNAIL
}

enum class SecureTextArtifactKind {
    OCR_LAYOUT,
    OCR_TEXT_SNAPSHOT,
    OCR_QUALITY_SUMMARY,
    OCR_DERIVED_ENTITIES,
    OCR_DERIVED_SEGMENTS,
    OCR_DERIVED_SMART_SUMMARY
}

/**
 * On-disk shape of a stored text artifact.
 *
 * The columns that hold these values — `document_ocr_artifacts.layoutJson` and its siblings — hold
 * *either* a path to a stored artifact *or* the text inline, and [readTextArtifact] tells them apart
 * by asking the filesystem. The database migration of slice 4B cannot ask (ADR-3), so it matches on
 * this shape instead. Both readings therefore have to agree on one owner for it, which is this
 * object.
 */
object SecureTextArtifactNaming {
    const val DIRECTORY = "SecureTextArtifacts"
    const val EXTENSION = "bdtxt"

    private const val PREFIX = "document_"

    /**
     * The document a text artifact was written for, read back from its file name, or `null` when
     * the name is not one this app wrote.
     *
     * `saveTextArtifact` names every file `document_<id>_<kind>.bdtxt` and may append a uniqueness
     * suffix, so the id is the digits between the prefix and the next underscore -- and nothing
     * else counts. A name is rejected outright unless it carries the prefix, the extension, and an
     * id that is entirely digits and fits a `Long`. This is what stands between an orphan sweep and
     * a file it has no business touching, so it refuses anything it cannot read exactly.
     */
    fun documentIdOf(fileName: String): Long? {
        if (!fileName.startsWith(PREFIX)) return null
        if (!fileName.endsWith(".$EXTENSION")) return null
        val afterPrefix = fileName.substring(PREFIX.length)
        val idText = afterPrefix.substringBefore('_', missingDelimiterValue = "")
        if (idText.isEmpty() || idText.length > MAX_ID_DIGITS) return null
        if (!idText.all { it in '0'..'9' }) return null
        return idText.toLongOrNull()
    }

    /**
     * Whether a text artifact holds a retired derived OCR cache (D1b): a name [documentIdOf]
     * accepts whose kind is one of the `OCR_DERIVED_*` kinds, uniqueness suffix and all. The
     * canonical OCR kinds never match, so this cannot reach the layout, snapshot or quality summary
     * of a living document.
     */
    fun isOcrDerivedCache(fileName: String): Boolean {
        if (documentIdOf(fileName) == null) return false
        return fileName.substring(PREFIX.length).substringAfter('_').startsWith(OCR_DERIVED_KIND_PREFIX)
    }

    /**
     * Whether a text artifact holds one of the three canonical OCR results a document's
     * `document_ocr_artifacts` columns name (SEC2j): a name [documentIdOf] accepts whose kind is
     * exactly the layout, the text snapshot or the quality summary, bare or with the
     * `FileNamingUtils.getUniqueName` suffix ` (<n>)` a reprocess appends. Derived caches, registry
     * keys and any other shape never match.
     */
    fun isOcrResult(fileName: String): Boolean {
        if (documentIdOf(fileName) == null) return false
        val kind = fileName.substring(PREFIX.length).substringAfter('_').removeSuffix(".$EXTENSION")
        return OCR_RESULT_KIND.matches(kind)
    }

    /**
     * A plaintext temp name for the artifact [artifactName] in `cacheDir`, unique per call so no two
     * writers or readers ever share one: `<artifact name>-<uuid>.txt`.
     */
    fun plaintextTempName(artifactName: String): String = "$artifactName-${UUID.randomUUID()}.txt"

    /**
     * Whether [fileName] is a plaintext temp of a stored text artifact: a name
     * [plaintextTempName] gives, or the `<artifact name>.plain` write temp of builds before SEC2e.
     * The artifact part must be a name [documentIdOf] accepts.
     */
    fun isPlaintextTempName(fileName: String): Boolean {
        if (fileName.endsWith(LEGACY_WRITE_TEMP_SUFFIX)) {
            return documentIdOf(fileName.removeSuffix(LEGACY_WRITE_TEMP_SUFFIX)) != null
        }
        val match = PLAINTEXT_TEMP_NAME.matchEntire(fileName) ?: return false
        return documentIdOf(match.groupValues[1]) != null
    }

    private const val LEGACY_WRITE_TEMP_SUFFIX = ".plain"
    private val PLAINTEXT_TEMP_NAME = Regex("(.+)-$RANDOM_UUID_PATTERN\\.txt")
    private const val MAX_ID_DIGITS = 19
    private const val OCR_DERIVED_KIND_PREFIX = "ocr_derived_"
    private val OCR_RESULT_KIND = Regex(
        listOf(
            SecureTextArtifactKind.OCR_LAYOUT,
            SecureTextArtifactKind.OCR_TEXT_SNAPSHOT,
            SecureTextArtifactKind.OCR_QUALITY_SUMMARY
        ).joinToString(separator = "|", prefix = "(", postfix = ")( \\([1-9][0-9]*\\))?") { it.name.lowercase() }
    )
}

/**
 * Directory names of the encrypted document layout.
 *
 * The store that writes them is not their only reader: the legacy deletion path has to know which
 * directories a stored locator may point into, and a second copy of these names there would be a
 * second place to update when the layout moves.
 */
object SecureDocumentNaming {
    const val DOCUMENTS_DIRECTORY = "SecureDocuments"
    const val THUMBNAILS_DIRECTORY = "SecureThumbnails"

    /** Extension of every encrypted thumbnail, key-addressed or a render source. */
    const val THUMBNAIL_EXTENSION = "bdthumb"
}
