package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.compose.runtime.Stable
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentThumbnailHandoff

/**
 * How the document was entered. `openReminderSheet` is a one-shot request from
 * the caller that opened this document; the route acknowledges it through
 * [DocumentDetailRouteCallbacks] so it cannot fire again on a later visit.
 */
@Stable
data class DocumentDetailRouteArgs(
    val documentId: Long,
    val detailChromeVisible: Boolean,
    val openReminderSheet: Boolean = false,
    val thumbnailHandoff: DocumentThumbnailHandoff? = null,
    val routeTelemetryKey: String = "document-$documentId",
    val routeEnteredAtMillis: Long = System.currentTimeMillis()
)

/** Where the detail route can send the user. */
@Stable
data class DocumentDetailRouteNavigation(
    val onNavigateBack: () -> Unit,
    val onNavigateToPaywall: (String) -> Unit,
    val onNavigateToSignDocument: (Long) -> Unit,
    val onNavigateToDocuments: () -> Unit,
    val onSignedCopySaved: (newDocumentId: Long) -> Unit = {}
)

/** What the route reports back to its host, always with the document id. */
@Stable
data class DocumentDetailRouteCallbacks(
    val onPdfFirstPageRendered: (Long) -> Unit = {},
    val onOpenReminderSheetConsumed: (Long) -> Unit = {}
)
