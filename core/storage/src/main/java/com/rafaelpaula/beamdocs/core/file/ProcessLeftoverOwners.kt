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

/**
 * `EditingBase/`, the derived editing base and its build temps (page tools R3a). The directory is
 * dedicated, so every direct child an earlier process left there is a leftover, whatever its name.
 */
class EditingBaseLeftoverOwner @Inject constructor() : ProcessLeftoverOwner {
    override fun directoryIn(cacheDir: File, filesDir: File): File = File(cacheDir, EditingBaseStore.DIRECTORY)

    override fun isLeftoverName(fileName: String): Boolean = true
}

/** `FirstPagePreviewCache/fpe-<slotKey>-<ms>.tmp`, the encrypted-envelope temp of the first-page preview cache. */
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
 * The temp name of a first-page preview write: `fpe-<slotKey>-<ms>.tmp`, an encrypted envelope
 * until it is published. The millisecond suffix keeps it apart from the live `fpe-<slotKey>.enc`
 * and `.meta` entries. Legacy `fpv-` temps are purged by name by [FirstPagePreviewDiskStore].
 */
internal object FirstPagePreviewTempName {
    fun of(slotKey: String, millis: Long): String = "${FirstPagePreviewDiskStore.ENTRY_PREFIX}$slotKey-$millis.tmp"

    fun matches(fileName: String): Boolean = PATTERN.matches(fileName)

    private val PATTERN = Regex("fpe-[0-9a-f]+-[0-9]+\\.tmp")
}
