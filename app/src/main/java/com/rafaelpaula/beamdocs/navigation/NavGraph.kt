package com.rafaelpaula.beamdocs.navigation

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FabPosition
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.navigation.NavType
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailRoute
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailViewModel
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsRoute
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsTopLevelMode
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsViewModel
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanReviewRoute
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentRemindersRoute
import com.rafaelpaula.beamdocs.paywall.PaywallSource
import com.rafaelpaula.beamdocs.core.security.AppLockGate
import com.rafaelpaula.beamdocs.core.security.AppLockViewModel
import com.rafaelpaula.beamdocs.core.security.SecureWindowForRoute
import com.rafaelpaula.beamdocs.core.security.createAppLockCredentialIntent
import com.rafaelpaula.beamdocs.settings.ui.SettingsPrivacyRoute
import com.rafaelpaula.beamdocs.settings.ui.SettingsRoute
import com.rafaelpaula.beamdocs.settings.ui.BackupSettingsRoute
import com.rafaelpaula.beamdocs.settings.ui.SignatureSettingsRoute
import com.rafaelpaula.beamdocs.paywall.ui.PaywallRoute
import com.rafaelpaula.beamdocs.scanner.ui.ScanUiState
import com.rafaelpaula.beamdocs.scanner.ui.ScanViewModel
import com.rafaelpaula.beamdocs.scanner.ui.toActionRes
import com.rafaelpaula.beamdocs.scanner.ui.toMessageRes
import com.rafaelpaula.beamdocs.scanner.ui.toPaywallSource
import com.rafaelpaula.beamdocs.signatures.ui.SignDocumentRoute

@Composable
fun NavGraph(
    scanViewModel: ScanViewModel = hiltViewModel(),
    appLockViewModel: AppLockViewModel = hiltViewModel()
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scanState by scanViewModel.uiState.collectAsStateWithLifecycle()
    val currentScanState by rememberUpdatedState(scanState)
    val appLockState by appLockViewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    SecureWindowForRoute(
        route = currentRoute,
        appLockEnabled = appLockState.appLockEnabled
    )
    val showShell = currentRoute in topLevelRoutes
    val showScanFab = currentRoute in scanFabRoutes
    var showHomeEmptyScanPulse by remember { mutableStateOf(false) }
    val scanLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        scanViewModel.handleScanResult(result.resultCode, result.data)
    }
    val importPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { scanViewModel.importPdf(OperationalUri.from(it)) }
    }
    val appUnlockLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        appLockViewModel.onAuthenticationPromptFinished()
        if (result.resultCode == Activity.RESULT_OK) {
            appLockViewModel.onUnlockSucceeded()
        } else {
            appLockViewModel.refreshLockState()
        }
    }

    val startScan = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        scanViewModel.startScan(context as Activity, scanLauncher, requiresSignature = false)
    }
    val startImport = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        importPdfLauncher.launch(arrayOf(PDF_MIME_TYPE))
    }

    LaunchedEffect(scanState) {
        when (val state = scanState) {
            is ScanUiState.Success -> {
                scanViewModel.resetState()
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                navController.navigate(Routes.postScanReview(state.documentId)) {
                    popUpTo(Routes.DOCUMENTS) { inclusive = false }
                    launchSingleTop = true
                }
                snackbarHostState.showSnackbar(context.getString(R.string.scan_ready_to_review))
            }
            is ScanUiState.ImportSuccess -> {
                scanViewModel.resetState()
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                navController.navigate(Routes.postScanReview(state.documentId)) {
                    popUpTo(Routes.DOCUMENTS) { inclusive = false }
                    launchSingleTop = true
                }
                snackbarHostState.showSnackbar(context.getString(R.string.import_ready_to_review))
            }
            is ScanUiState.Error -> {
                val result = snackbarHostState.showSnackbar(
                    message = context.getString(state.error.toMessageRes()),
                    actionLabel = state.error.toActionRes()?.let(context::getString)
                )
                val paywallSource = state.error.toPaywallSource()
                if (result == SnackbarResult.ActionPerformed && paywallSource != null) {
                    navController.navigate(Routes.paywall(paywallSource)) {
                        popUpTo(Routes.DOCUMENTS) { inclusive = false }
                        launchSingleTop = true
                    }
                }
                scanViewModel.resetState()
            }
            else -> Unit
        }
    }

    DisposableEffect(lifecycleOwner, appLockState.appLockEnabled) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> appLockViewModel.onAppForegrounded()
                Lifecycle.Event.ON_STOP -> appLockViewModel.onAppBackgrounded(
                    externalScannerActive = currentScanState is ScanUiState.Scanning ||
                        currentScanState is ScanUiState.Saving
                )
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    BackHandler(enabled = appLockState.isInitializing || appLockState.isLocked) {
        // App Lock owns navigation while locked; do not let Back move routes underneath it.
    }

    BackHandler(enabled = !appLockState.isInitializing && !appLockState.isLocked && currentRoute in topLevelRoutes && currentRoute != Routes.DOCUMENTS) {
        navController.navigate(Routes.DOCUMENTS) {
            popUpTo(Routes.DOCUMENTS) { inclusive = false }
            launchSingleTop = true
        }
    }

    Scaffold(
        bottomBar = {
            if (showShell && !appLockState.isInitializing && !appLockState.isLocked) {
                BeamDocsBottomNavigation(
                    currentRoute = currentRoute,
                    onDestinationClick = { route ->
                        navController.navigate(route) {
                            popUpTo(Routes.DOCUMENTS) { inclusive = false }
                            launchSingleTop = true
                        }
                    }
                )
            }
        },
        floatingActionButton = {
            if (showScanFab && !appLockState.isInitializing && !appLockState.isLocked) {
                BeamDocsScanFab(
                    onClick = startScan,
                    pulse = currentRoute == Routes.DOCUMENTS && showHomeEmptyScanPulse,
                    modifier = Modifier.offset(y = -BeamUi.space24)
                )
            }
        },
        floatingActionButtonPosition = FabPosition.End,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background
    ) { shellPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            if (appLockState.isInitializing) {
                // Keep app content out of composition until the persisted App Lock setting is known.
            } else if (appLockState.isLocked) {
                AppLockGate(
                    isLocked = true,
                    authenticationPromptPending = appLockState.authenticationPromptPending,
                    onUnlockClick = {
                        val intent = context.createAppLockCredentialIntent() ?: return@AppLockGate
                        appLockViewModel.onAuthenticationPromptShown()
                        appUnlockLauncher.launch(intent)
                    }
                )
            } else {
                NavHost(
                    navController = navController,
                    startDestination = Routes.DOCUMENTS,
                    modifier = Modifier.padding(if (showShell) shellPadding else PaddingValues())
                ) {
        composable(Routes.DOCUMENTS) {
            val documentsViewModel: DocumentsViewModel = hiltViewModel()
            DocumentsRoute(
                topLevelMode = DocumentsTopLevelMode.Home,
                isScanning = scanState is ScanUiState.Scanning,
                isSaving = scanState is ScanUiState.Saving,
                snackbarHostState = snackbarHostState,
                onNavigateToDetail = { id ->
                    navController.navigate(Routes.documentDetail(id)) {
                        launchSingleTop = true
                    }
                },
                onNavigateToReminders = {
                    navController.navigate(Routes.DOCUMENT_REMINDERS) {
                        launchSingleTop = true
                    }
                },
                onNavigateToPostScanReview = { id ->
                    navController.navigate(Routes.postScanReview(id)) {
                        popUpTo(Routes.DOCUMENTS) { inclusive = false }
                        launchSingleTop = true
                    }
                },
                onNavigateToSettings = {
                    navController.navigate(Routes.SETTINGS) {
                        launchSingleTop = true
                    }
                },
                onNavigateToPaywall = { source ->
                    navController.navigate(Routes.paywall(source)) {
                        popUpTo(Routes.DOCUMENTS) { inclusive = false }
                        launchSingleTop = true
                    }
                },
                onNavigateToSignDocument = { id ->
                    navController.navigate(Routes.signDocument(id)) {
                        launchSingleTop = true
                    }
                },
                onScanClick = startScan,
                onImportPdfClick = startImport,
                onHomeEmptyChanged = { showHomeEmptyScanPulse = it },
                viewModel = documentsViewModel
            )
        }

        composable(Routes.FOLDERS) {
            val documentsBackStackEntry = remember(navController) {
                navController.getBackStackEntry(Routes.DOCUMENTS)
            }
            val documentsViewModel: DocumentsViewModel = hiltViewModel(documentsBackStackEntry)
            DocumentsRoute(
                topLevelMode = DocumentsTopLevelMode.Folders,
                isScanning = scanState is ScanUiState.Scanning,
                isSaving = scanState is ScanUiState.Saving,
                snackbarHostState = snackbarHostState,
                onNavigateToDetail = { id ->
                    navController.navigate(Routes.documentDetail(id)) {
                        launchSingleTop = true
                    }
                },
                onNavigateToReminders = {
                    navController.navigate(Routes.DOCUMENT_REMINDERS) {
                        launchSingleTop = true
                    }
                },
                onNavigateToPostScanReview = { id ->
                    navController.navigate(Routes.postScanReview(id)) {
                        popUpTo(Routes.DOCUMENTS) { inclusive = false }
                        launchSingleTop = true
                    }
                },
                onNavigateToSettings = {
                    navController.navigate(Routes.SETTINGS) {
                        launchSingleTop = true
                    }
                },
                onNavigateToPaywall = { source ->
                    navController.navigate(Routes.paywall(source)) {
                        popUpTo(Routes.DOCUMENTS) { inclusive = false }
                        launchSingleTop = true
                    }
                },
                onNavigateToSignDocument = { id ->
                    navController.navigate(Routes.signDocument(id)) {
                        launchSingleTop = true
                    }
                },
                onScanClick = startScan,
                onImportPdfClick = startImport,
                onHomeEmptyChanged = { showHomeEmptyScanPulse = false },
                viewModel = documentsViewModel
            )
        }

        composable(Routes.DOCUMENT_REMINDERS) {
            val documentsBackStackEntry = remember(navController) {
                navController.getBackStackEntry(Routes.DOCUMENTS)
            }
            val documentsViewModel: DocumentsViewModel = hiltViewModel(documentsBackStackEntry)
            DocumentRemindersRoute(
                showBackButton = false,
                snackbarHostState = snackbarHostState,
                hostSnackbar = false,
                onNavigateBack = {
                    navController.navigate(Routes.DOCUMENTS) {
                        popUpTo(Routes.DOCUMENTS) { inclusive = false }
                        launchSingleTop = true
                    }
                },
                onNavigateToDetail = { id ->
                    navController.navigate(Routes.documentDetail(id)) {
                        launchSingleTop = true
                    }
                },
                viewModel = documentsViewModel
            )
        }

        composable(
            route = Routes.DOCUMENT_DETAIL,
            arguments = listOf(
                navArgument("id") { type = NavType.LongType },
                navArgument("review") {
                    type = NavType.BoolType
                    defaultValue = false
                }
            )
        ) { backStackEntry ->
            val id = backStackEntry.arguments?.getLong("id") ?: return@composable
            val isReviewMode = backStackEntry.arguments?.getBoolean("review") ?: false
            DocumentDetailRoute(
                documentId = id,
                isReviewMode = isReviewMode,
                onNavigateBack = { navController.popBackStack() },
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
                        popUpTo(Routes.DOCUMENTS) { inclusive = true }
                        launchSingleTop = true
                    }
                }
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
                    navController.navigate(Routes.documentDetail(signedId)) {
                        popUpTo(Routes.DOCUMENTS) { inclusive = false }
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(
            route = Routes.POST_SCAN_REVIEW,
            arguments = listOf(navArgument("id") { type = NavType.LongType })
        ) { backStackEntry ->
            val id = backStackEntry.arguments?.getLong("id") ?: return@composable
            val postScanViewModel: DocumentDetailViewModel = hiltViewModel()
            PostScanReviewRoute(
                documentId = id,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToDocuments = {
                    navController.navigate(Routes.DOCUMENTS) {
                        popUpTo(Routes.DOCUMENTS) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onNavigateToPaywall = { source ->
                    navController.navigate(Routes.paywall(source)) {
                        popUpTo(Routes.DOCUMENTS) { inclusive = false }
                        launchSingleTop = true
                    }
                },
                onNavigateToSignDocument = { documentId ->
                    navController.navigate(Routes.signDocument(documentId)) {
                        popUpTo(Routes.DOCUMENTS) { inclusive = false }
                        launchSingleTop = true
                    }
                },
                controller = postScanViewModel
            )
        }

        composable(Routes.SETTINGS) {
            SettingsRoute(
                onNavigateBack = {
                    navController.navigate(Routes.DOCUMENTS) {
                        popUpTo(Routes.DOCUMENTS) { inclusive = false }
                        launchSingleTop = true
                    }
                },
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
                }
            )
        }

        composable(Routes.SETTINGS_BACKUP) {
            BackupSettingsRoute(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Routes.SETTINGS_SIGNATURE) {
            SignatureSettingsRoute(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToPaywall = { source ->
                    navController.navigate(Routes.paywall(source)) {
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(Routes.SETTINGS_PRIVACY) {
            SettingsPrivacyRoute(
                onNavigateBack = { navController.popBackStack() },
                onAppLockConfirmed = { appLockViewModel.onUnlockSucceeded() }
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
}
}

@Composable
private fun BeamDocsBottomNavigation(
    currentRoute: String?,
    onDestinationClick: (String) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(
                start = BeamUi.space16,
                top = BeamUi.space8,
                end = BeamUi.space16,
                bottom = BeamUi.space12
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = BeamDocsBottomNavMaxWidth)
                .height(BeamDocsBottomNavHeight),
            shape = RoundedCornerShape(BeamRadius.sheet),
            color = BeamSurface.surfaceFloating,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            tonalElevation = BeamElevation.raised,
            shadowElevation = BeamElevation.floating,
            border = BorderStroke(BeamUi.borderHairline, BeamSurface.borderSubtle)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .padding(horizontal = BeamUi.space4),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                bottomDestinations.forEach { destination ->
                    BeamDocsBottomNavigationItem(
                        destination = destination,
                        selected = currentRoute == destination.route,
                        onClick = { onDestinationClick(destination.route) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun BeamDocsBottomNavigationItem(
    destination: BottomDestination,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Column(
        modifier = modifier
            .fillMaxHeight()
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.Tab
            )
            .padding(vertical = BeamUi.space8),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = destination.icon,
            contentDescription = stringResource(destination.labelRes),
            tint = contentColor,
            modifier = Modifier.size(BeamUi.iconMd)
        )
        Text(
            text = stringResource(destination.labelRes),
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BeamDocsScanFab(
    onClick: () -> Unit,
    pulse: Boolean,
    modifier: Modifier = Modifier
) {
    if (!pulse) {
        FloatingActionButton(
            onClick = onClick,
            modifier = modifier,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ) {
            Icon(
                imageVector = Icons.Default.CameraAlt,
                contentDescription = stringResource(R.string.scan_paper_document)
            )
        }
        return
    }

    val transition = rememberInfiniteTransition(label = "scan_fab_empty_pulse")
    val pulseProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800),
            repeatMode = RepeatMode.Restart
        ),
        label = "scan_fab_empty_pulse_progress"
    )
    val ringAlpha = (1f - pulseProgress).coerceIn(0f, 1f)

    Box(
        modifier = modifier.size(96.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(74.dp)
                .graphicsLayer {
                    alpha = 0.22f * ringAlpha
                    scaleX = 1f + pulseProgress * 0.34f
                    scaleY = 1f + pulseProgress * 0.34f
                }
                .border(
                    width = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(BeamRadius.pill)
                )
        )
        Box(
            modifier = Modifier
                .size(66.dp)
                .graphicsLayer {
                    alpha = 0.26f * ringAlpha
                    scaleX = 1f + pulseProgress * 0.18f
                    scaleY = 1f + pulseProgress * 0.18f
                }
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(BeamRadius.pill)
                )
        )
        FloatingActionButton(
            onClick = onClick,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ) {
            Icon(
                imageVector = Icons.Default.CameraAlt,
                contentDescription = stringResource(R.string.scan_paper_document)
            )
        }
    }
}

private val BeamDocsBottomNavHeight = 68.dp
private val BeamDocsBottomNavMaxWidth = 520.dp

private data class BottomDestination(
    val route: String,
    val labelRes: Int,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

private val bottomDestinations = listOf(
    BottomDestination(Routes.DOCUMENTS, R.string.bottom_nav_home, Icons.Default.Home),
    BottomDestination(Routes.FOLDERS, R.string.folders, Icons.Default.Folder),
    BottomDestination(Routes.DOCUMENT_REMINDERS, R.string.reminders_screen_title, Icons.Default.Event),
    BottomDestination(Routes.SETTINGS, R.string.settings, Icons.Default.Settings)
)

private val topLevelRoutes = bottomDestinations.map { it.route }.toSet()
private val scanFabRoutes = setOf(
    Routes.DOCUMENTS,
    Routes.FOLDERS,
    Routes.DOCUMENT_REMINDERS
)

private const val PDF_MIME_TYPE = "application/pdf"
