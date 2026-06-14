package com.rafaelpaula.beamdocs.core.file

import android.content.Context
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.rafaelpaula.beamdocs.core.common.Constants.DOCUMENTS_DIR
import com.rafaelpaula.beamdocs.core.privacy.DocumentRef
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import java.io.File
import java.util.ArrayList
import javax.inject.Inject
import javax.inject.Singleton

data class ShareableDocument(
    val id: Long,
    val fileName: String,
    val fileUri: String
)

@Singleton
class ShareManager @Inject constructor(
    private val context: Context,
    private val documentStore: SecureDocumentStore = SecureDocumentStoreFactory.create(context),
    private val privacyLogger: PrivacyLogger = PrivacyLogger()
) {

    /**
     * Build a share Intent for the given [document].
     * Returns null if the file is missing or URI creation fails.
     */
    fun buildShareIntent(document: ShareableDocument): Intent? {
        return try {
            val contentUri = buildPdfContentUri(document, SafeErrorCode.of("share_file_unavailable"))
                ?: return null
            Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_SUBJECT, document.fileName)
                clipData = ClipData.newUri(context.contentResolver, PDF_CLIP_LABEL, contentUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } catch (e: Exception) {
            privacyLogger.error(
                SafeErrorCode.of("share_intent_failed"),
                documentMetadata(document)
            )
            null
        }
    }

    /**
     * Build a share Intent for multiple [documents] using ACTION_SEND_MULTIPLE.
     * Missing files are skipped silently; returns null when no files can be shared.
     */
    fun buildBulkShareIntent(documents: List<ShareableDocument>): Intent? {
        if (documents.isEmpty()) return null
        val uris: ArrayList<Uri> = ArrayList()
        documents.forEach { document ->
            try {
                buildPdfContentUri(document, SafeErrorCode.of("bulk_share_file_unavailable"))
                    ?.let(uris::add)
            } catch (e: Exception) {
                privacyLogger.error(
                    SafeErrorCode.of("bulk_share_intent_failed"),
                    documentMetadata(document)
                )
            }
        }
        if (uris.isEmpty()) return null
        return Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "application/pdf"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            clipData = buildClipData(uris)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    /**
     * Build an ACTION_VIEW intent to open the PDF in an external viewer.
     * Returns null if the file is missing.
     */
    fun buildViewIntent(document: ShareableDocument): Intent? {
        return try {
            val contentUri = buildPdfContentUri(document, SafeErrorCode.of("view_file_unavailable"))
                ?: return null
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/pdf")
                clipData = ClipData.newUri(context.contentResolver, PDF_CLIP_LABEL, contentUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } catch (e: Exception) {
            privacyLogger.error(
                SafeErrorCode.of("view_intent_failed"),
                documentMetadata(document)
            )
            null
        }
    }

    fun buildPrintAdapter(document: ShareableDocument, jobName: String): PdfPrintDocumentAdapter? {
        val contentUri = buildPdfContentUri(document, SafeErrorCode.of("print_file_unavailable"))
            ?: return null
        return PdfPrintDocumentAdapter(context, contentUri, jobName)
    }

    private fun buildPdfContentUri(document: ShareableDocument, unavailableCode: SafeErrorCode): Uri? {
        val purpose = when (unavailableCode.value) {
            "view_file_unavailable" -> ReadablePdfPurpose.VIEW
            "print_file_unavailable" -> ReadablePdfPurpose.PRINT
            else -> ReadablePdfPurpose.SHARE
        }
        val file = documentStore.createShareablePdfCopy(document.fileUri, purpose)
            ?: return null.also {
                privacyLogger.warn(unavailableCode, documentMetadata(document))
            }
        if (!isShareablePdfFile(file)) {
            privacyLogger.warn(unavailableCode, documentMetadata(document))
            return null
        }
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.provider",
            file
        )
    }

    private fun isShareablePdfFile(file: File): Boolean {
        if (!file.exists() || !file.isFile || !file.canRead()) return false
        if (!file.extension.equals("pdf", ignoreCase = true)) return false
        val filePath = runCatching { file.canonicalFile.toPath() }.getOrNull() ?: return false
        return allowedDocumentRoots().any { root ->
            filePath.startsWith(root)
        }
    }

    private fun allowedDocumentRoots() = buildList {
        add(File(context.filesDir, DOCUMENTS_DIR).canonicalFile.toPath())
        add(File(context.cacheDir, SECURE_DOCUMENT_READ_DIR).canonicalFile.toPath())
        context.getExternalFilesDir(null)?.let { externalFilesDir ->
            add(File(externalFilesDir, DOCUMENTS_DIR).canonicalFile.toPath())
        }
    }

    private fun buildClipData(uris: List<Uri>): ClipData? {
        val first = uris.firstOrNull() ?: return null
        return ClipData(PDF_CLIP_LABEL, arrayOf("application/pdf"), ClipData.Item(first)).apply {
            uris.drop(1).forEach { uri -> addItem(ClipData.Item(uri)) }
        }
    }

    private fun documentMetadata(document: ShareableDocument): PrivacyMetadata =
        PrivacyMetadata.of("documentRef" to DocumentRef.fromId(document.id).asMetadataValue())

    private companion object {
        const val PDF_CLIP_LABEL = "pdf"
        const val SECURE_DOCUMENT_READ_DIR = "SecureDocumentRead"
    }
}
