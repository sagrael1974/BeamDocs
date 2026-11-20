package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.compose.runtime.Stable
import com.rafaelpaula.beamdocs.core.ui.callback.noOp1
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentThumbnailHandoff
import kotlin.time.TimeMark

/**
 * How the document was entered. `openReminderSheet` and `startSigning` are
 * one-shot requests from the caller that opened this document; the route
 * acknowledges each through [DocumentDetailRouteCallbacks] so it cannot fire
 * again on a later visit. A document opened with signing armed opens on its
 * last page, where signing starts without a page in view.
 *
 * `navigationOwnsCollapsedBack` says the host can pop this route with its own
 * animated Back. Detail then leaves system Back to the host whenever it has
 * nothing of its own to close, so a Back gesture drags the whole screen and a
 * cancelled one leaves it in place.
 *
 * `routeEnteredAt` marks when the host entered the route; every detail-entry duration is measured
 * from it on its own time source, so start and end cannot come from different clocks.
 */
@Stable
data class DocumentDetailRouteArgs(
    val documentId: Long,
    val navigationOwnsCollapsedBack: Boolean = false,
    val openReminderSheet: Boolean = false,
    val startSigning: Boolean = false,
    val thumbnailHandoff: DocumentThumbnailHandoff? = null,
    val routeTelemetryKey: String = "document-$documentId",
    val routeEnteredAt: TimeMark
)

/** Where the detail route can send the user. */
@Stable
data class DocumentDetailRouteNavigation(
    val onNavigateBack: () -> Unit,
    val onNavigateToPaywall: (String) -> Unit,
    val onNavigateToDocuments: () -> Unit
)

/** What the route reports back to its host, always with the document id. */
@Stable
data class DocumentDetailRouteCallbacks(
    val onPdfFirstPageRendered: (Long) -> Unit = noOp1(),
    val onOpenReminderSheetConsumed: (Long) -> Unit = noOp1(),
    val onStartSigningConsumed: (Long) -> Unit = noOp1()
)
