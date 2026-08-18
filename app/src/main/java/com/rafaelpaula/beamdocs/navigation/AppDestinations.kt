package com.rafaelpaula.beamdocs.navigation

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.core.navigation.DocumentListOrigin
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSharedElement
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSharedKey
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSharedTransitionContext
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentThumbnailHandoff
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentsSharedTransitionHost
import com.rafaelpaula.beamdocs.documents.ui.contract.LocalDocumentSharedTransition
import com.rafaelpaula.beamdocs.documents.ui.contract.NormalizedBoundsUi
import com.rafaelpaula.beamdocs.documents.ui.contract.documentThumbnailCacheKey
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailRoute
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailRouteArgs
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailRouteCallbacks
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailRouteNavigation
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailViewModel
import com.rafaelpaula.beamdocs.documents.ui.contract.ChromeOwnerId
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSelectionChrome
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsRoute
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsRouteChrome
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsRouteEntry
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsRouteNavigation
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsTopLevelMode
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsViewModel
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanReviewLifecycle
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanReviewNavigation
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanReviewRoute
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanReviewSessionRoute
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentRemindersRoute
import com.rafaelpaula.beamdocs.core.file.PdfPreviewRenderWidthPolicy
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfViewerRoute
import com.rafaelpaula.beamdocs.paywall.PaywallSource
import com.rafaelpaula.beamdocs.paywall.ui.PaywallRoute
import com.rafaelpaula.beamdocs.settings.ui.BackupSettingsRoute
import com.rafaelpaula.beamdocs.settings.ui.SettingsPrivacyRoute
import com.rafaelpaula.beamdocs.settings.ui.SettingsRoute
import com.rafaelpaula.beamdocs.settings.ui.SignatureSettingsRoute
import com.rafaelpaula.beamdocs.settings.ui.WelcomeValueMode
import com.rafaelpaula.beamdocs.settings.ui.WelcomeValueRoute
import com.rafaelpaula.beamdocs.signatures.ui.SignDocumentRoute
import kotlinx.coroutines.delay

@Composable
internal fun BeamDocsAppNavHost(
    navController: NavHostController,
    startDestination: String,
    documentTransitionCoordinator: DocumentTransitionCoordinator,
    shellPadding: PaddingValues,
    snackbarHostState: SnackbarHostState,
    onScanClick: () -> Unit,
    onImportPdfClick: () -> Unit,
    importPdfEnabled: Boolean,
    onHomeEmptyChanged: (Boolean) -> Unit,
    onFoldersRootWithoutCustomFoldersVisibleChanged: (Boolean) -> Unit,
    onDocumentSelectionChromeChanged: (ChromeOwnerId, DocumentSelectionChrome?) -> Unit,
    onAppLockConfirmed: () -> Unit,
    onTrustedExternalActivityStarted: () -> Unit,
    foldersTabReselectionVersion: Int = 0,
    onPostScanReviewSessionHandoffPreviewReady: (String, Bitmap, Int) -> Unit,
    onPostScanReviewSessionFinalContentReady: (String) -> Unit,
    onPostScanReviewSessionReady: (String) -> Unit,
    onPostScanReviewExitStarted: () -> Unit,
    onPostScanReviewExitCancelled: () -> Unit,
    onPostScanReviewFinished: (sourceType: String?) -> Unit,
    onDocumentsFirstFrame: () -> Unit,
    onDocumentMenuExpandedChange: (Boolean) -> Unit = {},
    onWelcomeBack: () -> Unit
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
    DocumentsSharedTransitionHost {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = Modifier.fillMaxSize()
    ) {
        composable(Routes.WELCOME_VALUE) {
            BackHandler(onBack = onWelcomeBack)
            WelcomeValueRoute(
                mode = WelcomeValueMode.FirstRun,
                onContinue = {
                    navController.navigate(Routes.DOCUMENTS) {
                        popUpTo(Routes.WELCOME_VALUE) {
                            inclusive = true
                        }
                        launchSingleTop = true
                    }
                },
                onClose = onWelcomeBack
            )
        }

        composable(Routes.DOCUMENTS) { backStackEntry ->
            val documentsViewModel: DocumentsViewModel = hiltViewModel()
            val selectionChromeOwnerId = rememberSelectionChromeOwnerId(backStackEntry)
            val transitionContext = DocumentSharedTransitionContext(
                transitionScope = this@DocumentsSharedTransitionHost,
                visibilityScope = this@composable,
                sourceKeyFor = { documentId ->
                    DocumentSharedKey(documentId, backStackEntry.id, "home-document-$documentId", DocumentSharedElement.Thumbnail)
                },
                activeKey = {
                    documentTransitionCoordinator.origin?.documentId?.let(
                        documentTransitionCoordinator::activeSharedThumbnailKeyFor
                    )
                },
                onSourceThumbnailBoundsChanged = documentTransitionCoordinator::onSourceThumbnailBoundsChanged
            )
            CompositionLocalProvider(LocalDocumentSharedTransition provides transitionContext) {
            TopLevelDestination(shellPadding) {
                DocumentsRoute(
                    entry = DocumentsRouteEntry(topLevelMode = DocumentsTopLevelMode.Home),
                    chrome = DocumentsRouteChrome(
                        snackbarHostState = snackbarHostState,
                        selectionChromeOwnerId = selectionChromeOwnerId,
                        onSelectionChromeChanged = onDocumentSelectionChromeChanged,
                        onScanClick = onScanClick,
                        onImportPdfClick = onImportPdfClick,
                        importPdfEnabled = importPdfEnabled,
                        onHomeEmptyChanged = onHomeEmptyChanged,
                        onFoldersRootWithoutCustomFoldersVisibleChanged = {
                            onFoldersRootWithoutCustomFoldersVisibleChanged(false)
                        },
                        onFirstFrame = onDocumentsFirstFrame,
                        onDocumentMenuExpandedChange = onDocumentMenuExpandedChange
                    ),
                    navigation = DocumentsRouteNavigation(
                        onNavigateToDetail = { id, thumbnailUri ->
                            pdfWarmupCoordinator.warmUpFirstPage(id, predictedPreviewWidthPx)
                            beginDocumentDetailNavigation(
                                navController = navController,
                                documentTransitionCoordinator = documentTransitionCoordinator,
                                sourceBackStackEntry = backStackEntry,
                                documentId = id,
                                sourceItemKey = "home-document-$id",
                                thumbnailUri = thumbnailUri,
                                originKey = TopLevelDestinationKey.Home
                            )
                        },
                        onNavigateToDocumentReminder = { id ->
                            beginDocumentDetailFadeNavigation(
                                navController = navController,
                                documentTransitionCoordinator = documentTransitionCoordinator,
                                documentId = id,
                                openReminder = true
                            )
                        },
                        onNavigateToReminders = {
                            navController.navigate(Routes.DOCUMENT_REMINDERS) {
                                launchSingleTop = true
                            }
                        },
                        onNavigateToSettings = {
                            navController.navigate(Routes.SETTINGS) {
                                launchSingleTop = true
                            }
                        },
                        onNavigateToSignDocument = { id ->
                            navController.navigate(Routes.signDocument(id)) {
                                launchSingleTop = true
                            }
                        },
                        onNavigateToDocumentList = { filter ->
                            navController.navigate(
                                Routes.documentList(filter, DocumentListOrigin.Start)
                            ) {
                                launchSingleTop = true
                            }
                        }
                    ),
                    viewModel = documentsViewModel
                )
            }
            }
        }

        composable(
            route = Routes.DOCUMENT_LIST,
            arguments = listOf(
                navArgument("filter") { type = NavType.StringType },
                navArgument("origin") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            )
        ) { backStackEntry ->
            val filter = DocumentListFilter.fromRouteKey(backStackEntry.arguments?.getString("filter"))
            val origin = DocumentListOrigin.fromRouteKey(backStackEntry.arguments?.getString("origin"))
                ?: DocumentListOrigin.Start
            if (filter == null) {
                LaunchedEffect(Unit) {
                    navController.navigate(Routes.DOCUMENTS) {
                        popUpTo(Routes.DOCUMENTS) { inclusive = false }
                        launchSingleTop = true
                    }
                }
                return@composable
            }
            val documentsViewModel: DocumentsViewModel = sharedDocumentsViewModelOrLocal(navController)
            val selectionChromeOwnerId = rememberSelectionChromeOwnerId(backStackEntry)
            val transitionContext = DocumentSharedTransitionContext(
                transitionScope = this@DocumentsSharedTransitionHost,
                visibilityScope = this@composable,
                sourceKeyFor = { documentId ->
                    DocumentSharedKey(
                        documentId,
                        backStackEntry.id,
                        "document-list-${filter.routeKey}-document-$documentId",
                        DocumentSharedElement.Thumbnail
                    )
                },
                activeKey = {
                    documentTransitionCoordinator.origin?.documentId?.let(
                        documentTransitionCoordinator::activeSharedThumbnailKeyFor
                    )
                },
                onSourceThumbnailBoundsChanged = documentTransitionCoordinator::onSourceThumbnailBoundsChanged
            )
            CompositionLocalProvider(LocalDocumentSharedTransition provides transitionContext) {
            TopLevelDestination(shellPadding) {
                DocumentsRoute(
                    entry = DocumentsRouteEntry(
                        topLevelMode = DocumentsTopLevelMode.Home,
                        documentListFilter = filter
                    ),
                    chrome = DocumentsRouteChrome(
                        snackbarHostState = snackbarHostState,
                        selectionChromeOwnerId = selectionChromeOwnerId,
                        onSelectionChromeChanged = onDocumentSelectionChromeChanged,
                        onScanClick = onScanClick,
                        onImportPdfClick = onImportPdfClick,
                        importPdfEnabled = importPdfEnabled,
                        onHomeEmptyChanged = { onHomeEmptyChanged(false) },
                        onFoldersRootWithoutCustomFoldersVisibleChanged = {
                            onFoldersRootWithoutCustomFoldersVisibleChanged(false)
                        },
                        onDocumentMenuExpandedChange = onDocumentMenuExpandedChange
                    ),
                    navigation = DocumentsRouteNavigation(
                        onNavigateToDetail = { id, thumbnailUri ->
                            pdfWarmupCoordinator.warmUpFirstPage(id, predictedPreviewWidthPx)
                            beginDocumentDetailNavigation(
                                navController = navController,
                                documentTransitionCoordinator = documentTransitionCoordinator,
                                sourceBackStackEntry = backStackEntry,
                                documentId = id,
                                sourceItemKey = "document-list-${filter.routeKey}-document-$id",
                                thumbnailUri = thumbnailUri,
                                originKey = origin.toTopLevelDestinationKey()
                            )
                        },
                        onNavigateToDocumentReminder = { id ->
                            beginDocumentDetailFadeNavigation(
                                navController = navController,
                                documentTransitionCoordinator = documentTransitionCoordinator,
                                documentId = id,
                                openReminder = true
                            )
                        },
                        onNavigateToReminders = {
                            navController.navigate(Routes.DOCUMENT_REMINDERS) {
                                launchSingleTop = true
                            }
                        },
                        onNavigateToSettings = {
                            navController.navigate(Routes.SETTINGS) {
                                launchSingleTop = true
                            }
                        },
                        onNavigateToSignDocument = { id ->
                            navController.navigate(Routes.signDocument(id)) {
                                launchSingleTop = true
                            }
                        },
                        onNavigateBackFromDocumentList = { navController.popBackStack() }
                    ),
                    viewModel = documentsViewModel
                )
            }
            }
        }

        composable(Routes.FOLDERS) { backStackEntry ->
            val documentsViewModel: DocumentsViewModel = sharedDocumentsViewModelOrLocal(navController)
            val selectionChromeOwnerId = rememberSelectionChromeOwnerId(backStackEntry)
            val transitionContext = DocumentSharedTransitionContext(
                transitionScope = this@DocumentsSharedTransitionHost,
                visibilityScope = this@composable,
                sourceKeyFor = { documentId ->
                    DocumentSharedKey(documentId, backStackEntry.id, "folders-document-$documentId", DocumentSharedElement.Thumbnail)
                },
                activeKey = {
                    documentTransitionCoordinator.origin?.documentId?.let(
                        documentTransitionCoordinator::activeSharedThumbnailKeyFor
                    )
                },
                onSourceThumbnailBoundsChanged = documentTransitionCoordinator::onSourceThumbnailBoundsChanged
            )
            CompositionLocalProvider(LocalDocumentSharedTransition provides transitionContext) {
            TopLevelDestination(shellPadding) {
                DocumentsRoute(
                    entry = DocumentsRouteEntry(
                        topLevelMode = DocumentsTopLevelMode.Folders,
                        foldersTabReselectionVersion = foldersTabReselectionVersion
                    ),
                    chrome = DocumentsRouteChrome(
                        snackbarHostState = snackbarHostState,
                        selectionChromeOwnerId = selectionChromeOwnerId,
                        onSelectionChromeChanged = onDocumentSelectionChromeChanged,
                        onScanClick = onScanClick,
                        onImportPdfClick = onImportPdfClick,
                        importPdfEnabled = importPdfEnabled,
                        onHomeEmptyChanged = { onHomeEmptyChanged(false) },
                        onFoldersRootWithoutCustomFoldersVisibleChanged =
                            onFoldersRootWithoutCustomFoldersVisibleChanged,
                        onDocumentMenuExpandedChange = onDocumentMenuExpandedChange
                    ),
                    navigation = DocumentsRouteNavigation(
                        onNavigateToDetail = { id, thumbnailUri ->
                            pdfWarmupCoordinator.warmUpFirstPage(id, predictedPreviewWidthPx)
                            beginDocumentDetailNavigation(
                                navController = navController,
                                documentTransitionCoordinator = documentTransitionCoordinator,
                                sourceBackStackEntry = backStackEntry,
                                documentId = id,
                                sourceItemKey = "folders-document-$id",
                                thumbnailUri = thumbnailUri,
                                originKey = TopLevelDestinationKey.Folders
                            )
                        },
                        onNavigateToDocumentReminder = { id ->
                            beginDocumentDetailFadeNavigation(
                                navController = navController,
                                documentTransitionCoordinator = documentTransitionCoordinator,
                                documentId = id,
                                openReminder = true
                            )
                        },
                        onNavigateToReminders = {
                            navController.navigate(Routes.DOCUMENT_REMINDERS) {
                                launchSingleTop = true
                            }
                        },
                        onNavigateToSettings = {
                            navController.navigate(Routes.SETTINGS) {
                                launchSingleTop = true
                            }
                        },
                        onNavigateToSignDocument = { id ->
                            navController.navigate(Routes.signDocument(id)) {
                                launchSingleTop = true
                            }
                        },
                        onNavigateToDocumentList = { filter ->
                            navController.navigate(
                                Routes.documentList(filter, DocumentListOrigin.Folders)
                            ) {
                                launchSingleTop = true
                            }
                        }
                    ),
                    viewModel = documentsViewModel
                )
            }
            }
        }

        composable(Routes.FAVORITES) { backStackEntry ->
            val documentsViewModel: DocumentsViewModel = sharedDocumentsViewModelOrLocal(navController)
            val selectionChromeOwnerId = rememberSelectionChromeOwnerId(backStackEntry)
            val transitionContext = DocumentSharedTransitionContext(
                transitionScope = this@DocumentsSharedTransitionHost,
                visibilityScope = this@composable,
                sourceKeyFor = { documentId ->
                    DocumentSharedKey(documentId, backStackEntry.id, "favorites-document-$documentId", DocumentSharedElement.Thumbnail)
                },
                activeKey = {
                    documentTransitionCoordinator.origin?.documentId?.let(
                        documentTransitionCoordinator::activeSharedThumbnailKeyFor
                    )
                },
                onSourceThumbnailBoundsChanged = documentTransitionCoordinator::onSourceThumbnailBoundsChanged
            )
            CompositionLocalProvider(LocalDocumentSharedTransition provides transitionContext) {
            TopLevelDestination(shellPadding) {
                DocumentsRoute(
                    entry = DocumentsRouteEntry(topLevelMode = DocumentsTopLevelMode.Favorites),
                    chrome = DocumentsRouteChrome(
                        snackbarHostState = snackbarHostState,
                        selectionChromeOwnerId = selectionChromeOwnerId,
                        onSelectionChromeChanged = onDocumentSelectionChromeChanged,
                        onScanClick = onScanClick,
                        onImportPdfClick = onImportPdfClick,
                        importPdfEnabled = importPdfEnabled,
                        onHomeEmptyChanged = { onHomeEmptyChanged(false) },
                        onFoldersRootWithoutCustomFoldersVisibleChanged = {
                            onFoldersRootWithoutCustomFoldersVisibleChanged(false)
                        },
                        onDocumentMenuExpandedChange = onDocumentMenuExpandedChange
                    ),
                    navigation = DocumentsRouteNavigation(
                        onNavigateToDetail = { id, thumbnailUri ->
                            pdfWarmupCoordinator.warmUpFirstPage(id, predictedPreviewWidthPx)
                            beginDocumentDetailNavigation(
                                navController = navController,
                                documentTransitionCoordinator = documentTransitionCoordinator,
                                sourceBackStackEntry = backStackEntry,
                                documentId = id,
                                sourceItemKey = "favorites-document-$id",
                                thumbnailUri = thumbnailUri,
                                originKey = TopLevelDestinationKey.Favorites
                            )
                        },
                        onNavigateToDocumentReminder = { id ->
                            beginDocumentDetailFadeNavigation(
                                navController = navController,
                                documentTransitionCoordinator = documentTransitionCoordinator,
                                documentId = id,
                                openReminder = true
                            )
                        },
                        onNavigateToReminders = {
                            navController.navigate(Routes.DOCUMENT_REMINDERS) {
                                launchSingleTop = true
                            }
                        },
                        onNavigateToSettings = {
                            navController.navigate(Routes.SETTINGS) {
                                launchSingleTop = true
                            }
                        },
                        onNavigateToSignDocument = { id ->
                            navController.navigate(Routes.signDocument(id)) {
                                launchSingleTop = true
                            }
                        }
                    ),
                    viewModel = documentsViewModel
                )
            }
            }
        }

        composable(Routes.DOCUMENT_REMINDERS) {
            val documentsViewModel: DocumentsViewModel = sharedDocumentsViewModelOrLocal(navController)
            TopLevelDestination(shellPadding) {
                DocumentRemindersRoute(
                    snackbarHostState = snackbarHostState,
                    hostSnackbar = false,
                    onNavigateToDetail = { id ->
                        beginDocumentDetailFadeNavigation(
                            navController = navController,
                            documentTransitionCoordinator = documentTransitionCoordinator,
                            documentId = id
                        )
                    },
                    viewModel = documentsViewModel
                )
            }
        }

        composable(
            route = Routes.DOCUMENT_DETAIL,
            arguments = listOf(
                navArgument("id") { type = NavType.LongType }
            ),
            enterTransition = { EnterTransition.None },
            popExitTransition = {
                if (documentTransitionCoordinator.reverseTransitionUsesSharedThumbnail) {
                    ExitTransition.None
                } else {
                    fadeOut(animationSpec = tween(DocumentDetailExitFadeMillis))
                }
            }
        ) { backStackEntry ->
            val id = backStackEntry.arguments?.getLong("id") ?: return@composable
            val routeEnteredAtMillis = remember(backStackEntry.id) { System.currentTimeMillis() }
            LaunchedEffect(backStackEntry.id) {
                documentTransitionCoordinator.beginDetailEntry()
                // Fallback ceiling only: normally onPdfFirstPageRendered completes
                // entry as soon as page zero is ready, so chrome never appears
                // before the content it belongs to. This just guards against a
                // render that errors out and never sends that signal.
                delay(DocumentDetailChromeFallbackMillis)
                documentTransitionCoordinator.completeDetailEntry()
            }
            val transitionContext = DocumentSharedTransitionContext(
                transitionScope = this@DocumentsSharedTransitionHost,
                visibilityScope = this@composable,
                sourceKeyFor = { documentId ->
                    documentTransitionCoordinator.originFor(documentId)?.sharedThumbnailKey
                        ?: DocumentSharedKey(documentId, backStackEntry.id, "detail-document-$documentId", DocumentSharedElement.Thumbnail)
                },
                activeKey = { documentTransitionCoordinator.activeSharedThumbnailKeyFor(id) }
            )
            CompositionLocalProvider(LocalDocumentSharedTransition provides transitionContext) {
            DocumentDetailRoute(
                args = DocumentDetailRouteArgs(
                    documentId = id,
                    // Chrome is visible from the first frame: only the exit fade
                    // (ExitingDetail) hides it. Waiting for a "ready" signal on
                    // entry is what caused the top bar/action rail to visibly
                    // lag behind the rest of the screen.
                    detailChromeVisible =
                        documentTransitionCoordinator.chromeState != DocumentFlowChromeState.ExitingDetail,
                    openReminderSheet = documentTransitionCoordinator.shouldOpenReminderSheet(id),
                    startSigning = documentTransitionCoordinator.shouldStartSigning(id),
                    thumbnailHandoff = documentTransitionCoordinator.thumbnailHandoffFor(id),
                    routeTelemetryKey = backStackEntry.id,
                    routeEnteredAtMillis = routeEnteredAtMillis
                ),
                navigation = DocumentDetailRouteNavigation(
                    onNavigateBack = {
                        navigateBackFromDocumentDetail(
                            navController = navController,
                            documentTransitionCoordinator = documentTransitionCoordinator,
                            documentId = id
                        )
                    },
                    onNavigateToPaywall = { source ->
                        navController.navigate(Routes.paywall(source)) {
                            launchSingleTop = true
                        }
                    },
                    onNavigateToSignDocument = { documentId ->
                        navController.navigate(Routes.signDocument(documentId)) {
                            launchSingleTop = true
                        }
                    },
                    onNavigateToDocuments = {
                        navController.navigate(Routes.DOCUMENTS) {
                            popUpTo(Routes.DOCUMENTS) { inclusive = false }
                            launchSingleTop = true
                        }
                    },
                    onSignedCopySaved = { signedId, cameFromPostScan ->
                        // Confirmation is shown on the destination, not on the (torn-down)
                        // signing surface — carry it across the navigation as a one-shot.
                        documentTransitionCoordinator.requestSignedCopyToast(signedId)
                        if (cameFromPostScan) {
                            // Scan-to-sign: the work is done, land back on the documents list.
                            navController.navigate(Routes.DOCUMENTS) {
                                popUpTo(Routes.DOCUMENTS) { inclusive = false }
                                launchSingleTop = true
                            }
                        } else {
                            // In-detail signing: swap the viewer to the freshly signed copy.
                            beginDocumentDetailFadeNavigation(
                                navController = navController,
                                documentTransitionCoordinator = documentTransitionCoordinator,
                                documentId = signedId,
                                popUpToDocuments = true
                            )
                        }
                    }
                ),
                callbacks = DocumentDetailRouteCallbacks(
                    onPdfFirstPageRendered = { documentId ->
                        documentTransitionCoordinator.releaseThumbnailHandoff(documentId)
                        documentTransitionCoordinator.completeDetailEntry()
                    },
                    onOpenReminderSheetConsumed = { documentId ->
                        documentTransitionCoordinator.consumeReminderSheetRequest(documentId)
                    },
                    onStartSigningConsumed = { documentId ->
                        documentTransitionCoordinator.consumeSigningRequest(documentId)
                    }
                )
            )
            }
        }

        composable(
            route = Routes.PDF_VIEWER,
            arguments = listOf(navArgument("id") { type = NavType.LongType }),
            popExitTransition = { ExitTransition.None },
            popEnterTransition = { EnterTransition.None }
        ) { backStackEntry ->
            val id = backStackEntry.arguments?.getLong("id") ?: return@composable
            PdfViewerRoute(
                documentId = id,
                onNavigateBack = { navController.popBackStack() },
                platform = rememberPdfViewerRoutePlatform()
            )
        }

        composable(
            route = Routes.SIGN_DOCUMENT,
            arguments = listOf(navArgument("id") { type = NavType.LongType })
        ) { backStackEntry ->
            val id = backStackEntry.arguments?.getLong("id") ?: return@composable
            SignDocumentRoute(
                documentId = id,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToSignedDocument = { signedId ->
                    beginDocumentDetailFadeNavigation(
                        navController = navController,
                        documentTransitionCoordinator = documentTransitionCoordinator,
                        documentId = signedId,
                        popUpToDocuments = true
                    )
                },
                onNavigateToCapacityPaywall = {
                    navController.navigate(Routes.paywall(PaywallSource.DOCUMENT_LIMIT)) {
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(
            route = Routes.POST_SCAN_REVIEW,
            arguments = listOf(navArgument("id") { type = NavType.LongType }),
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None },
            popEnterTransition = { EnterTransition.None },
            popExitTransition = { ExitTransition.None }
        ) { backStackEntry ->
            val id = backStackEntry.arguments?.getLong("id") ?: return@composable
            val postScanViewModel: DocumentDetailViewModel = hiltViewModel()
            PostScanReviewRoute(
                documentId = id,
                navigation = PostScanReviewNavigation(
                    onNavigateBack = { navController.popBackStack() },
                    onNavigateToDocuments = {
                        navController.navigate(Routes.DOCUMENTS) {
                            popUpTo(Routes.DOCUMENTS) { inclusive = false }
                            launchSingleTop = true
                        }
                    },
                    onNavigateToPaywall = { source ->
                        navController.navigate(Routes.paywall(source)) {
                            popUpTo(Routes.DOCUMENTS) { inclusive = false }
                            launchSingleTop = true
                        }
                    },
                    // Post-scan "Sign now": the review already saved the document, so hand
                    // off to Detail with signing armed rather than to the standalone signing
                    // screen. Signing then happens on the same in-place surface as everywhere
                    // else, and leaving it drops the user on the document, not on a dead end.
                    onNavigateToSignDocument = { documentId ->
                        beginDocumentDetailFadeNavigation(
                            navController = navController,
                            documentTransitionCoordinator = documentTransitionCoordinator,
                            documentId = documentId,
                            startSigning = true,
                            popUpToDocuments = true
                        )
                    }
                ),
                lifecycle = PostScanReviewLifecycle(
                    onReady = {},
                    onExitStarted = onPostScanReviewExitStarted,
                    onExitCancelled = onPostScanReviewExitCancelled,
                    onFinished = onPostScanReviewFinished
                ),
                controller = postScanViewModel
            )
        }

        composable(
            route = Routes.POST_SCAN_REVIEW_SESSION,
            arguments = listOf(navArgument("sessionId") { type = NavType.StringType }),
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None },
            popEnterTransition = { EnterTransition.None },
            popExitTransition = { ExitTransition.None }
        ) { backStackEntry ->
            val sessionId = backStackEntry.arguments?.getString("sessionId") ?: return@composable
            val postScanViewModel: DocumentDetailViewModel = hiltViewModel()
            PostScanReviewSessionRoute(
                sessionId = sessionId,
                navigation = PostScanReviewNavigation(
                    onNavigateBack = { navController.popBackStack() },
                    onNavigateToDocuments = {
                        navController.navigate(Routes.DOCUMENTS) {
                            popUpTo(Routes.DOCUMENTS) { inclusive = false }
                            launchSingleTop = true
                        }
                    },
                    onNavigateToPaywall = { source ->
                        navController.navigate(Routes.paywall(source)) {
                            popUpTo(Routes.DOCUMENTS) { inclusive = false }
                            launchSingleTop = true
                        }
                    },
                    // Same handoff as the non-session post-scan route above.
                    onNavigateToSignDocument = { documentId ->
                        beginDocumentDetailFadeNavigation(
                            navController = navController,
                            documentTransitionCoordinator = documentTransitionCoordinator,
                            documentId = documentId,
                            startSigning = true,
                            popUpToDocuments = true
                        )
                    }
                ),
                lifecycle = PostScanReviewLifecycle(
                    onContentReady = {
                        onPostScanReviewSessionFinalContentReady(sessionId)
                    },
                    onReady = { onPostScanReviewSessionReady(sessionId) },
                    onExitStarted = onPostScanReviewExitStarted,
                    onExitCancelled = onPostScanReviewExitCancelled,
                    onFinished = onPostScanReviewFinished
                ),
                onHandoffPreviewReady = { bitmap, pageCount ->
                    onPostScanReviewSessionHandoffPreviewReady(sessionId, bitmap, pageCount)
                },
                reviewController = postScanViewModel
            )
        }

        composable(Routes.SETTINGS) {
            TopLevelDestination(shellPadding) {
                SettingsRoute(
                    onNavigateToPrivacy = {
                        navController.navigate(Routes.SETTINGS_PRIVACY) {
                            launchSingleTop = true
                        }
                    },
                    onNavigateToBackup = {
                        navController.navigate(Routes.SETTINGS_BACKUP) {
                            launchSingleTop = true
                        }
                    },
                    onNavigateToSignature = {
                        navController.navigate(Routes.SETTINGS_SIGNATURE) {
                            launchSingleTop = true
                        }
                    },
                    onNavigateToPaywall = { source ->
                        navController.navigate(Routes.paywall(source))
                    },
                    onAppLockConfirmed = onAppLockConfirmed,
                    platform = rememberSettingsPlatformHost(onTrustedExternalActivityStarted),
                )
            }
        }

        composable(Routes.SETTINGS_BACKUP) {
            BackupSettingsRoute(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Routes.SETTINGS_SIGNATURE) {
            SignatureSettingsRoute(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Routes.SETTINGS_PRIVACY) {
            SettingsPrivacyRoute(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Routes.FREE_PRO_INFO) {
            WelcomeValueRoute(
                mode = WelcomeValueMode.Settings,
                onContinue = { navController.navigateUp() },
                onClose = { navController.navigateUp() }
            )
        }

        composable(
            route = Routes.PAYWALL,
            arguments = listOf(navArgument("source") { defaultValue = PaywallSource.UNKNOWN })
        ) { backStackEntry ->
            val source = backStackEntry.arguments?.getString("source") ?: PaywallSource.UNKNOWN
            PaywallRoute(
                source = source,
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
    }
}

private const val DocumentDetailExitFadeMillis = 140
private const val DocumentDetailChromeFallbackMillis = 2_000L

private fun beginDocumentDetailNavigation(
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

private fun beginDocumentDetailFadeNavigation(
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

private fun navigateBackFromDocumentDetail(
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

private fun DocumentListOrigin.toTopLevelDestinationKey(): TopLevelDestinationKey =
    when (this) {
        DocumentListOrigin.Start -> TopLevelDestinationKey.Home
        DocumentListOrigin.Folders -> TopLevelDestinationKey.Folders
        DocumentListOrigin.Favorites -> TopLevelDestinationKey.Favorites
    }

@Composable
private fun rememberSelectionChromeOwnerId(backStackEntry: NavBackStackEntry): ChromeOwnerId =
    remember(backStackEntry) { ChromeOwnerId(backStackEntry.id) }

@Composable
private fun sharedDocumentsViewModelOrLocal(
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
private fun TopLevelDestination(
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
