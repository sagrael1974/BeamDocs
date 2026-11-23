package com.rafaelpaula.beamdocs.core.file

import java.io.File
import javax.inject.Inject

/** `SecureDocumentRead/pdf-<key>-<uuid>.tmp`, the decrypt temp of [ReadablePdfCache]. */
class ReadablePdfDecryptTempOwner @Inject constructor() : ProcessLeftoverOwner {
    override fun directoryIn(cacheDir: File): File = File(cacheDir, ReadablePdfCache.DIRECTORY)

    override fun isLeftoverName(fileName: String): Boolean = ReadablePdfCache.isDecryptTempName(fileName)
}

/** `FirstPagePreviewCache/fpv-<slotKey>-<ms>.tmp`, the JPEG temp of the first-page preview cache. */
class FirstPagePreviewTempOwner @Inject constructor() : ProcessLeftoverOwner {
    override fun directoryIn(cacheDir: File): File = File(cacheDir, PdfFirstPagePreviewCache.CACHE_DIR_NAME)

    override fun isLeftoverName(fileName: String): Boolean = FirstPagePreviewTempName.matches(fileName)
}

/** `cacheDir/<artifact name>-<uuid>.txt` and the older `<artifact name>.plain` of OCR text artifacts. */
class SecureTextArtifactTempOwner @Inject constructor() : ProcessLeftoverOwner {
    override fun directoryIn(cacheDir: File): File = cacheDir

    override fun isLeftoverName(fileName: String): Boolean =
        SecureTextArtifactNaming.isPlaintextTempName(fileName)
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
