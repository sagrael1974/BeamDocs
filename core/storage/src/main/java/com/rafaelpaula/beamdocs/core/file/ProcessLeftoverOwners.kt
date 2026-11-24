package com.rafaelpaula.beamdocs.core.file

import com.rafaelpaula.beamdocs.core.common.Constants.DOCUMENTS_DIR
import com.rafaelpaula.beamdocs.core.common.Constants.PDF_EXTENSION
import com.rafaelpaula.beamdocs.core.common.Constants.THUMBNAIL_EXTENSION
import com.rafaelpaula.beamdocs.core.common.Constants.THUMBNAILS_DIR
import java.io.File
import javax.inject.Inject

/** `SecureDocumentRead/pdf-<key>-<uuid>.tmp`, the decrypt temp of [ReadablePdfCache]. */
class ReadablePdfDecryptTempOwner @Inject constructor() : ProcessLeftoverOwner {
    override fun directoryIn(cacheDir: File, filesDir: File): File = File(cacheDir, ReadablePdfCache.DIRECTORY)

    override fun isLeftoverName(fileName: String): Boolean = ReadablePdfCache.isDecryptTempName(fileName)
}

/** `FirstPagePreviewCache/fpv-<slotKey>-<ms>.tmp`, the JPEG temp of the first-page preview cache. */
class FirstPagePreviewTempOwner @Inject constructor() : ProcessLeftoverOwner {
    override fun directoryIn(cacheDir: File, filesDir: File): File = File(cacheDir, PdfFirstPagePreviewCache.CACHE_DIR_NAME)

    override fun isLeftoverName(fileName: String): Boolean = FirstPagePreviewTempName.matches(fileName)
}

/** `cacheDir/<artifact name>-<uuid>.txt` and the older `<artifact name>.plain` of OCR text artifacts. */
class SecureTextArtifactTempOwner @Inject constructor() : ProcessLeftoverOwner {
    override fun directoryIn(cacheDir: File, filesDir: File): File = cacheDir

    override fun isLeftoverName(fileName: String): Boolean =
        SecureTextArtifactNaming.isPlaintextTempName(fileName)
}

/** Plaintext PDFs produced during local processing before adoption into secure storage. */
class PlaintextPdfLeftoverOwner @Inject constructor() : ProcessLeftoverOwner {
    override fun directoryIn(cacheDir: File, filesDir: File): File = File(filesDir, DOCUMENTS_DIR)

    override fun isLeftoverName(fileName: String): Boolean = fileName.endsWith(PDF_EXTENSION)
}

/** The intermediate JPEGs that [PdfFileManager] renders before they are encrypted. */
class PlaintextThumbnailLeftoverOwner @Inject constructor() : ProcessLeftoverOwner {
    override fun directoryIn(cacheDir: File, filesDir: File): File = File(filesDir, THUMBNAILS_DIR)

    override fun isLeftoverName(fileName: String): Boolean = fileName.endsWith(THUMBNAIL_EXTENSION)
}

/**
 * `mlkit_docscan_ui_client/<scan>.pdf`, the whole scan the ML Kit scanner leaves in plaintext
 * (SEC2i). [AndroidScannerOutputCleaner] removes it after a successful import or signature; this
 * owner takes what that left (import failure, cancellation after commit, a failed cleanup).
 */
class MlKitScannerOutputOwner @Inject constructor() : ProcessLeftoverOwner {
    override fun directoryIn(cacheDir: File, filesDir: File): File = File(cacheDir, MLKIT_SCANNER_CACHE_DIR)

    override fun isLeftoverName(fileName: String): Boolean = fileName.endsWith(PDF_EXTENSION, ignoreCase = true)
}

/**
 * The temp name of a first-page preview write: `<cache entry>-<ms>.tmp`. The millisecond suffix
 * keeps it apart from the live `fpv-<slotKey>.jpg` and `.meta` entries.
 */
internal object FirstPagePreviewTempName {
    fun of(cacheFile: File, millis: Long): String = "${cacheFile.nameWithoutExtension}-$millis.tmp"

    fun matches(fileName: String): Boolean = PATTERN.matches(fileName)

    private val PATTERN = Regex("fpv-[0-9a-f]+-[0-9]+\\.tmp")
}
