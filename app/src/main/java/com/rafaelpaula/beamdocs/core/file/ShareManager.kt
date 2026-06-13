package com.rafaelpaula.beamdocs.core.file

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.rafaelpaula.beamdocs.core.privacy.DocumentRef
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import java.io.File
import java.util.ArrayList
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ShareManager @Inject constructor(
    private val context: Context,
    private val privacyLogger: PrivacyLogger = PrivacyLogger()
) {

    /**
     * Build a share Intent for the given [document].
     * Returns null if the file is missing or URI creation fails.
     */
    fun buildShareIntent(document: DocumentItem): Intent? {
        return try {
            val file = File(document.fileUri)
            if (!file.exists()) {
                privacyLogger.warn(
                    SafeErrorCode.of("share_file_missing"),
                    documentMetadata(document)
                )
                return null
            }
            val contentUri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.provider",
                file
            )
            Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_SUBJECT, document.fileName)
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
    fun buildBulkShareIntent(documents: List<DocumentItem>): Intent? {
        if (documents.isEmpty()) return null
        val uris: ArrayList<Uri> = ArrayList()
        documents.forEach { document ->
            try {
                val file = File(document.fileUri)
                if (!file.exists()) {
                    privacyLogger.warn(
                        SafeErrorCode.of("bulk_share_file_missing"),
                        documentMetadata(document)
                    )
                    return@forEach
                }
                val contentUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.provider",
                    file
                )
                uris.add(contentUri)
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
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    /**
     * Build an ACTION_VIEW intent to open the PDF in an external viewer.
     * Returns null if the file is missing.
     */
    fun buildViewIntent(document: DocumentItem): Intent? {
        return try {
            val file = File(document.fileUri)
            if (!file.exists()) return null
            val contentUri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.provider",
                file
            )
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/pdf")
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

    private fun documentMetadata(document: DocumentItem): PrivacyMetadata =
        PrivacyMetadata.of("documentRef" to DocumentRef.fromId(document.id).asMetadataValue())
}
