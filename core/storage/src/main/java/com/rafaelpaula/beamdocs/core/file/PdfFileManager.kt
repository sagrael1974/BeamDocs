package com.rafaelpaula.beamdocs.core.file

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.rafaelpaula.beamdocs.core.common.Constants.DOCUMENTS_DIR
import com.rafaelpaula.beamdocs.core.common.Constants.THUMBNAIL_EXTENSION
import com.rafaelpaula.beamdocs.core.common.Constants.THUMBNAILS_DIR
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import android.os.StatFs
import android.system.ErrnoException
import android.system.OsConstants

class NotEnoughSpaceException : IOException("Not enough space on device")

sealed interface PdfValidationError {
    data object FileMissing : PdfValidationError
    data object TooLarge : PdfValidationError
    data object Empty : PdfValidationError
    data object TooManyPages : PdfValidationError
    data object Unreadable : PdfValidationError
}

sealed interface PdfValidationResult {
    data class Valid(val pageCount: Int, val sizeBytes: Long) : PdfValidationResult
    data class Invalid(val error: PdfValidationError) : PdfValidationResult
}

class PdfFileManager(
    private val context: Context,
    private val privacyLogger: PrivacyLogger = PrivacyLogger()
) {

    val documentsDir: File
        get() = File(context.filesDir, DOCUMENTS_DIR).also { it.mkdirs() }

    val thumbnailsDir: File
        get() = File(context.filesDir, THUMBNAILS_DIR).also { it.mkdirs() }

    /** Generate a default file name based on current timestamp and tier. */
    fun generateFileName(isPro: Boolean = false): String {
        return FileNamingUtils.generateFileName(isPro)
    }

    /**
     * Copy a PDF from [sourceUri] (e.g. from ML Kit) into app-specific storage.
     * Returns the destination file URI string or null on failure.
     */
    fun savePdf(sourceUri: Uri, fileName: String): String? {
        val destFile = createDocumentFile(fileName)
        return try {

            // Check available space
            val pfd = context.contentResolver.openFileDescriptor(sourceUri, "r")
            val requiredBytes = pfd?.statSize ?: 0L
            pfd?.close()

            val stat = StatFs(documentsDir.absolutePath)
            val availableBytes = stat.availableBlocksLong * stat.blockSizeLong

            // Buffer of ~10MB
            if (availableBytes < requiredBytes + 10_000_000) {
                throw NotEnoughSpaceException()
            }

            val inputStream = context.contentResolver.openInputStream(sourceUri) ?: return null
            inputStream.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            }
            destFile.absolutePath
        } catch (e: NotEnoughSpaceException) {
            privacyLogger.error(SafeErrorCode.of("pdf_save_no_space"))
            throw e // rethrow to be caught by ViewModel
        } catch (e: Exception) {
            privacyLogger.error(SafeErrorCode.of("pdf_save_copy_failed"))
            destFile.takeIf { it.exists() }?.delete() // Cleanup partial file
            if (e.hasErrno(OsConstants.ENOSPC)) throw NotEnoughSpaceException()
            null
        }
    }

    fun validatePdfFile(
        pdfPath: String,
        maxBytes: Long = PdfProcessingPolicy.MAX_PDF_FILE_BYTES,
        maxPages: Int = PdfProcessingPolicy.MAX_PDF_PAGES
    ): PdfValidationResult {
        val pdfFile = File(pdfPath)
        if (!pdfFile.exists()) return PdfValidationResult.Invalid(PdfValidationError.FileMissing)
        if (!PdfProcessingPolicy.isWithinFileSizeLimit(pdfFile.length()) || pdfFile.length() > maxBytes) {
            return PdfValidationResult.Invalid(PdfValidationError.TooLarge)
        }

        return try {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    when {
                        renderer.pageCount <= 0 -> PdfValidationResult.Invalid(PdfValidationError.Empty)
                        !PdfProcessingPolicy.isWithinPageLimit(renderer.pageCount) ||
                            renderer.pageCount > maxPages -> PdfValidationResult.Invalid(PdfValidationError.TooManyPages)
                        else -> PdfValidationResult.Valid(
                            pageCount = renderer.pageCount,
                            sizeBytes = pdfFile.length()
                        )
                    }
                }
            }
        } catch (e: Exception) {
            privacyLogger.warn(SafeErrorCode.of("pdf_validation_unreadable"))
            PdfValidationResult.Invalid(PdfValidationError.Unreadable)
        }
    }

    /**
     * Generate a thumbnail JPG from the first page of the PDF at [pdfPath].
     * Returns the thumbnail file path or null on failure.
     */
    fun generateThumbnail(pdfPath: String): String? {
        return try {
            val pdfFile = File(pdfPath)
            val thumbFile = createThumbnailFile(pdfFile.nameWithoutExtension + THUMBNAIL_EXTENSION)
            val pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(pfd)
            val page = renderer.openPage(0)

            val width = 400
            val height = (width.toFloat() / page.width * page.height).toInt()
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(Color.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

            FileOutputStream(thumbFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
            }
            page.close()
            renderer.close()
            pfd.close()
            bitmap.recycle()

            thumbFile.absolutePath
        } catch (e: Exception) {
            privacyLogger.warn(SafeErrorCode.of("pdf_thumbnail_render_failed"))
            null
        }
    }

    fun createDocumentFile(fileName: String): File {
        val safeFileName = FileNamingUtils.sanitizePdfFileName(fileName)
        val uniqueName = FileNamingUtils.getUniqueName(safeFileName) { name ->
            File(documentsDir, name).exists()
        }
        return File(documentsDir, uniqueName)
    }

    fun createThumbnailFile(fileName: String): File {
        val uniqueName = FileNamingUtils.getUniqueName(fileName) { name ->
            File(thumbnailsDir, name).exists()
        }
        return File(thumbnailsDir, uniqueName)
    }

    fun getPageCount(pdfPath: String): Int {
        return try {
            val pfd = ParcelFileDescriptor.open(File(pdfPath), ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(pfd)
            val count = renderer.pageCount
            renderer.close()
            pfd.close()
            count
        } catch (e: Exception) {
            privacyLogger.warn(SafeErrorCode.of("pdf_page_count_unreadable"))
            1
        }
    }

    /** Rename a PDF file, returns the new path or null on failure. */
    fun renameFile(currentPath: String, newName: String): String? {
        return try {
            val currentFile = File(currentPath)
            val newFileName = FileNamingUtils.sanitizePdfFileName(newName)

            // If the name is already correct, do nothing
            if (currentFile.name == newFileName) return currentPath

            val uniqueName = FileNamingUtils.getUniqueName(newFileName) { name ->
                File(documentsDir, name).exists()
            }
            val newFile = File(documentsDir, uniqueName)
            if (currentFile.renameTo(newFile)) newFile.absolutePath else null
        } catch (e: Exception) {
            privacyLogger.error(SafeErrorCode.of("pdf_rename_failed"))
            null
        }
    }

    /** Delete a file by its path. Silently ignores missing files. */
    fun deleteFile(path: String) {
        try {
            File(path).takeIf { it.exists() }?.delete()
        } catch (e: Exception) {
            privacyLogger.error(SafeErrorCode.of("pdf_delete_failed"))
        }
    }

    private fun Throwable.hasErrno(errno: Int): Boolean {
        var current: Throwable? = this
        while (current != null) {
            if (current is ErrnoException && current.errno == errno) return true
            current = current.cause
        }
        return false
    }

    private inline fun <T> PdfRenderer.use(block: (PdfRenderer) -> T): T {
        return try {
            block(this)
        } finally {
            close()
        }
    }

    companion object {
        const val MAX_PDF_PAGES = PdfProcessingPolicy.MAX_PDF_PAGES
        const val MAX_PDF_FILE_BYTES = PdfProcessingPolicy.MAX_PDF_FILE_BYTES
    }
}
