package com.rafaelpaula.beamdocs.signatures.ui

import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.policy.SignatureNudgeDirection
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import kotlinx.coroutines.flow.Flow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SignContent(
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
    onSave: () -> Unit,
    onSetPromoteOnSave: (Boolean) -> Unit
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
                    // non-drag alternative for *moving*), keeping the docked footer a fixed
                    // height so the document height matches the detail preview. Resizing is
                    // deliberately absent here: its non-drag alternative is tethered to the
                    // selection frame, so this pill stays four targets narrow and covers
                    // less of the page the user is aiming at.
                    if (hasSignature) {
                        SignaturePreciseBar(
                            onMove = onMoveSignature,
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
                    if (state.canPromoteSignature) {
                        SignaturePromoteToggle(
                            checked = state.promoteSignatureOnSave,
                            onCheckedChange = onSetPromoteOnSave,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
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
