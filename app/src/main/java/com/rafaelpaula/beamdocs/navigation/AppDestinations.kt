package com.rafaelpaula.beamdocs.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import com.rafaelpaula.beamdocs.core.file.PdfPreviewRenderWidthPolicy
import com.rafaelpaula.beamdocs.core.navigation.DocumentListOrigin
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.documents.ui.contract.ChromeOwnerId
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSelectionChrome
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentThumbnailHandoff
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentsSharedTransitionHost
import com.rafaelpaula.beamdocs.documents.ui.contract.NormalizedBoundsUi
import com.rafaelpaula.beamdocs.documents.ui.contract.documentThumbnailCacheKey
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
    val onSearchOverlayChanged: (Boolean) -> Unit = {},
    val onFoldersRootWithoutCustomFoldersVisibleChanged: (Boolean) -> Unit,
    val onDocumentSelectionChromeChanged: (ChromeOwnerId, DocumentSelectionChrome?) -> Unit,
    val foldersTabReselectionVersion: Int = 0
)

/** Shell callbacks that are not about list chrome. */
internal data class AppNavHostCallbacks(
    val onAppLockConfirmed: () -> Unit,
    val onTrustedExternalActivityStarted: () -> Unit,
    val onDocumentsFirstFrame: () -> Unit,
    val onWelcomeBack: () -> Unit,
    val onDocumentMenuExpandedChange: (Boolean) -> Unit = {}
)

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
 * Everything the destination groups need. Built once per composition of the host
 * and passed to each `NavGraphBuilder` extension, which unpacks what it uses.
 */
internal class AppNavGraphContext(
    val navController: NavHostController,
    val documentTransitionCoordinator: DocumentTransitionCoordinator,
    val chrome: AppNavHostChrome,
    val callbacks: AppNavHostCallbacks,
    val postScanReview: PostScanReviewCallbacks,
    val pdfWarmupCoordinator: PdfPageWarmupCoordinator,
    val predictedPreviewWidthPx: Int
)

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
    val graph = AppNavGraphContext(
        navController = navController,
        documentTransitionCoordinator = documentTransitionCoordinator,
        chrome = chrome,
        callbacks = callbacks,
        postScanReview = postScanReview,
        pdfWarmupCoordinator = pdfWarmupCoordinator,
        predictedPreviewWidthPx = predictedPreviewWidthPx
    )
    DocumentsSharedTransitionHost {
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.fillMaxSize()
        ) {
            // Registration order is the original one: welcome, the list surfaces,
            // the single-document surfaces, post-scan review, then the shell's own
            // settings and paywall screens.
            welcomeDestination(graph)
            documentListDestinations(graph, this@DocumentsSharedTransitionHost)
            documentWorkspaceDestinations(graph, this@DocumentsSharedTransitionHost)
            postScanDestinations(graph)
            settingsDestinations(graph)
        }
    }
}

internal const val DocumentDetailExitFadeMillis = 140
internal const val DocumentDetailChromeFallbackMillis = 2_000L

internal fun beginDocumentDetailNavigation(
    navController: NavHostController,
    documentTransitionCoordinator: DocumentTransitionCoordinator,
    sourceBackStackEntry: NavBackStackEntry,
    documentId: Long,
    sourceItemKey: String,
    thumbnailUri: String?,
    originKey: TopLevelDestinationKey
) {
    documentTransitionCoordinator.begin(
        origin = DocumentTransitionOrigin(
            documentId = documentId,
            sourceBackStackEntry = sourceBackStackEntry,
            sourceItemKey = sourceItemKey,
            contentScale = ContentScale.Crop,
            topLevelDestinationKey = originKey
        ),
        thumbnailHandoff = DocumentThumbnailHandoff(
            cacheKey = documentThumbnailCacheKey(documentId),
            thumbnailUri = thumbnailUri,
            crop = NormalizedBoundsUi(0f, 0f, 1f, 1f)
        )
    )
    navController.navigate(Routes.documentDetail(documentId)) {
        launchSingleTop = true
    }
}

internal fun beginDocumentDetailFadeNavigation(
    navController: NavHostController,
    documentTransitionCoordinator: DocumentTransitionCoordinator,
    documentId: Long,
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
    documentTransitionCoordinator.beginDetailEntry()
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
    documentId: Long
) {
    val originRoute = routeForTopLevelDestinationKey(
        documentTransitionCoordinator.originFor(documentId)?.topLevelDestinationKey
            ?: TopLevelDestinationKey.Unknown
    )
    documentTransitionCoordinator.beginReturnTransition(documentId)
    if (navController.popBackStack()) {
        documentTransitionCoordinator.completeReturnTransition(documentId)
    } else {
        navController.navigate(originRoute) {
            popUpTo(Routes.DOCUMENT_DETAIL) { inclusive = true }
            launchSingleTop = true
        }
        documentTransitionCoordinator.completeReturnTransition(documentId)
    }
}

internal fun DocumentListOrigin.toTopLevelDestinationKey(): TopLevelDestinationKey =
    when (this) {
        DocumentListOrigin.Start -> TopLevelDestinationKey.Home
        DocumentListOrigin.Folders -> TopLevelDestinationKey.Folders
        DocumentListOrigin.Favorites -> TopLevelDestinationKey.Favorites
    }

@Composable
internal fun rememberSelectionChromeOwnerId(backStackEntry: NavBackStackEntry): ChromeOwnerId =
    remember(backStackEntry) { ChromeOwnerId(backStackEntry.id) }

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

@Composable
internal fun TopLevelDestination(
    shellPadding: PaddingValues,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(shellPadding)
    ) {
        content()
    }
}

/**
 * A destination the bottom shell floats over. Its content reaches the window's bottom edge and
 * scrolls under Scan and the navigation pill instead of ending above an opaque band; it receives
 * the shell's measured height, navigation-bar inset included, and owns its end padding from it.
 *
 * The shell padding is consumed as window insets, so a Scaffold inside the destination does not
 * add the navigation bar a second time. Both shell layers stay measured, so the height does not
 * change when selection mode swaps them and toggling selection never moves the list.
 *
 * Content fades into the background just before it reaches the top of the shell, so cards never run
 * into the controls. The fade only draws, and nothing is drawn while no shell is measured.
 */
@Composable
internal fun UnderBottomShellDestination(
    shellPadding: PaddingValues,
    content: @Composable (bottomShellHeight: Dp) -> Unit
) {
    val layoutDirection = LocalLayoutDirection.current
    val bottomShellHeight = shellPadding.calculateBottomPadding()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                start = shellPadding.calculateStartPadding(layoutDirection),
                top = shellPadding.calculateTopPadding(),
                end = shellPadding.calculateEndPadding(layoutDirection)
            )
            .consumeWindowInsets(shellPadding)
            .bottomShellEdgeFade(
                bottomShellHeight = bottomShellHeight,
                color = MaterialTheme.colorScheme.background
            )
    ) {
        content(bottomShellHeight)
    }
}
