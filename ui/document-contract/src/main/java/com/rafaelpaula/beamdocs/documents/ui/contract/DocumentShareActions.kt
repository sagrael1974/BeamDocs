package com.rafaelpaula.beamdocs.documents.ui.contract

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintManager
import android.widget.Toast
import com.rafaelpaula.beamdocs.core.file.ShareManager
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem

/**
 * The share / open-with / print entry points, shared by Detail and Post-scan.
 *
 * The only real difference between the two former copies is [awaitPrepared] on
 * [handleShare]: Detail waits for the prepared file, Post-scan does not because
 * the scan has just been written. Every other difference was a naming one.
 *
 * Only preparing the intent suspends. Starting the activity is a plain call, so its failures are
 * caught in a non-suspending function, where no cancellation can arrive.
 */
suspend fun handleShare(
    context: Context,
    doc: DocumentDetailUiModel,
    controller: DocumentDetailController,
    shareManager: ShareManager,
    awaitPrepared: Boolean
) {
    val shareable = doc.toDomainForShare().toShareableDocument()
    val intent = shareable?.let { shareManager.buildShareIntent(it, awaitPrepared = awaitPrepared) }
    if (intent != null) {
        startShareChooser(context, intent, controller)
    } else {
        controller.onShareFailed("no_app_or_file_missing")
    }
}

private fun startShareChooser(context: Context, intent: Intent, controller: DocumentDetailController) {
    try {
        context.startActivity(Intent.createChooser(intent, null))
        controller.onShareCompleted()
    } catch (e: ActivityNotFoundException) {
        controller.onShareFailed("no_share_app")
    } catch (e: Exception) {
        controller.onShareFailed("start_activity_failed")
    }
}

suspend fun handleOpen(
    context: Context,
    doc: DocumentDetailUiModel,
    controller: DocumentDetailController,
    shareManager: ShareManager
) {
    val shareable = doc.toDomainForShare().toShareableDocument()
    val intent = shareable?.let { shareManager.buildViewIntentAsync(it) }
    if (intent == null) {
        controller.onOpenFailed("file_missing_or_uri_failed")
        return
    }
    startViewer(context, intent, controller)
}

private fun startViewer(context: Context, intent: Intent, controller: DocumentDetailController) {
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        controller.onOpenFailed("no_pdf_viewer")
    } catch (e: Exception) {
        controller.onOpenFailed("start_activity_failed")
    }
}

suspend fun handlePrint(
    context: Context,
    doc: DocumentDetailUiModel,
    controller: DocumentDetailController,
    shareManager: ShareManager
) {
    val shareable = doc.toDomainForShare().toShareableDocument()
    val adapter = shareable?.let { shareManager.buildPrintAdapterAsync(it, doc.displayName) }
    if (adapter == null) {
        controller.onPrintFailed("file_missing_or_uri_failed")
        return
    }
    startPrintJob(context, doc.displayName, adapter, controller)
}

private fun startPrintJob(
    context: Context,
    jobName: String,
    adapter: PrintDocumentAdapter,
    controller: DocumentDetailController
) {
    try {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
        printManager.print(
            jobName,
            adapter,
            PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
                .build()
        )
    } catch (e: Exception) {
        controller.onPrintFailed("print_start_failed")
    }
}

fun sharePlainText(context: Context, text: String) {
    if (text.isBlank()) return
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    try {
        context.startActivity(Intent.createChooser(intent, null))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, context.getString(R.string.error_share_no_app), Toast.LENGTH_SHORT).show()
    }
}

fun DocumentDetailUiModel.toDomainForShare() = DocumentItem(
    id = id,
    fileName = fileName,
    nameSource = nameSource,
    fileUri = "",
    pdfPath = pdfPath,
    thumbnailUri = thumbnailUri,
    createdAt = 0L,
    pageCount = pageCount,
    ocrStatus = ocrStatus,
    suggestedName = suggestedName,
    analysisConfidence = analysisConfidence,
    namingFinalPrivacyBand = namingFinalPrivacyBand
)
