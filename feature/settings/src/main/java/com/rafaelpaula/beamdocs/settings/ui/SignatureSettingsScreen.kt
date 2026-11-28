package com.rafaelpaula.beamdocs.settings.ui

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.components.BeamSnackbarHost
import com.rafaelpaula.beamdocs.core.ui.components.BeamSubpageTopBar
import com.rafaelpaula.beamdocs.core.ui.components.rememberReplacingSnackbarMessage
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.launch.launchOrNoHandler
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerClient
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerOptionsFactory
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerOutput
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerResult
import com.rafaelpaula.beamdocs.settings.ui.components.DeleteSignatureConfirmationDialog
import com.rafaelpaula.beamdocs.settings.ui.components.MySignatureSection
import com.rafaelpaula.beamdocs.settings.ui.components.SignatureSourceSelectionSheet
import com.rafaelpaula.beamdocs.signatures.domain.model.DrawnSignature
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem

/**
 * Shows the signature drawing surface. `:app` supplies it from `:feature:signatures`, which Settings
 * does not depend on; it calls `onConfirm` only for a drawing the user confirmed.
 */
typealias SignatureDrawingSurface = @Composable (onDismiss: () -> Unit, onConfirm: (DrawnSignature) -> Unit) -> Unit

/** Where a new saved signature can come from: a picked photo, a one-page scan or a drawing. */
class SignatureSources(
    val onImage: (OperationalUri) -> Unit,
    val onPdf: (ScannerOutput) -> Unit,
    val onDrawn: (DrawnSignature) -> Unit,
    val drawingSurface: SignatureDrawingSurface
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignatureSettingsScreen(
    savedSignature: SignatureItem?,
    signatureBitmap: android.graphics.Bitmap?,
    isImportingSignature: Boolean,
    snackbarHostState: SnackbarHostState,
    sources: SignatureSources,
    onDeleteSignature: () -> Unit,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    var showSignatureSourceSheet by remember { mutableStateOf(false) }
    var showDrawingSurface by remember { mutableStateOf(false) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    val scannerClient = remember { ScannerClient(ScannerOptionsFactory()) }
    val scanLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        when (val scanResult = scannerClient.parseResult(result.resultCode, result.data)) {
            is ScannerResult.PdfReady -> sources.onPdf(scanResult.output)
            else -> Unit
        }
        showSignatureSourceSheet = false
    }
    val imageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) sources.onImage(OperationalUri.from(uri))
        showSignatureSourceSheet = false
    }
    val showNoPickerMessage = rememberReplacingSnackbarMessage(snackbarHostState)
    val noPickerMessage = stringResource(R.string.error_signature_photo_no_picker)
    val requestSignatureSource = { showSignatureSourceSheet = true }

    Scaffold(
        snackbarHost = { BeamSnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            BeamSubpageTopBar(
                title = stringResource(R.string.settings_my_signature),
                onNavigateBack = onNavigateBack
            )
        }
    ) { padding ->
        SignatureSettingsContent(
            savedSignature = savedSignature,
            signatureBitmap = signatureBitmap,
            onAddOrReplace = requestSignatureSource,
            onDelete = { showDeleteConfirmation = true },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        )

        if (showSignatureSourceSheet) {
            SignatureSourceSelectionSheet(
                isReplacing = savedSignature != null,
                onDraw = {
                    showSignatureSourceSheet = false
                    showDrawingSurface = true
                },
                onScan = {
                    val activity = context as? Activity ?: return@SignatureSourceSelectionSheet
                    scannerClient.startScan(
                        activity = activity,
                        pageLimit = 1,
                        onLaunchRequest = scanLauncher::launch,
                        onFailure = { _, _ -> }
                    )
                },
                onPick = {
                    launchOrNoHandler(launch = { imageLauncher.launch("image/*") }) {
                        showSignatureSourceSheet = false // the modal sheet would hide the message
                        showNoPickerMessage(noPickerMessage)
                    }
                },
                onDismiss = { showSignatureSourceSheet = false }
            )
        }

        if (showDrawingSurface) {
            // Nothing is stored until the drawing is confirmed, so closing it keeps the current signature.
            sources.drawingSurface(
                { showDrawingSurface = false },
                { drawn ->
                    showDrawingSurface = false
                    sources.onDrawn(drawn)
                }
            )
        }

        if (showDeleteConfirmation) {
            DeleteSignatureConfirmationDialog(
                onConfirm = onDeleteSignature,
                onDismiss = { showDeleteConfirmation = false }
            )
        }

        if (isImportingSignature) {
            SignatureImportBusyOverlay(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            )
        }
    }
}

/** The saved signature card plus the "stays on this device" note. */
@Composable
private fun SignatureSettingsContent(
    savedSignature: SignatureItem?,
    signatureBitmap: android.graphics.Bitmap?,
    onAddOrReplace: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    BeamAdaptiveContent(modifier = modifier) { metrics ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(
                start = metrics.screenPaddingHorizontal,
                end = metrics.screenPaddingHorizontal,
                top = BeamUi.space16,
                bottom = metrics.adaptivePolicy.bottomBarContentPadding
            ),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space20)
        ) {
            item {
                SettingsSectionCard {
                    MySignatureSection(
                        savedSignature = savedSignature,
                        signatureBitmap = signatureBitmap,
                        onAddClick = onAddOrReplace,
                        onReplaceClick = onAddOrReplace,
                        onDeleteClick = onDelete
                    )
                }
            }
            item {
                SettingsSectionCard {
                    GroupedSettingsRow(
                        icon = BeamIcons.Lock,
                        title = stringResource(R.string.settings_signature_private_title),
                        subtitle = stringResource(R.string.signature_local_private_note),
                        forceExpandedText = true,
                        last = true
                    )
                }
            }
        }
    }
}

/**
 * Dim scrim + spinner while a picked photo/scan is processed into the saved
 * signature, so the screen reads as busy rather than frozen. Swallows taps.
 */
@Composable
private fun SignatureImportBusyOverlay(modifier: Modifier = Modifier) {
    val importInteraction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.72f))
            .clickable(interactionSource = importInteraction, indication = null) {},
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
                color = MaterialTheme.colorScheme.onBackground
            )
        }
    }
}
