package com.rafaelpaula.beamdocs.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R as CoreUiR
import com.rafaelpaula.beamdocs.core.ui.components.BeamDropdownMenu
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateAlpha
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.rememberBeamReducedMotionEnabled

/**
 * Scan floating above the right side of the tabs, the shell Scaffold's floating action. Lists may
 * scroll under it and end with [BeamUi.topLevelBottomShellListPadding], which lets their last item
 * clear it. It is only composed while [visible], so a hidden Scan takes no touch, focus or
 * accessibility; the import menu closes whenever Scan hides, is disabled or [importMenuDismissKey]
 * changes. Its measured height goes to [snackbarAnchor] so messages sit above it.
 */
@Composable
internal fun ShellScanFloatingAction(
    visible: Boolean,
    enabled: Boolean,
    actions: BottomNavActions,
    importMenuDismissKey: Any? = Unit,
    snackbarAnchor: BottomShellSnackbarAnchor? = null,
    modifier: Modifier = Modifier
) {
    var importMenuExpanded by remember { mutableStateOf(false) }
    LaunchedEffect(visible, enabled) {
        if (!visible || !enabled) importMenuExpanded = false
    }
    LaunchedEffect(importMenuDismissKey) {
        if (importMenuExpanded) importMenuExpanded = false
    }
    val reducedMotion = rememberBeamReducedMotionEnabled()
    AnimatedVisibility(
        visible = visible,
        enter = if (reducedMotion) EnterTransition.None else fadeIn(),
        exit = if (reducedMotion) ExitTransition.None else fadeOut(),
        modifier = modifier
    ) {
        if (snackbarAnchor != null) {
            DisposableEffect(snackbarAnchor) { onDispose { snackbarAnchor.scanActionPx = 0 } }
        }
        BeamDocsCenterScanAction(
            onClick = {
                importMenuExpanded = false
                actions.onScanClick()
            },
            onImportMenuRequest = {
                if (enabled) importMenuExpanded = !importMenuExpanded
            },
            importMenuExpanded = importMenuExpanded,
            onImportMenuDismiss = { importMenuExpanded = false },
            onImportPdfClick = {
                importMenuExpanded = false
                actions.onImportPdfClick()
            },
            // A fading Scan is already on its way out and must not start a scan.
            enabled = enabled && visible,
            visuals = bottomNavVisuals(palette = BeamColors.current),
            modifier = Modifier
                .heightIn(min = BeamUi.bottomNavScanActionHeight)
                .onSizeChanged { snackbarAnchor?.scanActionPx = it.height }
        )
    }
}

/**
 * Scan, the shell's one primary action: tap scans, long-press or the accessibility action opens the
 * Import PDF menu anchored to it. It is a `Role.Button` floating above the tabs, never a tab.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun BeamDocsCenterScanAction(
    onClick: () -> Unit,
    onImportMenuRequest: () -> Unit,
    importMenuExpanded: Boolean,
    onImportMenuDismiss: () -> Unit,
    onImportPdfClick: () -> Unit,
    enabled: Boolean,
    visuals: BottomNavVisuals,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val haptic = LocalHapticFeedback.current
    val scanDocumentLabel = stringResource(CoreUiR.string.cd_scan_fab)
    val scanActionLabel = stringResource(CoreUiR.string.scan_action)
    val importPdfLabel = stringResource(CoreUiR.string.import_pdf)
    val importItemFocusRequester = remember { FocusRequester() }
    LaunchedEffect(importMenuExpanded) {
        if (importMenuExpanded) {
            withFrameNanos { }
            importItemFocusRequester.requestFocus()
        }
    }
    val contentAlpha = if (enabled) 1f else BeamStateAlpha.DisabledContent
    val containerAlpha = if (enabled) 1f else BeamStateAlpha.DisabledContainer
    // Extended-FAB geometry: the rounder corner matches the cards, and the
    // light lift keeps the action from reading as a flat block pasted onto the
    // shell surface. A disabled action stays flat.
    val scanShape = RoundedCornerShape(BeamRadius.lg)
    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .heightIn(min = BeamUi.bottomNavScanActionHeight)
                .shadow(
                    elevation = if (enabled) BeamUi.fabElevation else BeamElevation.none,
                    shape = scanShape,
                    clip = false
                )
                .clip(scanShape)
                .combinedClickable(
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick,
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onImportMenuRequest()
                    }
                )
                .semantics(mergeDescendants = true) {
                    role = Role.Button
                    contentDescription = scanDocumentLabel
                    if (enabled) {
                        customActions = listOf(
                            CustomAccessibilityAction(importPdfLabel) {
                                onImportMenuRequest()
                                true
                            }
                        )
                    }
                }
                .background(visuals.scanContainerColor.copy(alpha = containerAlpha))
                .border(
                    BorderStroke(
                        BeamUi.borderHairline,
                        palette.bottomNavBorder.copy(alpha = if (palette.isDark) 0.46f else 0.30f)
                    ),
                    scanShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier.padding(horizontal = BeamUi.space12),
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = BeamIcons.Scan,
                    contentDescription = null,
                    tint = palette.bottomNavScanContent.copy(alpha = contentAlpha),
                    modifier = Modifier.size(BeamUi.bottomNavScanIconSize)
                )
                Text(
                    text = scanActionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.bottomNavScanContent.copy(alpha = contentAlpha)
                )
            }
        }
        BeamDropdownMenu(
            expanded = importMenuExpanded && enabled,
            onDismissRequest = onImportMenuDismiss,
            modifier = Modifier.widthIn(min = 196.dp)
        ) {
            DropdownMenuItem(
                text = { Text(text = importPdfLabel) },
                leadingIcon = {
                    Icon(
                        imageVector = BeamIcons.PdfDocument,
                        contentDescription = null,
                        tint = palette.iconPrimary
                    )
                },
                onClick = onImportPdfClick,
                enabled = enabled,
                modifier = Modifier
                    .heightIn(min = BeamUi.minTouchTarget)
                    .focusRequester(importItemFocusRequester)
            )
        }
    }
}
