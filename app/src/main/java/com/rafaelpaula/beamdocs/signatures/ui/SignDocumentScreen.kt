package com.rafaelpaula.beamdocs.signatures.ui

import android.app.Activity
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.R
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerClient
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent

@Composable
fun SignDocumentRoute(
    documentId: Long,
    onNavigateBack: () -> Unit,
    onNavigateToSignedDocument: (Long) -> Unit,
    viewModel: SignDocumentViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scannerClient = remember { ScannerClient() }

    val scanLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        scannerClient.parseResult(result.resultCode, result.data)
            .onSuccess { viewModel.saveSignatureFromPdf(it.pdfUri) }
            .onFailure { }
    }

    val imageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) viewModel.saveSignatureFromImage(uri)
    }

    LaunchedEffect(documentId) {
        viewModel.load(documentId)
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                SignDocumentEvent.NavigateBack -> onNavigateBack()
                is SignDocumentEvent.NavigateToSignedDocument -> onNavigateToSignedDocument(event.documentId)
                is SignDocumentEvent.ShowError -> snackbarHostState.showSnackbar(event.message)
                is SignDocumentEvent.ShowSuccess -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    SignDocumentScreen(
        state = state,
        snackbarHostState = snackbarHostState,
        onBack = viewModel::back,
        onUseSavedSignature = viewModel::useSavedSignature,
        onScanSignature = {
            val activity = context as? Activity ?: return@SignDocumentScreen
            scannerClient.startScan(
                activity = activity,
                launcher = scanLauncher,
                pageLimit = 1,
                onFailure = { }
            )
        },
        onPickSignature = { imageLauncher.launch("image/*") },
        onPlacementChange = viewModel::updatePlacement,
        onCancel = viewModel::back,
        onSave = viewModel::saveSignedCopy
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SignDocumentScreen(
    state: SignDocumentUiState,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onUseSavedSignature: () -> Unit,
    onScanSignature: () -> Unit,
    onPickSignature: () -> Unit,
    onPlacementChange: (SignaturePlacement) -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.sign_document_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back_button))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        when {
            state.isLoading -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }

            state.errorMessage != null -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(state.errorMessage, textAlign = TextAlign.Center)
            }

            else -> SignContent(
                state = state,
                modifier = Modifier.padding(padding),
                onUseSavedSignature = onUseSavedSignature,
                onScanSignature = onScanSignature,
                onPickSignature = onPickSignature,
                onPlacementChange = onPlacementChange,
                onCancel = onCancel,
                onSave = onSave
            )
        }
    }
}

@Composable
private fun SignContent(
    state: SignDocumentUiState,
    modifier: Modifier,
    onUseSavedSignature: () -> Unit,
    onScanSignature: () -> Unit,
    onPickSignature: () -> Unit,
    onPlacementChange: (SignaturePlacement) -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit
) {
    BeamAdaptiveContent { metrics ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = metrics.screenPaddingHorizontal, vertical = BeamUi.space16),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
        SignatureSourcePanel(
            hasSignature = state.signaturePreview != null,
            hasSavedSignature = state.hasSavedSignature,
            foundField = state.foundSignatureField,
            onUseSavedSignature = onUseSavedSignature,
            onScanSignature = onScanSignature,
            onPickSignature = onPickSignature
        )

        DocumentPreview(
            pageBitmap = state.pagePreview,
            signatureBitmap = state.signaturePreview,
            placement = state.placement,
            onPlacementChange = onPlacementChange,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.signature_size),
                style = MaterialTheme.typography.labelLarge
            )
            Slider(
                value = state.placement.widthPercent,
                onValueChange = {
                    onPlacementChange(
                        state.placement.copy(widthPercent = it.coerceIn(0.18f, 0.62f))
                    )
                },
                valueRange = 0.18f..0.62f,
                enabled = state.signaturePreview != null && !state.isSaving
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.signing_trust_original_stays),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onCancel,
                enabled = !state.isSaving,
                modifier = Modifier
                    .weight(0.9f)
                    .heightIn(min = BeamUi.minTouchTarget),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(stringResource(R.string.cancel))
            }
            Button(
                onClick = onSave,
                enabled = state.signaturePreview != null && !state.isSaving,
                modifier = Modifier
                    .weight(1.6f)
                    .heightIn(min = BeamUi.minTouchTarget),
                shape = RoundedCornerShape(12.dp)
            ) {
                if (state.isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.save_signed_copy))
            }
        }
    }
    } // close BeamAdaptiveContent
}

@Composable
private fun SignatureSourcePanel(
    hasSignature: Boolean,
    hasSavedSignature: Boolean,
    foundField: Boolean,
    onUseSavedSignature: () -> Unit,
    onScanSignature: () -> Unit,
    onPickSignature: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.WorkspacePremium,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(8.dp))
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
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (hasSavedSignature) {
                    OutlinedButton(
                        onClick = onUseSavedSignature,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = BeamUi.minTouchTarget),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.use_saved_signature),
                            maxLines = 1
                        )
                    }
                }
                Button(
                    onClick = onScanSignature,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = BeamUi.minTouchTarget),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = ButtonDefaults.ButtonWithIconContentPadding
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (hasSignature) {
                            stringResource(R.string.change_signature_scan)
                        } else {
                            stringResource(R.string.scan_signature)
                        },
                        maxLines = 1
                    )
                }
                OutlinedButton(
                    onClick = onPickSignature,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = BeamUi.minTouchTarget),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (hasSignature) {
                            stringResource(R.string.change_signature_photo)
                        } else {
                            stringResource(R.string.pick_signature)
                        },
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun DocumentPreview(
    pageBitmap: Bitmap?,
    signatureBitmap: Bitmap?,
    placement: SignaturePlacement,
    onPlacementChange: (SignaturePlacement) -> Unit,
    modifier: Modifier = Modifier
) {
    if (pageBitmap == null) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val aspectRatio = pageBitmap.width.toFloat() / pageBitmap.height.toFloat()
    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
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

        Box(
            modifier = Modifier
                .size(pageWidthDp, pageHeightDp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.TopStart
        ) {
            Image(
                bitmap = pageBitmap.asImageBitmap(),
                contentDescription = stringResource(R.string.cd_document_thumbnail),
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize()
            )

            if (signatureBitmap != null) {
                val currentPlacement by rememberUpdatedState(placement)
                val signatureWidth = pageWidthPx * placement.widthPercent
                val signatureHeight = signatureWidth / signatureBitmap.width * signatureBitmap.height
                val x = (pageWidthPx * placement.xPercent).toInt()
                val y = (pageHeightPx * placement.yPercent).toInt()

                Box(
                    modifier = Modifier
                        .offset { IntOffset(x, y) }
                        .sizeIn(minWidth = BeamUi.minTouchTarget, minHeight = BeamUi.minTouchTarget)
                        .pointerInput(pageWidthPx, pageHeightPx, signatureWidth, signatureHeight) {
                            var startPlacement = currentPlacement
                            var dragOffset = Offset.Zero
                            detectDragGestures(
                                onDragStart = {
                                    startPlacement = currentPlacement
                                    dragOffset = Offset.Zero
                                }
                            ) { change, dragAmount ->
                                change.consume()
                                dragOffset += dragAmount
                                val newX = (pageWidthPx * startPlacement.xPercent + dragOffset.x)
                                    .coerceIn(0f, pageWidthPx - signatureWidth)
                                val newY = (pageHeightPx * startPlacement.yPercent + dragOffset.y)
                                    .coerceIn(0f, pageHeightPx - signatureHeight)
                                onPlacementChange(
                                    startPlacement.copy(
                                        xPercent = newX / pageWidthPx,
                                        yPercent = newY / pageHeightPx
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
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun SignatureEditCorners(modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary.copy(alpha = 0.88f)
    Canvas(modifier = modifier) {
        val strokeWidth = 2.dp.toPx()
        val cornerLength = minOf(size.width, size.height) * 0.22f
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round)

        drawLine(color, Offset.Zero, Offset(cornerLength, 0f), strokeWidth, StrokeCap.Round)
        drawLine(color, Offset.Zero, Offset(0f, cornerLength), strokeWidth, StrokeCap.Round)

        drawLine(color, Offset(size.width, 0f), Offset(size.width - cornerLength, 0f), strokeWidth, StrokeCap.Round)
        drawLine(color, Offset(size.width, 0f), Offset(size.width, cornerLength), strokeWidth, StrokeCap.Round)

        drawLine(color, Offset(0f, size.height), Offset(cornerLength, size.height), strokeWidth, StrokeCap.Round)
        drawLine(color, Offset(0f, size.height), Offset(0f, size.height - cornerLength), strokeWidth, StrokeCap.Round)

        drawLine(color, Offset(size.width, size.height), Offset(size.width - cornerLength, size.height), strokeWidth, StrokeCap.Round)
        drawLine(color, Offset(size.width, size.height), Offset(size.width, size.height - cornerLength), strokeWidth, StrokeCap.Round)
    }
}
