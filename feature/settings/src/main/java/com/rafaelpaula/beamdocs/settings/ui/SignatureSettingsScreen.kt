package com.rafaelpaula.beamdocs.settings.ui

import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreSelectedRef
import com.rafaelpaula.beamdocs.core.preferences.BackupFolderAccessState
import com.rafaelpaula.beamdocs.core.preferences.BackupLastOutcomeState
import com.rafaelpaula.beamdocs.core.preferences.BackupSettings
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.theme.BackgroundDark
import com.rafaelpaula.beamdocs.core.ui.theme.BackgroundLight
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.SurfaceAltDark
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerClient
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerOptionsFactory
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerResult
import com.rafaelpaula.beamdocs.settings.ui.components.DeleteSignatureConfirmationDialog
import com.rafaelpaula.beamdocs.settings.ui.components.MySignatureSection
import com.rafaelpaula.beamdocs.settings.ui.components.SignatureSourceSelectionSheet
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignatureSettingsScreen(
    savedSignature: SignatureItem?,
    signatureBitmap: android.graphics.Bitmap?,
    isImportingSignature: Boolean,
    snackbarHostState: SnackbarHostState,
    onDeleteSignature: () -> Unit,
    onSignatureFromImage: (OperationalUri) -> Unit,
    onSignatureFromPdf: (OperationalUri) -> Unit,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val palette = settingsPalette()
    var showSignatureSourceSheet by remember { mutableStateOf(false) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    val scannerClient = remember { ScannerClient(ScannerOptionsFactory()) }
    val scanLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        when (val scanResult = scannerClient.parseResult(result.resultCode, result.data)) {
            is ScannerResult.PdfReady -> onSignatureFromPdf(scanResult.uri)
            else -> Unit
        }
        showSignatureSourceSheet = false
    }
    val imageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onSignatureFromImage(OperationalUri.from(uri))
        showSignatureSourceSheet = false
    }
    val requestSignatureSource = { showSignatureSourceSheet = true }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_my_signature)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(BeamIcons.Back, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->
        BeamAdaptiveContent(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) { metrics ->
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
                    SettingsSectionCard(title = stringResource(R.string.settings_signature_section_title)) {
                        MySignatureSection(
                            savedSignature = savedSignature,
                            signatureBitmap = signatureBitmap,
                            onAddClick = requestSignatureSource,
                            onReplaceClick = requestSignatureSource,
                            onDeleteClick = { showDeleteConfirmation = true }
                        )
                    }
                }
                item {
                    SignatureTrustCard()
                }
            }
        }

        if (showSignatureSourceSheet) {
            SignatureSourceSelectionSheet(
                onScan = {
                    val activity = context as? Activity ?: return@SignatureSourceSelectionSheet
                    scannerClient.startScan(
                        activity = activity,
                        pageLimit = 1,
                        onLaunchRequest = scanLauncher::launch,
                        onFailure = { _, _ -> }
                    )
                },
                onPick = { imageLauncher.launch("image/*") },
                onDismiss = { showSignatureSourceSheet = false }
            )
        }

        if (showDeleteConfirmation) {
            DeleteSignatureConfirmationDialog(
                onConfirm = onDeleteSignature,
                onDismiss = { showDeleteConfirmation = false }
            )
        }

        if (isImportingSignature) {
            // Dim scrim + spinner while a picked photo/scan is processed into the saved
            // signature, so the screen reads as busy rather than frozen. Swallows taps.
            val importInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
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
    }
}
@Composable
private fun SignatureTrustCard() {
    val palette = settingsPalette()
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(BeamRadius.lg),
        color = palette.surface,
        border = BorderStroke(BeamUi.borderThin, palette.borderSoft)
    ) {
        Row(
            modifier = Modifier.padding(BeamUi.space16),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            Icon(
                imageVector = BeamIcons.Lock,
                contentDescription = null,
                tint = palette.primary,
                modifier = Modifier.size(BeamUi.iconMd)
            )
            Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space4)) {
                Text(
                    text = stringResource(R.string.settings_signature_private_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.text,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.signature_local_private_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSub,
                    maxLines = 4,
                    overflow = TextOverflow.Clip
                )
            }
        }
    }
}
