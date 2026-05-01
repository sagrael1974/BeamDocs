package com.rafaelpaula.beamdocs.core.file

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.rafaelpaula.beamdocs.core.common.Constants.DOCUMENTS_DIR
import com.rafaelpaula.beamdocs.core.common.Constants.PRO_FILE_NAME_PATTERN
import com.rafaelpaula.beamdocs.core.common.Constants.FREE_FILE_NAME_PATTERN
import com.rafaelpaula.beamdocs.core.common.Constants.PDF_EXTENSION
import com.rafaelpaula.beamdocs.core.common.Constants.THUMBNAIL_EXTENSION
import com.rafaelpaula.beamdocs.core.common.Constants.THUMBNAILS_DIR
import timber.log.Timber
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import android.os.StatFs

class NotEnoughSpaceException : IOException("Not enough space on device")

class PdfFileManager(private val context: Context) {

    private val documentsDir: File
        get() = File(context.getExternalFilesDir(null), DOCUMENTS_DIR).also { it.mkdirs() }

    private val thumbnailsDir: File
        get() = File(context.getExternalFilesDir(null), THUMBNAILS_DIR).also { it.mkdirs() }

    /** Generate a default file name based on current timestamp and tier. */
    fun generateFileName(isPro: Boolean = false): String {
        val pattern = if (isPro) PRO_FILE_NAME_PATTERN else FREE_FILE_NAME_PATTERN
        val formatter = SimpleDateFormat(pattern, Locale.getDefault())
        return formatter.format(Date()) + PDF_EXTENSION
    }

    /**
     * Copy a PDF from [sourceUri] (e.g. from ML Kit) into app-specific storage.
     * Returns the destination file URI string or null on failure.
     */
    fun savePdf(sourceUri: Uri, fileName: String): String? {
        val destFile = getUniqueFile(documentsDir, fileName)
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
            Timber.e(e, "Not enough space to save PDF: $fileName")
            throw e // rethrow to be caught by ViewModel
        } catch (e: Exception) {
            Timber.e(e, "Failed to save PDF: $fileName")
            destFile.takeIf { it.exists() }?.delete() // Cleanup partial file
            if (e.message?.contains("ENOSPC") == true) throw NotEnoughSpaceException()
            null
        }
    }

    /**
     * Generate a thumbnail JPG from the first page of the PDF at [pdfPath].
     * Returns the thumbnail file path or null on failure.
     */
    fun generateThumbnail(pdfPath: String): String? {
        return try {
            val pdfFile = File(pdfPath)
            val thumbFile = File(thumbnailsDir, pdfFile.nameWithoutExtension + THUMBNAIL_EXTENSION)
            val pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(pfd)
            val page = renderer.openPage(0)

            val width = 400
            val height = (width.toFloat() / page.width * page.height).toInt()
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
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
            Timber.e(e, "Failed to generate thumbnail for: $pdfPath")
            null
        }
    }

    /** Rename a PDF file, returns the new path or null on failure. */
    fun renameFile(currentPath: String, newName: String): String? {
        return try {
            val currentFile = File(currentPath)
            val newFileName = if (newName.endsWith(PDF_EXTENSION)) newName else "$newName$PDF_EXTENSION"

            // If the name is already correct, do nothing
            if (currentFile.name == newFileName) return currentPath

            val newFile = getUniqueFile(documentsDir, newFileName)
            if (currentFile.renameTo(newFile)) newFile.absolutePath else null
        } catch (e: Exception) {
            Timber.e(e, "Failed to rename file: $currentPath -> $newName")
            null
        }
    }

    /** Delete a file by its path. Silently ignores missing files. */
    fun deleteFile(path: String) {
        try {
            File(path).takeIf { it.exists() }?.delete()
        } catch (e: Exception) {
            Timber.e(e, "Failed to delete file: $path")
        }
    }

    private fun getUniqueFile(directory: File, fileName: String): File {
        var file = File(directory, fileName)
        if (!file.exists()) return file

        val nameWithoutExtension = fileName.removeSuffix(PDF_EXTENSION)
        var count = 1
        while (file.exists()) {
            file = File(directory, "$nameWithoutExtension ($count)$PDF_EXTENSION")
            count++
        }
        return file
    }
}
