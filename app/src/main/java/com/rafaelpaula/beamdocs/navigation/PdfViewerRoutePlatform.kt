package com.rafaelpaula.beamdocs.navigation

import android.content.Context
import android.content.Intent
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintManager
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.rafaelpaula.beamdocs.core.file.ShareManager
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.ui.contract.rememberShareManager
import com.rafaelpaula.beamdocs.documents.ui.contract.toShareableDocument
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfViewerRoutePlatform
import kotlinx.coroutines.launch

@Composable
internal fun rememberPdfViewerRoutePlatform(): PdfViewerRoutePlatform {
    val context = LocalContext.current
    val shareManager = rememberShareManager(context)
    val scope = rememberCoroutineScope()
    return remember(context, shareManager, scope) {
        AndroidPdfViewerRoutePlatform(context, shareManager) { block -> scope.launch { block() } }
    }
}

private class AndroidPdfViewerRoutePlatform(
    private val context: Context,
    private val shareManager: ShareManager,
    private val launch: ((suspend () -> Unit) -> Unit)
) : PdfViewerRoutePlatform {
    override suspend fun share(document: DocumentItem, snackbarHostState: SnackbarHostState) {
        val intent = document.toShareableDocument()?.let { shareManager.buildShareIntent(it, awaitPrepared = true) }
        if (intent == null) {
            snackbarHostState.showSnackbar(context.getString(R.string.error_share_no_app))
            return
        }
        if (!startActivityOrFalse(Intent.createChooser(intent, null))) {
            snackbarHostState.showSnackbar(context.getString(R.string.error_share_no_app))
        }
    }

    override suspend fun openExternally(document: DocumentItem, snackbarHostState: SnackbarHostState) {
        val intent = document.toShareableDocument()?.let { shareManager.buildViewIntentAsync(it) }
        if (intent == null) {
            snackbarHostState.showSnackbar(context.getString(R.string.error_open_no_app))
            return
        }
        if (!startActivityOrFalse(intent)) {
            snackbarHostState.showSnackbar(context.getString(R.string.error_open_no_app))
        }
    }

    override suspend fun print(document: DocumentItem, jobName: String, snackbarHostState: SnackbarHostState) {
        val adapter = document.toShareableDocument()?.let { shareManager.buildPrintAdapterAsync(it, jobName) }
        if (adapter == null) {
            snackbarHostState.showSnackbar(context.getString(R.string.error_print_failed))
            return
        }
        if (!startPrintJobOrFalse(jobName, adapter)) {
            snackbarHostState.showSnackbar(context.getString(R.string.error_print_failed))
        }
    }

    // Not suspend: nothing in these try bodies can suspend, so their catch-all cannot swallow cancellation.
    private fun startActivityOrFalse(intent: Intent): Boolean =
        try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }

    private fun startPrintJobOrFalse(jobName: String, adapter: PrintDocumentAdapter): Boolean =
        try {
            val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
            printManager.print(jobName, adapter, PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).setColorMode(PrintAttributes.COLOR_MODE_COLOR).build())
            true
        } catch (_: Exception) {
            false
        }

    override fun prepareShare(document: DocumentItem) {
        launch { document.toShareableDocument()?.let { shareManager.prepareShare(it) } }
    }

    override fun clearPreparedShare() = shareManager.clearPreparedShare()

    override suspend fun showMessage(messageRes: Int, snackbarHostState: SnackbarHostState) {
        snackbarHostState.showSnackbar(context.getString(messageRes))
    }
}
