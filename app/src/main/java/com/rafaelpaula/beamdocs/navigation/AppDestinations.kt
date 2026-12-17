package com.rafaelpaula.beamdocs.navigation

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import com.rafaelpaula.beamdocs.core.file.PdfPreviewRenderWidthPolicy
import com.rafaelpaula.beamdocs.core.navigation.DocumentListOrigin
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.core.ui.callback.noOp1
import com.rafaelpaula.beamdocs.core.ui.callback.noOp2
import com.rafaelpaula.beamdocs.core.ui.components.warmUpThumbnailAtOriginalSize
import com.rafaelpaula.beamdocs.documents.ui.contract.ChromeOwnerId
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSelectionChrome
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentThumbnailHandoff
import com.rafaelpaula.beamdocs.documents.ui.contract.NormalizedBoundsUi
import com.rafaelpaula.beamdocs.documents.ui.contract.documentThumbnailCacheKey
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentsReadiness
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsViewModel
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanHandoffPreview
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfPageWarmupCoordinator

/**
 * Shell-owned chrome the destinations render into: the padding they sit in, the
 * one snackbar host that outlives them, and the callbacks that report list state
 * back to the shell.
 */
internal data class AppNavHostChrome(
    val shellPadding: PaddingValues,
    val snackbarHostState: SnackbarHostState,
    val onScanClick: () -> Unit,
    val onImportPdfClick: () -> Unit,
    val importPdfEnabled: Boolean,
    val onHomeEmptyChanged: (Boolean) -> Unit,
    /** An entry's full-screen search report, under the entry's own owner id. */
    val onSearchOverlayChanged: (ChromeOwnerId, Boolean) -> Unit,
    val onDocumentSelectionChromeChanged: (ChromeOwnerId, DocumentSelectionChrome?) -> Unit,
    val foldersTabReselectionVersion: Int = 0
)

/** Shell callbacks that are not about list chrome. */
internal data class AppNavHostCallbacks(
    val onAppLockConfirmed: () -> Unit,
    val onTrustedExternalActivityStarted: () -> Unit,
    val onDocumentsFirstFrame: () -> Unit,
    val onWelcomeBack: () -> Unit,
    /**
     * Switches to the tab on [route], the same switch a tab tap makes ([navigateToShellDestination]).
     * The only in-content caller is the Start tile `Terminy`.
     */
    val onTopLevelDestinationSelected: (route: String) -> Unit,
    val onDocumentMenuExpandedChange: (Boolean) -> Unit = noOp1(),
    /** A documents surface, by its back stack entry id, reports how ready it is for the reveal. */
    val onStartupReadiness: (entryId: String, DocumentsReadiness) -> Unit = noOp2(),
    /** Whether the start-up splash still holds; read on demand, see `DocumentsStartupReveal`. */
    val isStartupRevealPending: () -> Boolean = NeverPending
)

private val NeverPending: () -> Boolean = { false }

/**
 * The Start tile `Terminy`: the same tab switch as a tap on the Terminy tab, never a nested list.
 * It goes through [AppNavHostCallbacks.onTopLevelDestinationSelected], so the tab switch keeps one
 * owner ([navigateToShellDestination]).
 */
internal fun startDueDatesTileAction(callbacks: AppNavHostCallbacks): () -> Unit =
    { callbacks.onTopLevelDestinationSelected(Routes.DUE_DATES) }

/**
 * The post-scan review handoff. The shell drives a cover and a preview across
 * the navigation into the review, so every stage reports back separately.
 */
internal data class PostScanReviewCallbacks(
    val onSessionHandoffPreviewReady: (String, PostScanHandoffPreview) -> Unit,
    val onSessionFinalContentReady: (String) -> Unit,
    val onSessionReady: (String) -> Unit,
    val onExitStarted: () -> Unit,
    val onExitCancelled: () -> Unit,
    val onFinished: (sourceType: String?) -> Unit
)

/**
 * Everything the destination groups need. Built once per host, not per composition,
 * and passed to each `NavGraphBuilder` extension, which unpacks what it uses; see
 * [AppNavShellInputs] for why the graph must not be rebuilt.
 */
internal class AppNavGraphContext(
    val navController: NavHostController,
    val documentTransitionCoordinator: DocumentTransitionCoordinator,
    private val shell: AppNavShellInputs,
    private val pdfWarmupCoordinator: PdfPageWarmupCoordinator,
    private val predictedPreviewWidthPx: Int,
    private val warmUpOpeningThumbnail: (thumbnailUri: String?) -> Unit = {},
    /** Read when a transition starts, so a changed system setting applies to the next one. */
    val reducedMotion: () -> Boolean = { false },
    /** Read when a Detail transition starts, like [reducedMotion]. */
    val detailMotion: () -> DocumentDetailMotion = {
        DocumentDetailMotion(reducedMotion = reducedMotion(), shiftPx = 0)
    }
) {
    /** The shell's current values; read inside a destination, never while building the graph. */
    val chrome: AppNavHostChrome
        @Composable get() = shell.chrome

    /** Forwarders to the shell's latest callbacks; safe to read while building the graph. */
    val callbacks: AppNavHostCallbacks get() = shell.callbacks

    /** Forwarders to the shell's latest post-scan callbacks. */
    val postScanReview: PostScanReviewCallbacks get() = shell.postScanReview

    /** The IO a Detail entry needs, started on the row tap before navigation. */
    fun warmUpDetailEntry(documentId: Long, thumbnailUri: String?) {
        pdfWarmupCoordinator.warmUpFirstPage(documentId, predictedPreviewWidthPx)
        warmUpOpeningThumbnail(thumbnailUri)
    }
}

@Composable
internal fun BeamDocsAppNavHost(
    navController: NavHostController,
    startDestination: String,
    documentTransitionCoordinator: DocumentTransitionCoordinator,
    chrome: AppNavHostChrome,
    callbacks: AppNavHostCallbacks,
    postScanReview: PostScanReviewCallbacks
) {
    val context = LocalContext.current
    // Slice 1a: warm up the PDF session + page-0 render on document click, so IO
    // starts in parallel with navigation/animation instead of after the Detail
    // shell's first frame (F2). Same predicted width as the Detail render (Slice
    // 3) so both hit the same disk bucket.
    val pdfWarmupCoordinator = remember(context) {
        PdfPageWarmupCoordinatorEntryPoints.from(context)
    }
    val predictedPreviewWidthPx = remember(context) {
        val metrics = context.resources.displayMetrics
        PdfPreviewRenderWidthPolicy.predictedDetailPreviewWidthPx(
            screenWidthPx = metrics.widthPixels,
            screenHeightPx = metrics.heightPixels,
            density = metrics.density
        )
    }
    // A navigation started under the start-up splash - a tapped reminder opening Detail - snaps,
    // so the splash lifts onto the destination at rest.
    val reducedMotion by rememberUpdatedState(rememberShellReducedMotion())
    val density by rememberUpdatedState(LocalDensity.current)
    val shell = rememberAppNavShellInputs(chrome, callbacks, postScanReview)
    val graph = remember(
        navController,
        documentTransitionCoordinator,
        shell,
        pdfWarmupCoordinator,
        predictedPreviewWidthPx
    ) {
        AppNavGraphContext(
            navController = navController,
            documentTransitionCoordinator = documentTransitionCoordinator,
            shell = shell,
            pdfWarmupCoordinator = pdfWarmupCoordinator,
            predictedPreviewWidthPx = predictedPreviewWidthPx,
            warmUpOpeningThumbnail = { uri ->
                warmUpThumbnailAtOriginalSize(context.applicationContext, uri)
            },
            reducedMotion = { reducedMotion },
            detailMotion = { DocumentDetailMotion.of(reducedMotion, density) }
        )
    }
    AppNavGraphHost(
        navController = navController,
        startDestination = startDestination,
        graph = graph,
        modifier = Modifier.fillMaxSize()
    ) { context ->
        // Registration order is the original one: welcome, the list surfaces,
        // the single-document surfaces, post-scan review, then the shell's own
        // settings and paywall screens.
        welcomeDestination(context)
        documentListDestinations(context)
        documentWorkspaceDestinations(context)
        postScanDestinations(context)
        settingsDestinations(context)
    }
}

internal const val DocumentDetailExitFadeMillis = 140
internal const val DocumentDetailChromeFallbackMillis = 2_000L

internal fun beginDocumentDetailNavigation(
    navController: NavHostController,
    documentTransitionCoordinator: DocumentTransitionCoordinator,
    documentId: Long,
    thumbnailUri: String?,
    originKey: TopLevelDestinationKey
) {
    documentTransitionCoordinator.begin(
        origin = DocumentTransitionOrigin(
            documentId = documentId,
            topLevelDestinationKey = originKey
        ),
        thumbnailHandoff = detailThumbnailHandoff(documentId, thumbnailUri)
    )
    navController.navigate(Routes.documentDetail(documentId)) {
        launchSingleTop = true
    }
}

private fun detailThumbnailHandoff(documentId: Long, thumbnailUri: String?) =
    DocumentThumbnailHandoff(
        cacheKey = documentThumbnailCacheKey(documentId),
        thumbnailUri = thumbnailUri,
        crop = NormalizedBoundsUi(0f, 0f, 1f, 1f)
    )

/**
 * [thumbnailUri] is the card's thumbnail when the entry opens on page zero, so it can
 * stand in for the page until the render is ready; warm the entry up with
 * [AppNavGraphContext.warmUpDetailEntry] before calling this, as a row tap does.
 */
internal fun beginDocumentDetailFadeNavigation(
    navController: NavHostController,
    documentTransitionCoordinator: DocumentTransitionCoordinator,
    documentId: Long,
    thumbnailUri: String? = null,
    openReminder: Boolean = false,
    startSigning: Boolean = false,
    popUpToDocuments: Boolean = false
) {
    if (openReminder) {
        documentTransitionCoordinator.requestReminderSheet(documentId)
    } else {
        documentTransitionCoordinator.clearReminderSheetRequest()
    }
    if (startSigning) {
        documentTransitionCoordinator.requestSigning(documentId)
    } else {
        documentTransitionCoordinator.clearSigningRequest()
    }
    documentTransitionCoordinator.beginDetailEntry(
        documentId = documentId,
        thumbnailHandoff = thumbnailUri?.let { detailThumbnailHandoff(documentId, it) }
    )
    navController.navigate(Routes.documentDetail(documentId)) {
        if (popUpToDocuments) {
            popUpTo(Routes.DOCUMENTS) { inclusive = false }
        }
        launchSingleTop = true
    }
}

internal fun navigateBackFromDocumentDetail(
    navController: NavHostController,
    documentTransitionCoordinator: DocumentTransitionCoordinator,
    documentId: Long,
    detailEntryId: String
) {
    // Detail leaves once: a return acts only while this Detail entry is the
    // committed current entry. A return from a popped (leaving) or covered
    // Detail does nothing (BeamDocs_App_Flow.md -> Document Detail).
    if (!navController.isCurrentEntry(detailEntryId)) return
    val originRoute = routeForTopLevelDestinationKey(
        documentTransitionCoordinator.originFor(documentId)?.topLevelDestinationKey
            ?: TopLevelDestinationKey.Unknown
    )
    documentTransitionCoordinator.beginReturnTransition()
    // Either way the Detail entry leaves the back stack; its content reports
    // the end of the transition when it is disposed.
    if (!navController.popBackStack()) {
        navController.navigate(originRoute) {
            popUpTo(Routes.DOCUMENT_DETAIL) { inclusive = true }
            launchSingleTop = true
        }
    }
}

internal fun DocumentListOrigin.toTopLevelDestinationKey(): TopLevelDestinationKey =
    when (this) {
        DocumentListOrigin.Start -> TopLevelDestinationKey.Home
        DocumentListOrigin.Folders -> TopLevelDestinationKey.Folders
        DocumentListOrigin.DueDates -> TopLevelDestinationKey.DueDates
    }

@Composable
internal fun rememberSelectionChromeOwnerId(backStackEntry: NavBackStackEntry): ChromeOwnerId =
    remember(backStackEntry) { ChromeOwnerId(backStackEntry.id) }

/** The entry's search report for `DocumentsRouteChrome`: [report] under [ownerId], one stable lambda. */
@Composable
internal fun rememberSearchOverlayReport(
    ownerId: ChromeOwnerId,
    report: (ChromeOwnerId, Boolean) -> Unit
): (Boolean) -> Unit = remember(ownerId, report) { { visible -> report(ownerId, visible) } }

// Temporary, targeted exception: T5b is a dependency bump and keeps the existing owner
// selection unchanged. Follow-up "T5b follow-up: shared DocumentsViewModel owner" in the
// maintainability plan: remember the owner keyed by NavBackStackEntry, plus a test of owner
// stability across recomposition, exit and re-entry.
@SuppressLint("UnrememberedGetBackStackEntry")
@Composable
internal fun sharedDocumentsViewModelOrLocal(
    navController: NavHostController
): DocumentsViewModel {
    val documentsBackStackEntry = runCatching {
        navController.getBackStackEntry(Routes.DOCUMENTS)
    }.getOrNull()

    return if (documentsBackStackEntry != null) {
        hiltViewModel(documentsBackStackEntry)
    } else {
        hiltViewModel()
    }
}

/**
 * A destination that ends above the bottom shell. The shell padding is the one owner of the bottom
 * clearance: it is the measured slot, navigation-bar inset included, so the viewport stops above
 * the whole slot and a list adds only its own small end gap. The padding is consumed as window
 * insets, so a Scaffold inside the destination does not add the navigation bar a second time.
 * Both shell layers stay measured, so selection mode never changes the slot or moves the list.
 */
@Composable
internal fun TopLevelDestination(
    shellPadding: PaddingValues,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(shellPadding)
            .consumeWindowInsets(shellPadding)
    ) {
        content()
    }
}
