package com.rafaelpaula.beamdocs.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R as CoreUiR
import com.rafaelpaula.beamdocs.core.ui.components.BeamDropdownMenu
import com.rafaelpaula.beamdocs.core.ui.debug.StartupAnimation
import com.rafaelpaula.beamdocs.core.ui.debug.StartupProbeAnimation
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateAlpha
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.rememberBeamReducedMotionEnabled

/**
 * Scan floating above the right side of the tabs, the shell Scaffold's floating action. Lists may
 * scroll under it and end with [BeamUi.topLevelBottomShellListPadding], which lets their last item
 * clear it. It is only composed while [visible], so a hidden Scan takes no touch, focus or
 * accessibility; the import menu closes whenever Scan hides, is disabled or [importMenuDismissKey]
 * changes. Its measured height goes to [snackbarAnchor] so messages sit above it. With
 * [followsDetail] it leaves and returns with the list under Detail, like the tabs; returning, it
 * looks as it will once live, but takes nothing until [touchable].
 */
@Composable
internal fun ShellScanFloatingAction(
    visible: Boolean,
    enabled: Boolean,
    actions: BottomNavActions,
    importMenuDismissKey: Any? = Unit,
    snackbarAnchor: BottomShellSnackbarAnchor? = null,
    followsDetail: DocumentDetailMotion? = null,
    touchable: Boolean = true,
    modifier: Modifier = Modifier
) {
    val importMenu = rememberScanImportMenu(
        visible = visible,
        enabled = enabled,
        importMenuDismissKey = importMenuDismissKey
    )
    val reducedMotion = rememberBeamReducedMotionEnabled()
    AnimatedVisibility(
        visible = visible,
        enter = if (reducedMotion) EnterTransition.None else followsDetail?.listSideEnter() ?: fadeIn(),
        exit = if (reducedMotion) ExitTransition.None else followsDetail?.listSideExit() ?: fadeOut(),
        modifier = modifier.takesNoInputUnless(touchable)
    ) {
        StartupProbeAnimation(StartupAnimation.SCAN) { transition.isRunning }
        if (snackbarAnchor != null) {
            DisposableEffect(snackbarAnchor) { onDispose { snackbarAnchor.scanActionPx = 0 } }
        }
        ShellScanActionWithMenu(
            importMenu = importMenu,
            actions = actions,
            // A fading Scan is already on its way out and must not start a scan.
            enabled = enabled && visible,
            presentation = ScanActionPresentation.Extended,
            modifier = Modifier
                .heightIn(min = BeamUi.bottomNavScanActionHeight)
                .onSizeChanged { snackbarAnchor?.scanActionPx = it.height }
        )
    }
}

/**
 * Scan heading the navigation rail. Unlike the floating action it stays composed and measured
 * while hidden, so the tabs under it never move when a destination without Scan (Settings, the
 * first empty Start) is selected; hidden, it is transparent, disabled, unfocusable and absent
 * from accessibility. The import menu follows the same rules as on the floating action.
 */
@Composable
internal fun ShellRailScanAction(
    visible: Boolean,
    enabled: Boolean,
    actions: BottomNavActions,
    showLabel: Boolean,
    importMenuDismissKey: Any? = Unit,
    modifier: Modifier = Modifier
) {
    val importMenu = rememberScanImportMenu(
        visible = visible,
        enabled = enabled,
        importMenuDismissKey = importMenuDismissKey
    )
    val reducedMotion = rememberBeamReducedMotionEnabled()
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = if (reducedMotion) snap() else tween(BeamMotion.durationSelectionSwap),
        label = "railScanAlpha"
    )
    ShellScanActionWithMenu(
        importMenu = importMenu,
        actions = actions,
        enabled = enabled && visible,
        presentation = if (showLabel) ScanActionPresentation.Rail else ScanActionPresentation.RailIconOnly,
        modifier = modifier
            .graphicsLayer { this.alpha = alpha }
            .focusProperties { canFocus = visible }
            .then(if (visible) Modifier else Modifier.clearAndSetSemantics { })
    )
}

/** Whether Scan's Import PDF menu is open; it closes when Scan hides, is disabled or the key changes. */
@Composable
private fun rememberScanImportMenu(
    visible: Boolean,
    enabled: Boolean,
    importMenuDismissKey: Any?
): MutableState<Boolean> {
    val expanded = remember { mutableStateOf(false) }
    LaunchedEffect(visible, enabled) {
        if (!visible || !enabled) expanded.value = false
    }
    LaunchedEffect(importMenuDismissKey) {
        if (expanded.value) expanded.value = false
    }
    return expanded
}

@Composable
private fun ShellScanActionWithMenu(
    importMenu: MutableState<Boolean>,
    actions: BottomNavActions,
    enabled: Boolean,
    presentation: ScanActionPresentation,
    modifier: Modifier = Modifier
) {
    BeamDocsCenterScanAction(
        onClick = {
            importMenu.value = false
            actions.onScanClick()
        },
        onImportMenuRequest = {
            if (enabled) importMenu.value = !importMenu.value
        },
        importMenuExpanded = importMenu.value,
        onImportMenuDismiss = { importMenu.value = false },
        onImportPdfClick = {
            importMenu.value = false
            actions.onImportPdfClick()
        },
        enabled = enabled,
        presentation = presentation,
        modifier = modifier
    )
}

/** How Scan draws itself: the extended action floating over the tabs, or the rail's square one. */
internal enum class ScanActionPresentation {
    Extended,

    /** The square action with its label under it, like the tabs below. */
    Rail,

    /** The square action alone, when very large text would push the last tab off a short rail. */
    RailIconOnly
}

/**
 * Scan, the shell's one primary action: tap scans, long-press or the accessibility action opens the
 * Import PDF menu anchored to it. It is a `Role.Button` - floating above the tabs, or heading the
 * navigation rail - never a tab.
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
    presentation: ScanActionPresentation = ScanActionPresentation.Extended,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val visuals = bottomNavVisuals(palette = palette)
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
    val interaction = Modifier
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
    val container = Modifier
        .shadow(
            elevation = if (enabled) BeamUi.fabElevation else BeamElevation.none,
            shape = scanShape,
            clip = false
        )
        .clip(scanShape)
    val fill = Modifier
        .background(visuals.scanContainerColor.copy(alpha = containerAlpha))
        .border(
            BorderStroke(
                BeamUi.borderHairline,
                palette.bottomNavBorder.copy(alpha = if (palette.isDark) 0.46f else 0.30f)
            ),
            scanShape
        )
    val iconTint = palette.bottomNavScanContent.copy(alpha = contentAlpha)
    Box(modifier = modifier) {
        ScanActionFace(
            presentation = presentation,
            label = scanActionLabel,
            frame = ScanActionFrame(interaction = interaction, container = container, fill = fill),
            iconTint = iconTint,
            railLabelColor = visuals.selectedContentColor.copy(alpha = contentAlpha)
        )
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

@Composable
private fun ScanIcon(tint: Color) {
    Icon(
        imageVector = BeamIcons.Scan,
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(BeamUi.bottomNavScanIconSize)
    )
}

/** The modifiers every Scan face shares: its touch and semantics, its lifted shape, its fill. */
private class ScanActionFrame(
    val interaction: Modifier,
    val container: Modifier,
    val fill: Modifier
)

@Composable
private fun ScanActionFace(
    presentation: ScanActionPresentation,
    label: String,
    frame: ScanActionFrame,
    iconTint: Color,
    railLabelColor: Color
) {
    if (presentation == ScanActionPresentation.Extended) {
        Box(
            modifier = Modifier
                .heightIn(min = BeamUi.bottomNavScanActionHeight)
                .then(frame.container)
                .then(frame.interaction)
                .then(frame.fill),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier.padding(horizontal = BeamUi.space12),
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ScanIcon(tint = iconTint)
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = iconTint
                )
            }
        }
    } else {
        // The whole square with its label is the one touch target, like a tab below it.
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(BeamRadius.md))
                .then(frame.interaction),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
        ) {
            Box(
                modifier = Modifier
                    .size(BeamUi.navigationRailScanActionSize)
                    .then(frame.container)
                    .then(frame.fill),
                contentAlignment = Alignment.Center
            ) {
                ScanIcon(tint = iconTint)
            }
            if (presentation == ScanActionPresentation.Rail) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = railLabelColor,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
