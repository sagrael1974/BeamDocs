package com.rafaelpaula.beamdocs.signatures.ui

import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons

import android.app.Activity
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.Stable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.R
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.toShareableDocument
import com.rafaelpaula.beamdocs.documents.ui.rememberShareManager
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerClient
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerOptionsFactory
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerResult
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.SigningUnavailableReason
import com.rafaelpaula.beamdocs.signatures.policy.SignatureNudgeDirection
import com.rafaelpaula.beamdocs.signatures.policy.SignatureScalePolicy
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningSession
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningUi
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.components.BeamPageOverlaySurface
import com.rafaelpaula.beamdocs.core.ui.components.BeamQuickAction
import com.rafaelpaula.beamdocs.core.ui.components.BeamQuickActionStyle
import com.rafaelpaula.beamdocs.core.ui.components.BeamQuickActions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignDocumentRoute(
    documentId: Long,
    onNavigateBack: () -> Unit,
    onNavigateToSignedDocument: (Long) -> Unit,
    onNavigateToCapacityPaywall: () -> Unit,
    viewModel: SignDocumentViewModel = hiltViewModel()
) {
    val palette = BeamColors.current
    val snackbarHostState = remember { SnackbarHostState() }
    Scaffold(
        containerColor = palette.bg,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.sign_document_title)) },
                navigationIcon = {
                    IconButton(onClick = viewModel::back) {
                        Icon(BeamIcons.Back, contentDescription = stringResource(R.string.cd_back_button))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = palette.bg,
                    titleContentColor = palette.text,
                    navigationIconContentColor = palette.text
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        SignDocumentSessionHost(
            documentId = documentId,
            viewModel = viewModel,
            snackbarHostState = snackbarHostState,
            onExit = onNavigateBack,
            onOpenSignedDocument = onNavigateToSignedDocument,
            onNavigateToCapacityPaywall = onNavigateToCapacityPaywall,
            contentPadding = padding
        )
    }
}

/**
 * All signing-session wiring (ViewModel load, event collection, scan/image
 * launchers, draw + success dialogs) with the page body rendered into
 * [contentPadding]. Used by the standalone [SignDocumentRoute] (list entry points).
 * In-place signing on the detail screen uses [rememberInPlaceSigningSession] instead.
 */
@Composable
private fun SignDocumentSessionHost(
    documentId: Long,
    viewModel: SignDocumentViewModel,
    snackbarHostState: SnackbarHostState,
    onExit: () -> Unit,
    onOpenSignedDocument: (Long) -> Unit,
    onNavigateToCapacityPaywall: () -> Unit,
    contentPadding: PaddingValues
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scannerClient = remember { ScannerClient(ScannerOptionsFactory()) }
    val shareManager = rememberShareManager(context)
    val scope = rememberCoroutineScope()
    var signedCopy by remember { mutableStateOf<SignDocumentEvent.SignedCopyReady?>(null) }
    var showDrawDialog by remember { mutableStateOf(false) }

    val scanLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        when (val scanResult = scannerClient.parseResult(result.resultCode, result.data)) {
            is ScannerResult.PdfReady -> viewModel.saveSignatureFromPdf(scanResult.uri)
            else -> Unit
        }
    }

    val imageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) viewModel.saveSignatureFromImage(OperationalUri.from(uri))
    }

    LaunchedEffect(documentId) {
        viewModel.load(documentId)
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                SignDocumentEvent.NavigateBack -> onExit()
                SignDocumentEvent.NavigateToCapacityPaywall -> onNavigateToCapacityPaywall()
                is SignDocumentEvent.SignedCopyReady -> signedCopy = event
                is SignDocumentEvent.ShowError -> snackbarHostState.showSnackbar(event.message)
                is SignDocumentEvent.ShowSuccess -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    signedCopy?.let { ready ->
        val copy = ready.document
        SignedCopyReadyDialog(
            document = copy,
            canPromoteSignature = ready.canPromoteSignature,
            onSaveForFuture = viewModel::promoteSignatureToDefault,
            onDismiss = {
                signedCopy = null
                onExit()
            },
            onOpen = {
                signedCopy = null
                onOpenSignedDocument(copy.id)
            },
            onShare = {
                scope.launch {
                    val intent = shareManager.buildShareIntent(copy.toShareableDocument(), awaitPrepared = false)
                    if (intent == null) {
                        snackbarHostState.showSnackbar(context.getString(R.string.error_share_no_app))
                    } else {
                        runCatching {
                            context.startActivity(
                                android.content.Intent.createChooser(
                                    intent,
                                    context.getString(R.string.share_signed_copy)
                                )
                            )
                        }.onFailure {
                            snackbarHostState.showSnackbar(context.getString(R.string.error_share_no_app))
                        }
                    }
                }
            }
        )
    }

    if (showDrawDialog) {
        DrawSignatureDialog(
            onDismiss = { showDrawDialog = false },
            onConfirm = { drawn ->
                showDrawDialog = false
                viewModel.useDrawnSignature(drawn)
            }
        )
    }

    SignDocumentBody(
        state = state,
        contentPadding = contentPadding,
        scrollToPage = viewModel.scrollToPage,
        onGoToFoundField = viewModel::goToFoundField,
        onPageChanged = viewModel::onPageChanged,
        renderPage = viewModel::renderPage,
        onDrawSignature = { showDrawDialog = true },
        onUseSavedSignature = viewModel::useSavedSignature,
        onScanSignature = {
            val activity = context as? Activity ?: return@SignDocumentBody
            scannerClient.startScan(
                activity = activity,
                pageLimit = 1,
                onLaunchRequest = scanLauncher::launch,
                onFailure = { _, _ -> }
            )
        },
        onPickSignature = { imageLauncher.launch("image/*") },
        onPlacementChange = viewModel::updatePlacement,
        onMoveSignature = viewModel::moveSignature,
        onResizeSignature = viewModel::resizeSignature,
        onPageAspectRatio = viewModel::onPageAspectRatio,
        onBack = viewModel::back,
        onCancel = viewModel::back,
        onCancelSave = viewModel::cancelSave,
        onSave = viewModel::saveSignedCopy
    )
}

/**
 * The signing feature's binding of the host-facing [InPlaceSigningUi] contract.
 * The document detail screen reaches signing only through this, so `:feature:document`
 * never depends on `:feature:signatures`; the composition root installs it into
 * [com.rafaelpaula.beamdocs.signing.ui.LocalInPlaceSigningUi].
 */
object SignaturesInPlaceSigningUi : InPlaceSigningUi {

    @Composable
    override fun rememberSession(
        documentId: Long,
        currentPageIndex: Int?,
        snackbarHostState: SnackbarHostState,
        onExit: () -> Unit,
        onOpenSignedDocument: (Long) -> Unit,
        onNavigateToCapacityPaywall: () -> Unit,
    ): InPlaceSigningSession = rememberInPlaceSigningSession(
        documentId = documentId,
        currentPageIndex = currentPageIndex,
        snackbarHostState = snackbarHostState,
        onExit = onExit,
        onOpenSignedDocument = onOpenSignedDocument,
        onNavigateToCapacityPaywall = onNavigateToCapacityPaywall
    )

    @Composable
    override fun PageOverlay(session: InPlaceSigningSession, pageIndex: Int) {
        val signing = session.asSignDocumentSession()
        val preview = signing.state.signaturePreview ?: return
        SignatureOverlay(
            signatureBitmap = preview,
            placement = signing.state.placementFor(pageIndex),
            pageIndex = pageIndex,
            onPlacementChange = signing.onPlacementChange,
            onMoveSignature = signing.onMoveSignature,
            onResizeSignature = signing.onResizeSignature,
            onPageAspectRatio = signing.onPageAspectRatio
        )
    }

    @Composable
    override fun SourceSheetContent(session: InPlaceSigningSession, modifier: Modifier) {
        SignatureSourceSheetContent(session = session.asSignDocumentSession(), modifier = modifier)
    }

    @Composable
    override fun ActionBar(session: InPlaceSigningSession, modifier: Modifier) {
        SignatureActionBar(session = session.asSignDocumentSession(), modifier = modifier)
    }

    // Sessions only ever come from rememberSession above, so this is a programming
    // error rather than a state a host can reach.
    private fun InPlaceSigningSession.asSignDocumentSession(): SignDocumentSession =
        this as? SignDocumentSession
            ?: error("Session was not created by SignaturesInPlaceSigningUi.rememberSession")
}

/**
 * Headless in-place signing session for the "1A" flow: it owns the
 * [SignDocumentViewModel] (load, event collection, scan/image launchers, draw +
 * signed-copy dialogs) but renders **no** page chrome. The host screen (document
 * detail) draws the shared PDF viewer itself and injects [SignatureOverlay] into
 * the viewer's `pageOverlay`, so signing reuses the already-rendered document
 * instead of a second pager. Callers read [SignDocumentSession.state] and wire
 * its callbacks into the overlay, the source sheet, and the bottom action bar.
 *
 * Call this only while signing is active; the ViewModel is scoped to the host's
 * navigation entry, so it survives entering/leaving signing within the screen.
 */
@Composable
internal fun rememberInPlaceSigningSession(
    documentId: Long,
    currentPageIndex: Int?,
    snackbarHostState: SnackbarHostState,
    onExit: () -> Unit,
    onOpenSignedDocument: (Long) -> Unit,
    onNavigateToCapacityPaywall: () -> Unit,
    viewModel: SignDocumentViewModel = hiltViewModel()
): SignDocumentSession {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scannerClient = remember { ScannerClient(ScannerOptionsFactory()) }
    val shareManager = rememberShareManager(context)
    val scope = rememberCoroutineScope()
    var signedCopy by remember { mutableStateOf<SignDocumentEvent.SignedCopyReady?>(null) }
    var showDrawDialog by remember { mutableStateOf(false) }

    val scanLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        when (val scanResult = scannerClient.parseResult(result.resultCode, result.data)) {
            is ScannerResult.PdfReady -> viewModel.saveSignatureFromPdf(scanResult.uri)
            else -> Unit
        }
    }
    val imageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) viewModel.saveSignatureFromImage(OperationalUri.from(uri))
    }

    // Load once per document. Keyed on documentId ONLY: [currentPageIndex] just seeds
    // the entry page at first run — re-keying on it would reload on every page swipe and
    // wipe the placed signature. Ongoing page changes flow through onPageChanged instead.
    LaunchedEffect(documentId) {
        viewModel.load(documentId, currentPageIndex)
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                SignDocumentEvent.NavigateBack -> onExit()
                SignDocumentEvent.NavigateToCapacityPaywall -> onNavigateToCapacityPaywall()
                is SignDocumentEvent.SignedCopyReady -> signedCopy = event
                is SignDocumentEvent.ShowError -> snackbarHostState.showSnackbar(event.message)
                is SignDocumentEvent.ShowSuccess -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    signedCopy?.let { ready ->
        val copy = ready.document
        SignedCopyReadyDialog(
            document = copy,
            canPromoteSignature = ready.canPromoteSignature,
            onSaveForFuture = viewModel::promoteSignatureToDefault,
            onDismiss = {
                signedCopy = null
                onExit()
            },
            onOpen = {
                signedCopy = null
                onOpenSignedDocument(copy.id)
            },
            onShare = {
                scope.launch {
                    val intent = shareManager.buildShareIntent(copy.toShareableDocument(), awaitPrepared = false)
                    if (intent == null) {
                        snackbarHostState.showSnackbar(context.getString(R.string.error_share_no_app))
                    } else {
                        runCatching {
                            context.startActivity(
                                android.content.Intent.createChooser(
                                    intent,
                                    context.getString(R.string.share_signed_copy)
                                )
                            )
                        }.onFailure {
                            snackbarHostState.showSnackbar(context.getString(R.string.error_share_no_app))
                        }
                    }
                }
            }
        )
    }

    if (showDrawDialog) {
        DrawSignatureDialog(
            onDismiss = { showDrawDialog = false },
            onConfirm = { drawn ->
                showDrawDialog = false
                viewModel.useDrawnSignature(drawn)
            }
        )
    }

    return remember(state) {
        SignDocumentSession(
            state = state,
            onDrawSignature = { showDrawDialog = true },
            onUseSavedSignature = viewModel::useSavedSignature,
            onScanSignature = {
                val activity = context as? Activity ?: return@SignDocumentSession
                scannerClient.startScan(
                    activity = activity,
                    pageLimit = 1,
                    onLaunchRequest = scanLauncher::launch,
                    onFailure = { _, _ -> }
                )
            },
            onPickSignature = { imageLauncher.launch("image/*") },
            onPlacementChange = viewModel::updatePlacement,
            onMoveSignature = viewModel::moveSignature,
            onResizeSignature = viewModel::resizeSignature,
            onPageAspectRatio = viewModel::onPageAspectRatio,
            pageChanged = viewModel::onPageChanged,
            onGoToFoundField = viewModel::goToFoundField,
            onSave = viewModel::saveSignedCopy,
            onCancelSave = viewModel::cancelSave,
            onCancel = viewModel::back
        )
    }
}

/**
 * State + callbacks behind the host-facing [InPlaceSigningSession] contract. The
 * detail host sees only the contract; the composables in this module bind the rest
 * to the shared viewer overlay, the source sheet and the bottom bar.
 */
@Stable
class SignDocumentSession(
    val state: SignDocumentUiState,
    val onDrawSignature: () -> Unit,
    val onUseSavedSignature: () -> Unit,
    val onScanSignature: () -> Unit,
    val onPickSignature: () -> Unit,
    val onPlacementChange: (SignaturePlacement) -> Unit,
    val onMoveSignature: (SignatureNudgeDirection) -> Unit,
    val onResizeSignature: (Float) -> Unit,
    val onPageAspectRatio: (Float) -> Unit,
    private val pageChanged: (Int) -> Unit,
    val onGoToFoundField: () -> Unit,
    val onSave: () -> Unit,
    val onCancelSave: () -> Unit,
    val onCancel: () -> Unit
) : InPlaceSigningSession {
    override val isLoading: Boolean get() = state.isLoading

    override val hasSignature: Boolean get() = state.signaturePreview != null

    override fun onPageChanged(pageIndex: Int) = pageChanged(pageIndex)
}

/**
 * Source-picker content (draw / saved / gallery / photo) for the in-place signing
 * host — the body of the detail screen's source `ModalBottomSheet`. The host owns
 * the sheet and its "two-close rule" (dismiss = exit signing when no signature yet,
 * else back to placement); this only renders the options.
 */
@Composable
internal fun SignatureSourceSheetContent(
    session: SignDocumentSession,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        SignatureSourcePanel(
            hasSignature = session.hasSignature,
            hasSavedSignature = session.state.hasSavedSignature,
            foundField = session.state.foundSignatureField,
            onDrawSignature = session.onDrawSignature,
            onUseSavedSignature = session.onUseSavedSignature,
            onScanSignature = session.onScanSignature,
            onPickSignature = session.onPickSignature
        )
    }
}

/**
 * Docked bottom action bar for the in-place placement phase: Save (primary) +
 * Cancel, plus the "original stays unchanged" reassurance. Save is disabled until a
 * signature is placed and after a completed save (terminal), matching the standalone
 * screen.
 */
@Composable
internal fun SignatureActionBar(
    session: SignDocumentSession,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    // Deliberately not BeamAdaptiveContent here: that fills max height, which would
    // starve the weight(1f) viewer above to zero. This bar must wrap its content
    // height so the shared document keeps the space. We still read the adaptive
    // policy for the stacked-CTA decision without filling.
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val policy = BeamUi.layoutFor(
            width = maxWidth,
            height = maxHeight,
            fontScale = LocalDensity.current.fontScale
        ).adaptivePolicy
        Column(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            SignatureBottomActions(
                state = session.state,
                useStackedActions = policy.useStackedActionCta || policy.isLargeFontScale,
                onCancel = session.onCancel,
                onCancelSave = session.onCancelSave,
                onSave = session.onSave,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    BeamIcons.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(BeamUi.iconSm)
                )
                Spacer(Modifier.width(BeamUi.space8))
                Text(
                    text = stringResource(R.string.signing_trust_original_stays),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSub
                )
            }
        }
    }
}


@Composable
private fun SignDocumentBody(
    state: SignDocumentUiState,
    contentPadding: PaddingValues,
    scrollToPage: Flow<Int>,
    onGoToFoundField: () -> Unit,
    onPageChanged: (Int) -> Unit,
    renderPage: suspend (Int) -> Bitmap?,
    onDrawSignature: () -> Unit,
    onUseSavedSignature: () -> Unit,
    onScanSignature: () -> Unit,
    onPickSignature: () -> Unit,
    onPlacementChange: (SignaturePlacement) -> Unit,
    onMoveSignature: (SignatureNudgeDirection) -> Unit,
    onResizeSignature: (Float) -> Unit,
    onPageAspectRatio: (Float) -> Unit,
    onBack: () -> Unit,
    onCancel: () -> Unit,
    onCancelSave: () -> Unit,
    onSave: () -> Unit
) {
    when {
        state.isLoading -> Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }

        state.errorMessage != null -> Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .padding(BeamUi.space24),
            contentAlignment = Alignment.Center
        ) {
            Text(state.errorMessage, textAlign = TextAlign.Center)
        }

        state.unavailableReason != null -> SigningUnavailableContent(
            reason = state.unavailableReason,
            onBack = onBack,
            modifier = Modifier.padding(contentPadding)
        )

        else -> SignContent(
            state = state,
            modifier = Modifier.padding(contentPadding),
            scrollToPage = scrollToPage,
            onGoToFoundField = onGoToFoundField,
            onPageChanged = onPageChanged,
            renderPage = renderPage,
            onDrawSignature = onDrawSignature,
            onUseSavedSignature = onUseSavedSignature,
            onScanSignature = onScanSignature,
            onPickSignature = onPickSignature,
            onPlacementChange = onPlacementChange,
            onMoveSignature = onMoveSignature,
            onResizeSignature = onResizeSignature,
            onPageAspectRatio = onPageAspectRatio,
            onCancel = onCancel,
            onCancelSave = onCancelSave,
            onSave = onSave
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SignContent(
    state: SignDocumentUiState,
    modifier: Modifier,
    scrollToPage: Flow<Int>,
    onGoToFoundField: () -> Unit,
    onPageChanged: (Int) -> Unit,
    renderPage: suspend (Int) -> Bitmap?,
    onDrawSignature: () -> Unit,
    onUseSavedSignature: () -> Unit,
    onScanSignature: () -> Unit,
    onPickSignature: () -> Unit,
    onPlacementChange: (SignaturePlacement) -> Unit,
    onMoveSignature: (SignatureNudgeDirection) -> Unit,
    onResizeSignature: (Float) -> Unit,
    onPageAspectRatio: (Float) -> Unit,
    onCancel: () -> Unit,
    onCancelSave: () -> Unit,
    onSave: () -> Unit
) {
    BeamAdaptiveContent { metrics ->
        val policy = metrics.adaptivePolicy
        val palette = BeamColors.current
        val hasSignature = state.signaturePreview != null
        val sourceSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var showSources by remember { mutableStateOf(false) }

        // Open the source options once on entry when there is no signature yet — the
        // "tap Sign → options" slider the user expects. As a ModalBottomSheet (an overlay
        // with a scrim) it never resizes the document underneath, so entering signing keeps
        // the page in the same frame as the detail preview (no layout jump). SignContent
        // only composes after load completes, so signaturePreview is already final here.
        LaunchedEffect(Unit) {
            if (state.signaturePreview == null) showSources = true
        }
        // Once a signature is placed, dismiss the sheet cleanly: animate hide() first, then
        // drop it from composition (the recommended ModalBottomSheet pattern).
        LaunchedEffect(hasSignature) {
            if (hasSignature && showSources) {
                sourceSheetState.hide()
                showSources = false
            }
        }

        Box(modifier = modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                // The document keeps the same frame as the detail preview (fills the area,
                // detail-matching horizontal padding, no top inset) so switching into
                // signing does not move or resize the page. Long-lived edit controls float
                // over it; only source selection uses the modal sheet.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = BeamUi.space20)
                ) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = palette.surface,
                        shape = RoundedCornerShape(BeamRadius.xl)
                    ) {
                        SigningPagerPreview(
                            state = state,
                            scrollToPage = scrollToPage,
                            onPlacementChange = onPlacementChange,
                            onMoveSignature = onMoveSignature,
                            onResizeSignature = onResizeSignature,
                            onPageChanged = onPageChanged,
                            onPageAspectRatio = onPageAspectRatio,
                            renderPage = renderPage,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(
                                    start = BeamUi.space4,
                                    top = BeamUi.space8,
                                    end = BeamUi.space4,
                                    bottom = BeamUi.space8
                                )
                        )
                    }

                    if (state.isImportingSignature) {
                        SignatureImportingOverlay(modifier = Modifier.matchParentSize())
                    }

                    // Floating re-open trigger for the source sheet (change/add signature),
                    // so changing the source never resizes the document.
                    Surface(
                        onClick = { showSources = true },
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(BeamUi.space8),
                        shape = RoundedCornerShape(BeamRadius.pill),
                        color = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(BeamUi.borderThin, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Icon(
                            BeamIcons.Signature,
                            contentDescription = stringResource(R.string.add_signature_prompt),
                            modifier = Modifier
                                .padding(BeamUi.space8)
                                .size(BeamUi.iconSm)
                        )
                    }

                    // Precise-nudge controls float over the document (WCAG 2.2 SC 2.5.7
                    // non-drag alternative), keeping the docked footer a fixed height so the
                    // document height matches the detail preview.
                    if (hasSignature) {
                        SignaturePreciseBar(
                            onMove = onMoveSignature,
                            onResize = onResizeSignature,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = BeamUi.space12)
                        )
                    }

                    if (state.pendingFieldSuggestion != null) {
                        TextButton(
                            onClick = onGoToFoundField,
                            modifier = Modifier.align(Alignment.TopCenter)
                        ) {
                            Icon(BeamIcons.Info, contentDescription = null, modifier = Modifier.size(BeamUi.iconSm))
                            Spacer(Modifier.width(BeamUi.space8))
                            Text(stringResource(R.string.signature_go_to_found_field))
                        }
                    }
                }

                // Docked footer: Save/Cancel plus the "original stays" reassurance.
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = metrics.screenPaddingHorizontal)
                        .navigationBarsPadding()
                        .padding(top = BeamUi.space8, bottom = BeamUi.space12),
                    verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
                ) {
                    SignatureBottomActions(
                        state = state,
                        useStackedActions = policy.useStackedActionCta || policy.isLargeFontScale,
                        onCancel = onCancel,
                        onCancelSave = onCancelSave,
                        onSave = onSave,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            BeamIcons.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(BeamUi.iconSm)
                        )
                        Spacer(Modifier.width(BeamUi.space8))
                        Text(
                            text = stringResource(R.string.signing_trust_original_stays),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSub
                        )
                    }
                }
            }

            if (showSources) {
                ModalBottomSheet(
                    onDismissRequest = { showSources = false },
                    sheetState = sourceSheetState,
                    containerColor = palette.surface
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = metrics.screenPaddingHorizontal)
                            .navigationBarsPadding()
                            .padding(bottom = BeamUi.space16),
                        verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
                    ) {
                        SignatureSourcePanel(
                            hasSignature = hasSignature,
                            hasSavedSignature = state.hasSavedSignature,
                            foundField = state.foundSignatureField,
                            onDrawSignature = onDrawSignature,
                            onUseSavedSignature = onUseSavedSignature,
                            onScanSignature = onScanSignature,
                            onPickSignature = onPickSignature
                        )
                    }
                }
            }
        }
    } // close BeamAdaptiveContent
}

@Composable
private fun SignatureBottomActions(
    state: SignDocumentUiState,
    useStackedActions: Boolean,
    onCancel: () -> Unit,
    onCancelSave: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    // While saving, the Cancel button aborts the in-flight save instead of navigating
    // back — so a long save is always cancellable, and stays enabled.
    val cancelClick = if (state.isSaving) onCancelSave else onCancel
    if (useStackedActions) {
        Column(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            SignatureSaveButton(
                state = state,
                onSave = onSave,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedButton(
                onClick = cancelClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = BeamUi.minTouchTarget),
                shape = RoundedCornerShape(BeamUi.dialogButtonRadius)
            ) {
                Text(stringResource(R.string.cancel))
            }
        }
    } else {
        Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            OutlinedButton(
                onClick = cancelClick,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = BeamUi.minTouchTarget),
                shape = RoundedCornerShape(BeamUi.dialogButtonRadius)
            ) {
                Text(stringResource(R.string.cancel))
            }
            SignatureSaveButton(
                state = state,
                onSave = onSave,
                modifier = Modifier.weight(2f)
            )
        }
    }
}

@Composable
private fun SignatureSaveButton(
    state: SignDocumentUiState,
    onSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onSave,
        enabled = state.signaturePreview != null && state.pageCount > 0 &&
            !state.isSaving && !state.saveCompleted,
        modifier = modifier.heightIn(min = BeamUi.minTouchTarget),
        shape = RoundedCornerShape(BeamUi.dialogButtonRadius)
    ) {
        if (state.isSaving) {
            CircularProgressIndicator(
                modifier = Modifier.size(BeamUi.signatureActionIconSize),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary
            )
        } else {
            Icon(BeamIcons.Check, contentDescription = null, modifier = Modifier.size(BeamUi.signatureActionIconSize))
        }
        Spacer(Modifier.width(BeamUi.space8))
        Text(stringResource(R.string.save_signed_copy))
    }
}

@Composable
private fun SignatureSourcePanel(
    hasSignature: Boolean,
    hasSavedSignature: Boolean,
    foundField: Boolean,
    onDrawSignature: () -> Unit,
    onUseSavedSignature: () -> Unit,
    onScanSignature: () -> Unit,
    onPickSignature: () -> Unit
) {
    val palette = BeamColors.current
    Surface(
        shape = RoundedCornerShape(BeamRadius.md),
        color = palette.actionDefaultContainer
    ) {
        Column(
            modifier = Modifier.padding(BeamUi.space16),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    BeamIcons.Signature,
                    contentDescription = null,
                    tint = if (hasSignature) palette.success else palette.secondary
                )
                Spacer(Modifier.width(BeamUi.space8))
                Text(
                    text = if (hasSignature) {
                        if (foundField) {
                            stringResource(R.string.signature_field_found)
                        } else {
                            stringResource(R.string.signature_saved_locally)
                        }
                    } else {
                        stringResource(R.string.add_signature_prompt)
                    },
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = if (hasSignature) {
                    stringResource(R.string.signature_local_private_note)
                } else {
                    stringResource(R.string.signature_first_time_body)
                },
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSub
            )

            BeamQuickActions(
                actions = buildList {
                    // Drawing is the zero-friction path (no paper, no camera), so it leads
                    // the empty state; when a signature is already saved, "use saved" leads.
                    add(
                        BeamQuickAction(
                            label = stringResource(R.string.signature_draw),
                            icon = BeamIcons.Edit,
                            onClick = onDrawSignature,
                            style = if (hasSavedSignature) {
                                BeamQuickActionStyle.Default
                            } else {
                                BeamQuickActionStyle.Emphasized
                            }
                        )
                    )
                    if (hasSavedSignature) {
                        add(
                            BeamQuickAction(
                                label = stringResource(R.string.use_saved_signature),
                                icon = BeamIcons.Check,
                                onClick = onUseSavedSignature,
                                style = BeamQuickActionStyle.Emphasized
                            )
                        )
                    }
                    add(
                        BeamQuickAction(
                            // One stable label per action (Scan / Photo), matching the
                            // wording elsewhere — the action is the same whether or not a
                            // signature is already placed.
                            label = stringResource(R.string.scan_signature),
                            icon = BeamIcons.Scan,
                            onClick = onScanSignature,
                            style = BeamQuickActionStyle.Default
                        )
                    )
                    add(
                        BeamQuickAction(
                            label = stringResource(R.string.pick_signature),
                            icon = BeamIcons.Import,
                            onClick = onPickSignature
                        )
                    )
                }
            )
        }
    }
}

/**
 * −/+ resize handles for the selected signature, tethered to its selection frame
 * (WCAG 2.2 SC 2.5.7 non-drag alternative for resizing). Move-by-tap for
 * sighted-motor users is intentionally dropped here per product decision;
 * TalkBack still exposes move actions on the overlay, and moving is done by
 * dragging the signature body.
 *
 * These are **not** zoom controls — page zoom is off in signing mode — so they
 * belong to the object, not to the screen. Positioning is the call site's job.
 */
@Composable
private fun SignatureHandleBar(
    onResize: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    BeamPageOverlaySurface(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = BeamUi.space4)
    ) {
        SignatureHandleButton(
            icon = BeamIcons.Minus,
            actionLabel = stringResource(R.string.signature_shrink)
        ) { onResize(-SignatureScalePolicy.RESIZE_STEP_PERCENT) }
        SignatureHandleButton(
            icon = BeamIcons.Add,
            actionLabel = stringResource(R.string.signature_grow)
        ) { onResize(SignatureScalePolicy.RESIZE_STEP_PERCENT) }
    }
}

/**
 * 48dp target on the paper-locked surface: the tint comes from the surface's
 * content colour, never from `colorScheme`, because the page bitmap stays white
 * in dark mode.
 */
@Composable
private fun SignatureHandleButton(
    icon: ImageVector,
    actionLabel: String,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(BeamUi.minTouchTarget)
            .semantics { contentDescription = actionLabel }
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(BeamUi.iconMd)
        )
    }
}

@Composable
private fun SignaturePreciseBar(
    onMove: (SignatureNudgeDirection) -> Unit,
    onResize: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    // Compact single-row pill: four directional steps + shrink/grow. Lives above the
    // sheet peek so the signature stays visible while stepping. Each control is a 48dp
    // target with a spoken label, doubling as the visible form of the a11y actions.
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(BeamRadius.pill),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(BeamUi.borderThin, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = BeamUi.space4),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PreciseIconButton(
                icon = BeamIcons.ChevronLeft,
                contentDescription = stringResource(R.string.signature_nudge_left)
            ) { onMove(SignatureNudgeDirection.Left) }
            PreciseIconButton(
                icon = BeamIcons.ChevronUp,
                contentDescription = stringResource(R.string.signature_nudge_up)
            ) { onMove(SignatureNudgeDirection.Up) }
            PreciseIconButton(
                icon = BeamIcons.ChevronDown,
                contentDescription = stringResource(R.string.signature_nudge_down)
            ) { onMove(SignatureNudgeDirection.Down) }
            PreciseIconButton(
                icon = BeamIcons.ChevronRight,
                contentDescription = stringResource(R.string.signature_nudge_right)
            ) { onMove(SignatureNudgeDirection.Right) }

            Box(
                modifier = Modifier
                    .padding(horizontal = BeamUi.space4)
                    .width(BeamUi.borderThin)
                    .height(BeamUi.space24)
                    .background(MaterialTheme.colorScheme.outlineVariant)
            )

            PreciseIconButton(
                icon = BeamIcons.Minus,
                contentDescription = stringResource(R.string.signature_shrink)
            ) { onResize(-SignatureScalePolicy.RESIZE_STEP_PERCENT) }
            PreciseIconButton(
                icon = BeamIcons.Add,
                contentDescription = stringResource(R.string.signature_grow)
            ) { onResize(SignatureScalePolicy.RESIZE_STEP_PERCENT) }
        }
    }
}

@Composable
private fun PreciseIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(BeamUi.minTouchTarget)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(BeamUi.iconMd)
        )
    }
}

@Composable
private fun SignedCopyReadyDialog(
    document: DocumentItem,
    canPromoteSignature: Boolean,
    onSaveForFuture: () -> Unit,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onShare: () -> Unit
) {
    // The one-off signature can be kept as the default — but only from here, where the
    // user has just seen it work. Hides itself once promoted so it can't be tapped twice.
    var promoted by remember(document.id) { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = BeamIcons.Check,
                contentDescription = null,
                tint = BeamColors.current.success
            )
        },
        title = { Text(stringResource(R.string.signature_success_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space8)) {
                Text(stringResource(R.string.signature_success_body))
                Text(
                    text = document.fileName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (canPromoteSignature && !promoted) {
                    TextButton(
                        onClick = {
                            promoted = true
                            onSaveForFuture()
                        },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                    ) {
                        Icon(
                            BeamIcons.Signature,
                            contentDescription = null,
                            modifier = Modifier.size(BeamUi.signatureActionIconSize)
                        )
                        Spacer(Modifier.width(BeamUi.space8))
                        Text(stringResource(R.string.signature_save_for_future))
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onOpen) {
                Icon(
                    BeamIcons.External,
                    contentDescription = null,
                    modifier = Modifier.size(BeamUi.signatureActionIconSize)
                )
                Spacer(Modifier.width(BeamUi.space8))
                Text(stringResource(R.string.open_signed_copy))
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(BeamUi.space4)) {
                TextButton(onClick = onShare) {
                    Icon(
                        BeamIcons.Share,
                        contentDescription = null,
                        modifier = Modifier.size(BeamUi.signatureActionIconSize)
                    )
                    Spacer(Modifier.width(BeamUi.signatureContentSpacing))
                    Text(stringResource(R.string.share_signed_copy))
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.done))
                }
            }
        }
    )
}


@Composable
private fun SigningUnavailableContent(
    reason: SigningUnavailableReason,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val title = when (reason) {
        is SigningUnavailableReason.TooManyPages ->
            stringResource(R.string.signature_unavailable_too_many_pages_title)
        SigningUnavailableReason.TooLarge ->
            stringResource(R.string.signature_unavailable_too_large_title)
        SigningUnavailableReason.Unreadable ->
            stringResource(R.string.signature_preview_unavailable_title)
    }
    val body = when (reason) {
        is SigningUnavailableReason.TooManyPages ->
            stringResource(R.string.signature_unavailable_too_many_pages_body, reason.actual, reason.limit)
        SigningUnavailableReason.TooLarge ->
            stringResource(R.string.signature_unavailable_too_large_body)
        SigningUnavailableReason.Unreadable ->
            stringResource(R.string.signature_preview_unavailable_body)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(BeamUi.space24),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(BeamRadius.md),
            color = BeamColors.current.dangerCont,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(BeamUi.space20),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    textAlign = TextAlign.Center
                )
                Button(onClick = onBack) {
                    Text(stringResource(R.string.back))
                }
            }
        }
    }
}

@Composable
private fun SigningPagerPreview(
    state: SignDocumentUiState,
    scrollToPage: Flow<Int>,
    onPlacementChange: (SignaturePlacement) -> Unit,
    onMoveSignature: (SignatureNudgeDirection) -> Unit,
    onResizeSignature: (Float) -> Unit,
    onPageChanged: (Int) -> Unit,
    onPageAspectRatio: (Float) -> Unit,
    renderPage: suspend (Int) -> Bitmap?,
    modifier: Modifier = Modifier
) {
    val pagerState = rememberPagerState(initialPage = state.currentPageIndex) { state.pageCount }

    // Drive page changes off settledPage (not currentPage) so the counter does not
    // flash intermediate pages during a fling. The pager is created after load with
    // initialPage = restored/default page, so no VM->pager scroll sync is needed for
    // restore (unlike the viewer). See memory: viewer-pager-restore-sync.
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect(onPageChanged)
    }

    // Programmatic jumps: the OCR field-detection result (or the "go to found
    // field" action) asks the pager to animate to a specific page.
    LaunchedEffect(pagerState) {
        scrollToPage.collect { page -> pagerState.animateScrollToPage(page) }
    }

    Box(modifier = modifier) {
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            modifier = Modifier.fillMaxSize()
        ) { pageIndex ->
            SigningPage(
                pageIndex = pageIndex,
                isCurrent = pageIndex == state.currentPageIndex,
                signatureBitmap = state.signaturePreview,
                placement = state.currentPlacement,
                onPlacementChange = onPlacementChange,
                onMoveSignature = onMoveSignature,
                onResizeSignature = onResizeSignature,
                onPageAspectRatio = onPageAspectRatio,
                renderPage = renderPage
            )
        }

        if (state.pageCount > 1) {
            // Page counter as a top-right pill, matching the PDF viewer's indicator.
            // Follows currentPage so it tracks the swipe instantly.
            SigningPageIndicator(
                page = pagerState.currentPage,
                pageCount = state.pageCount,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(BeamUi.space8)
            )
        }
    }
}

@Composable
private fun SigningPageIndicator(
    page: Int,
    pageCount: Int,
    modifier: Modifier = Modifier
) {
    val displayPage = page.coerceIn(0, (pageCount - 1).coerceAtLeast(0)) + 1
    // The pill shows the short form because it sits in the cramped top band; a
    // screen reader has no such constraint and gets the full sentence.
    val accessibilityLabel = stringResource(
        R.string.pdf_viewer_page_indicator_a11y,
        displayPage,
        pageCount
    )
    Surface(
        modifier = modifier.clearAndSetSemantics {
            contentDescription = accessibilityLabel
        },
        shape = RoundedCornerShape(BeamRadius.pill),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(BeamUi.borderThin, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Text(
            text = stringResource(R.string.pdf_viewer_page_indicator, displayPage, pageCount),
            modifier = Modifier.padding(horizontal = BeamUi.space10, vertical = BeamUi.space4),
            style = MaterialTheme.typography.labelMedium
        )
    }
}

@Composable
private fun SignatureImportingOverlay(modifier: Modifier = Modifier) {
    // Dim scrim over the document card while a photo/scan is being processed, so the
    // screen reads as busy rather than frozen.
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(BeamRadius.lg))
            .background(BeamColors.current.bg.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            CircularProgressIndicator()
            Text(
                text = stringResource(R.string.signature_importing),
                style = MaterialTheme.typography.bodyMedium,
                color = BeamColors.current.text
            )
        }
    }
}

@Composable
private fun SigningPage(
    pageIndex: Int,
    isCurrent: Boolean,
    signatureBitmap: Bitmap?,
    placement: SignaturePlacement,
    onPlacementChange: (SignaturePlacement) -> Unit,
    onMoveSignature: (SignatureNudgeDirection) -> Unit,
    onResizeSignature: (Float) -> Unit,
    onPageAspectRatio: (Float) -> Unit,
    renderPage: suspend (Int) -> Bitmap?,
    modifier: Modifier = Modifier
) {
    val pageBitmap by produceState<Bitmap?>(initialValue = null, pageIndex) {
        value = renderPage(pageIndex)
    }

    val bitmap = pageBitmap
    if (bitmap == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val aspectRatio = bitmap.width.toFloat() / bitmap.height.toFloat()

    // Report the current page's real aspect ratio so the sheet's precise controls can
    // clamp the signature vertically without owning the page bitmap.
    LaunchedEffect(isCurrent, aspectRatio) {
        if (isCurrent) onPageAspectRatio(aspectRatio)
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        val density = LocalDensity.current
        val maxWidthPx = with(density) { maxWidth.toPx() }
        val maxHeightPx = with(density) { maxHeight.toPx() }
        val pageWidthPx = if (maxWidthPx / aspectRatio <= maxHeightPx) {
            maxWidthPx
        } else {
            maxHeightPx * aspectRatio
        }.coerceAtLeast(1f)
        val pageHeightPx = (pageWidthPx / aspectRatio).coerceAtLeast(1f)
        val pageWidthDp = with(density) { pageWidthPx.toDp() }
        val pageHeightDp = with(density) { pageHeightPx.toDp() }

        // The document is fixed (no zoom/pan): it fits the viewport and only the
        // signature is interactive — drag to move, pinch or corner handles to scale.
        Box(
            modifier = Modifier
                .size(pageWidthDp, pageHeightDp)
                .clip(RoundedCornerShape(BeamRadius.sm))
                .background(MaterialTheme.colorScheme.surface)
                .border(
                    BeamUi.borderThin,
                    MaterialTheme.colorScheme.outlineVariant,
                    RoundedCornerShape(BeamRadius.sm)
                ),
            contentAlignment = Alignment.TopStart
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = stringResource(R.string.cd_document_thumbnail),
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize()
            )

            if (isCurrent && signatureBitmap != null) {
                val currentPlacement by rememberUpdatedState(placement)
                val signatureWidth = pageWidthPx * placement.widthPercent
                val signatureHeight = signatureWidth / signatureBitmap.width * signatureBitmap.height
                val x = (pageWidthPx * placement.xPercent).toInt()
                val y = (pageHeightPx * placement.yPercent).toInt()
                val signatureAspectRatio = signatureBitmap.width.toFloat() / signatureBitmap.height.toFloat()

                // Screen-reader state + drag-free alternatives (WCAG 2.2 SC 2.5.7).
                // These read the current placement, so they re-announce as it changes.
                val overlayStateDescription = stringResource(
                    R.string.signature_overlay_state,
                    pageIndex + 1,
                    (placement.xPercent * 100).roundToInt(),
                    (placement.yPercent * 100).roundToInt()
                )
                val moveUpLabel = stringResource(R.string.signature_nudge_up)
                val moveDownLabel = stringResource(R.string.signature_nudge_down)
                val moveLeftLabel = stringResource(R.string.signature_nudge_left)
                val moveRightLabel = stringResource(R.string.signature_nudge_right)
                val growLabel = stringResource(R.string.signature_grow)
                val shrinkLabel = stringResource(R.string.signature_shrink)

                Box(
                    modifier = Modifier
                        .offset { IntOffset(x, y) }
                        // Touch/hit rectangle equals the graphic rectangle the clamp uses,
                        // so the two stay in sync (fixes the sizeIn-vs-clamp mismatch). The
                        // 48dp corner handles and the a11y actions cover small signatures.
                        .semantics(mergeDescendants = true) {
                            contentDescription = overlayStateDescription
                            customActions = listOf(
                                CustomAccessibilityAction(moveUpLabel) {
                                    onMoveSignature(SignatureNudgeDirection.Up); true
                                },
                                CustomAccessibilityAction(moveDownLabel) {
                                    onMoveSignature(SignatureNudgeDirection.Down); true
                                },
                                CustomAccessibilityAction(moveLeftLabel) {
                                    onMoveSignature(SignatureNudgeDirection.Left); true
                                },
                                CustomAccessibilityAction(moveRightLabel) {
                                    onMoveSignature(SignatureNudgeDirection.Right); true
                                },
                                CustomAccessibilityAction(growLabel) {
                                    onResizeSignature(SignatureScalePolicy.RESIZE_STEP_PERCENT); true
                                },
                                CustomAccessibilityAction(shrinkLabel) {
                                    onResizeSignature(-SignatureScalePolicy.RESIZE_STEP_PERCENT); true
                                }
                            )
                        }
                        .pointerInput(pageWidthPx, pageHeightPx, signatureAspectRatio) {
                            detectTransformGestures(
                                panZoomLock = true
                            ) { _, pan, zoom, _ ->
                                val basePlacement = currentPlacement
                                val oldWidth = pageWidthPx * basePlacement.widthPercent
                                val oldHeight = oldWidth / signatureAspectRatio
                                val newWidthPercent = SignatureScalePolicy.scaleWidth(
                                    widthPercent = basePlacement.widthPercent,
                                    zoomChange = zoom
                                )
                                val newWidth = pageWidthPx * newWidthPercent
                                val newHeight = newWidth / signatureAspectRatio
                                val newX = (
                                    pageWidthPx * basePlacement.xPercent +
                                        pan.x -
                                        (newWidth - oldWidth) / 2f
                                    ).coerceIn(0f, (pageWidthPx - newWidth).coerceAtLeast(0f))
                                val newY = (
                                    pageHeightPx * basePlacement.yPercent +
                                        pan.y -
                                        (newHeight - oldHeight) / 2f
                                    ).coerceIn(0f, (pageHeightPx - newHeight).coerceAtLeast(0f))
                                onPlacementChange(
                                    basePlacement.copy(
                                        xPercent = newX / pageWidthPx,
                                        yPercent = newY / pageHeightPx,
                                        widthPercent = newWidthPercent
                                    )
                                )
                            }
                        },
                    contentAlignment = Alignment.TopStart
                ) {
                    Image(
                        bitmap = signatureBitmap.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.size(
                            with(density) { signatureWidth.toDp() },
                            with(density) { signatureHeight.toDp() }
                        )
                    )
                    SignatureEditCorners(
                        modifier = Modifier.size(
                            with(density) { signatureWidth.toDp() },
                            with(density) { signatureHeight.toDp() }
                        ),
                        onCornerDrag = { corner, dragAmount ->
                            val basePlacement = currentPlacement
                            val oldWidth = pageWidthPx * basePlacement.widthPercent
                            val oldHeight = oldWidth / signatureAspectRatio
                            val horizontalDelta = dragAmount.x * corner.horizontalDirection
                            val verticalDelta = dragAmount.y * corner.verticalDirection * signatureAspectRatio
                            val sizeDelta = if (abs(horizontalDelta) >= abs(verticalDelta)) {
                                horizontalDelta
                            } else {
                                verticalDelta
                            }
                            val newWidthPercent = SignatureScalePolicy.clampWidth(
                                (oldWidth + sizeDelta) / pageWidthPx
                            )
                            val newWidth = pageWidthPx * newWidthPercent
                            val newHeight = newWidth / signatureAspectRatio
                            val oldX = pageWidthPx * basePlacement.xPercent
                            val oldY = pageHeightPx * basePlacement.yPercent
                            val newX = if (corner.anchorsRight) {
                                oldX + oldWidth - newWidth
                            } else {
                                oldX
                            }.coerceIn(0f, (pageWidthPx - newWidth).coerceAtLeast(0f))
                            val newY = if (corner.anchorsBottom) {
                                oldY + oldHeight - newHeight
                            } else {
                                oldY
                            }.coerceIn(0f, (pageHeightPx - newHeight).coerceAtLeast(0f))
                            onPlacementChange(
                                basePlacement.copy(
                                    xPercent = newX / pageWidthPx,
                                    yPercent = newY / pageHeightPx,
                                    widthPercent = newWidthPercent
                                )
                            )
                        }
                    )
                }
            }
        }
    }
}

/**
 * Interactive signature layer for **in-place signing**, built to drop into the
 * shared PDF viewer's `pageOverlay` slot. It fills the page cell and treats that
 * rect as the page coordinate space (percent placement), so the same viewer that
 * renders the document also hosts the signature — no second pager, no re-render,
 * no layout jump. Renders **only** the signature (the viewer owns the page bitmap
 * and its border). Drag to move, pinch or corner handles to resize; TalkBack and
 * the tethered nudge cluster cover the WCAG 2.2 SC 2.5.7 non-drag alternative.
 */
@Composable
internal fun SignatureOverlay(
    signatureBitmap: Bitmap,
    placement: SignaturePlacement,
    pageIndex: Int,
    onPlacementChange: (SignaturePlacement) -> Unit,
    onMoveSignature: (SignatureNudgeDirection) -> Unit,
    onResizeSignature: (Float) -> Unit,
    onPageAspectRatio: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopStart
    ) {
        val density = LocalDensity.current
        val pageWidthPx = with(density) { maxWidth.toPx() }
        val pageHeightPx = with(density) { maxHeight.toPx() }
        if (pageWidthPx <= 0f || pageHeightPx <= 0f) return@BoxWithConstraints

        // The displayed page cell is the placement's reference frame; report its
        // aspect so the nudge policy can clamp the signature vertically.
        LaunchedEffect(pageWidthPx, pageHeightPx) {
            onPageAspectRatio(pageWidthPx / pageHeightPx)
        }

        val currentPlacement by rememberUpdatedState(placement)
        val signatureWidth = pageWidthPx * placement.widthPercent
        val signatureHeight = signatureWidth / signatureBitmap.width * signatureBitmap.height
        val x = (pageWidthPx * placement.xPercent).toInt()
        val y = (pageHeightPx * placement.yPercent).toInt()
        val signatureAspectRatio = signatureBitmap.width.toFloat() / signatureBitmap.height.toFloat()

        val overlayStateDescription = stringResource(
            R.string.signature_overlay_state,
            pageIndex + 1,
            (placement.xPercent * 100).roundToInt(),
            (placement.yPercent * 100).roundToInt()
        )
        val moveUpLabel = stringResource(R.string.signature_nudge_up)
        val moveDownLabel = stringResource(R.string.signature_nudge_down)
        val moveLeftLabel = stringResource(R.string.signature_nudge_left)
        val moveRightLabel = stringResource(R.string.signature_nudge_right)
        val growLabel = stringResource(R.string.signature_grow)
        val shrinkLabel = stringResource(R.string.signature_shrink)

        Box(
            modifier = Modifier
                .offset { IntOffset(x, y) }
                .semantics(mergeDescendants = true) {
                    contentDescription = overlayStateDescription
                    customActions = listOf(
                        CustomAccessibilityAction(moveUpLabel) {
                            onMoveSignature(SignatureNudgeDirection.Up); true
                        },
                        CustomAccessibilityAction(moveDownLabel) {
                            onMoveSignature(SignatureNudgeDirection.Down); true
                        },
                        CustomAccessibilityAction(moveLeftLabel) {
                            onMoveSignature(SignatureNudgeDirection.Left); true
                        },
                        CustomAccessibilityAction(moveRightLabel) {
                            onMoveSignature(SignatureNudgeDirection.Right); true
                        },
                        CustomAccessibilityAction(growLabel) {
                            onResizeSignature(SignatureScalePolicy.RESIZE_STEP_PERCENT); true
                        },
                        CustomAccessibilityAction(shrinkLabel) {
                            onResizeSignature(-SignatureScalePolicy.RESIZE_STEP_PERCENT); true
                        }
                    )
                }
                .pointerInput(pageWidthPx, pageHeightPx, signatureAspectRatio) {
                    detectTransformGestures(panZoomLock = true) { _, pan, zoom, _ ->
                        val basePlacement = currentPlacement
                        val oldWidth = pageWidthPx * basePlacement.widthPercent
                        val oldHeight = oldWidth / signatureAspectRatio
                        val newWidthPercent = SignatureScalePolicy.scaleWidth(
                            widthPercent = basePlacement.widthPercent,
                            zoomChange = zoom
                        )
                        val newWidth = pageWidthPx * newWidthPercent
                        val newHeight = newWidth / signatureAspectRatio
                        val newX = (
                            pageWidthPx * basePlacement.xPercent +
                                pan.x -
                                (newWidth - oldWidth) / 2f
                            ).coerceIn(0f, (pageWidthPx - newWidth).coerceAtLeast(0f))
                        val newY = (
                            pageHeightPx * basePlacement.yPercent +
                                pan.y -
                                (newHeight - oldHeight) / 2f
                            ).coerceIn(0f, (pageHeightPx - newHeight).coerceAtLeast(0f))
                        onPlacementChange(
                            basePlacement.copy(
                                xPercent = newX / pageWidthPx,
                                yPercent = newY / pageHeightPx,
                                widthPercent = newWidthPercent
                            )
                        )
                    }
                },
            contentAlignment = Alignment.TopStart
        ) {
            Image(
                bitmap = signatureBitmap.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.size(
                    with(density) { signatureWidth.toDp() },
                    with(density) { signatureHeight.toDp() }
                )
            )
            SignatureEditCorners(
                modifier = Modifier.size(
                    with(density) { signatureWidth.toDp() },
                    with(density) { signatureHeight.toDp() }
                ),
                onCornerDrag = { corner, dragAmount ->
                    val basePlacement = currentPlacement
                    val oldWidth = pageWidthPx * basePlacement.widthPercent
                    val oldHeight = oldWidth / signatureAspectRatio
                    val horizontalDelta = dragAmount.x * corner.horizontalDirection
                    val verticalDelta = dragAmount.y * corner.verticalDirection * signatureAspectRatio
                    val sizeDelta = if (abs(horizontalDelta) >= abs(verticalDelta)) {
                        horizontalDelta
                    } else {
                        verticalDelta
                    }
                    val newWidthPercent = SignatureScalePolicy.clampWidth(
                        (oldWidth + sizeDelta) / pageWidthPx
                    )
                    val newWidth = pageWidthPx * newWidthPercent
                    val newHeight = newWidth / signatureAspectRatio
                    val oldX = pageWidthPx * basePlacement.xPercent
                    val oldY = pageHeightPx * basePlacement.yPercent
                    val newX = if (corner.anchorsRight) {
                        oldX + oldWidth - newWidth
                    } else {
                        oldX
                    }.coerceIn(0f, (pageWidthPx - newWidth).coerceAtLeast(0f))
                    val newY = if (corner.anchorsBottom) {
                        oldY + oldHeight - newHeight
                    } else {
                        oldY
                    }.coerceIn(0f, (pageHeightPx - newHeight).coerceAtLeast(0f))
                    onPlacementChange(
                        basePlacement.copy(
                            xPercent = newX / pageWidthPx,
                            yPercent = newY / pageHeightPx,
                            widthPercent = newWidthPercent
                        )
                    )
                }
            )
        }

        // The handle bar hangs off the top-right corner of the selection frame, so it
        // reads as part of the selected object rather than as chrome floating over the
        // document. No flip-above/below: the only correction left is keeping it inside
        // the page cell, which matters at the top and left edges.
        var handleSize by remember { mutableStateOf(IntSize.Zero) }
        val gapPx = with(density) { BeamUi.space8.toPx() }
        val handleW = handleSize.width.toFloat()
        val handleH = handleSize.height.toFloat()
        val handleX = (x + signatureWidth - handleW)
            .coerceIn(0f, (pageWidthPx - handleW).coerceAtLeast(0f))
        val handleY = (y - gapPx - handleH)
            .coerceIn(0f, (pageHeightPx - handleH).coerceAtLeast(0f))
        Box(
            modifier = Modifier
                .offset { IntOffset(handleX.roundToInt(), handleY.roundToInt()) }
                .onSizeChanged { handleSize = it }
        ) {
            SignatureHandleBar(onResize = onResizeSignature)
        }
    }
}

@Composable
private fun SignatureEditCorners(
    modifier: Modifier = Modifier,
    onCornerDrag: (SignatureEditCorner, Offset) -> Unit
) {
    val color = MaterialTheme.colorScheme.primary
    val knobFill = MaterialTheme.colorScheme.primary
    val knobInner = MaterialTheme.colorScheme.onPrimary
    Box(modifier = modifier) {
        // A full selection frame (like a familiar image/text box) with a prominent
        // grab knob at the bottom-right for resizing, and subtle dots at the other
        // corners. Reads clearly as "selected, drag the corner to resize".
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 1.5.dp.toPx()
            drawRect(
                color = color.copy(alpha = 0.9f),
                topLeft = Offset.Zero,
                size = size,
                style = Stroke(width = strokeWidth)
            )
            val subtleR = 3.dp.toPx()
            drawCircle(color.copy(alpha = 0.9f), subtleR, Offset(0f, 0f))
            drawCircle(color.copy(alpha = 0.9f), subtleR, Offset(size.width, 0f))
            drawCircle(color.copy(alpha = 0.9f), subtleR, Offset(0f, size.height))
            // Prominent resize knob (bottom-right).
            val knobR = 7.dp.toPx()
            drawCircle(knobInner, knobR + strokeWidth, Offset(size.width, size.height))
            drawCircle(knobFill, knobR, Offset(size.width, size.height))
        }

        SignatureEditCorner.values().forEach { corner ->
            Box(
                modifier = Modifier
                    .align(corner.alignment)
                    .size(BeamUi.minTouchTarget)
                    .pointerInput(corner) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            onCornerDrag(corner, dragAmount)
                        }
                    }
            )
        }
    }
}

private enum class SignatureEditCorner(
    val alignment: Alignment,
    val horizontalDirection: Float,
    val verticalDirection: Float,
    val anchorsRight: Boolean,
    val anchorsBottom: Boolean
) {
    TopStart(
        alignment = Alignment.TopStart,
        horizontalDirection = -1f,
        verticalDirection = -1f,
        anchorsRight = true,
        anchorsBottom = true
    ),
    TopEnd(
        alignment = Alignment.TopEnd,
        horizontalDirection = 1f,
        verticalDirection = -1f,
        anchorsRight = false,
        anchorsBottom = true
    ),
    BottomStart(
        alignment = Alignment.BottomStart,
        horizontalDirection = -1f,
        verticalDirection = 1f,
        anchorsRight = true,
        anchorsBottom = false
    ),
    BottomEnd(
        alignment = Alignment.BottomEnd,
        horizontalDirection = 1f,
        verticalDirection = 1f,
        anchorsRight = false,
        anchorsBottom = false
    )
}
