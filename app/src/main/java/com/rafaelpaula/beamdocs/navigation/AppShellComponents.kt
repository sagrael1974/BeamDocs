package com.rafaelpaula.beamdocs.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.rafaelpaula.beamdocs.core.ui.R as CoreUiR
import com.rafaelpaula.beamdocs.core.ui.components.BeamDropdownMenu
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamPalette
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateAlpha
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.rememberBeamReducedMotionEnabled
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSelectionChrome
import com.rafaelpaula.beamdocs.documents.ui.contract.BulkActionBar

/**
 * Navigation, scan and import callbacks the bottom shell forwards. Grouped so
 * the shell slot and the bar itself do not each carry them as loose parameters.
 */
internal data class BottomNavActions(
    val onDestinationClick: (String) -> Unit,
    val onScanClick: () -> Unit,
    val onImportPdfClick: () -> Unit
)

/**
 * Interaction gating for the bottom shell. `scanEnabled` defaults to `enabled`,
 * so a disabled shell also disables the scan action unless a caller says
 * otherwise.
 */
internal data class BottomNavGating(
    val enabled: Boolean = true,
    val scanEnabled: Boolean = enabled,
    val showScanAction: Boolean = true
)

@Composable
internal fun BeamDocsBottomNavigation(
    selectedDestination: BottomDestination?,
    actions: BottomNavActions,
    gating: BottomNavGating = BottomNavGating(),
    importMenuDismissKey: Any? = Unit,
    modifier: Modifier = Modifier
) {
    val visuals = bottomNavVisuals(palette = BeamColors.current)
    var importMenuExpanded by remember { mutableStateOf(false) }
    LaunchedEffect(gating.enabled, gating.scanEnabled, gating.showScanAction) {
        if (!gating.enabled || !gating.scanEnabled || !gating.showScanAction) {
            importMenuExpanded = false
        }
    }
    LaunchedEffect(importMenuDismissKey) {
        if (importMenuExpanded) {
            importMenuExpanded = false
        }
    }
    Box(
        modifier = modifier
            .fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BeamUi.space12),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space12),
            horizontalAlignment = Alignment.End
        ) {
            if (gating.showScanAction) {
                BeamDocsCenterScanAction(
                    onClick = {
                        importMenuExpanded = false
                        actions.onScanClick()
                    },
                    onImportMenuRequest = {
                        if (gating.scanEnabled) importMenuExpanded = !importMenuExpanded
                    },
                    importMenuExpanded = importMenuExpanded,
                    onImportMenuDismiss = { importMenuExpanded = false },
                    onImportPdfClick = {
                        importMenuExpanded = false
                        actions.onImportPdfClick()
                    },
                    enabled = gating.scanEnabled,
                    visuals = visuals,
                    modifier = Modifier.heightIn(min = BeamUi.bottomNavScanActionHeight)
                )
            } else {
                // Foldery's empty-root rule hides Scan after its content state
                // resolves. Keep its slot so that resolution cannot move the
                // navigation bar upward after the destination is tapped.
                Spacer(Modifier.height(BeamUi.bottomNavScanActionHeight))
            }
            BottomNavPill(
                selectedDestination = selectedDestination,
                onDestinationClick = actions.onDestinationClick,
                visuals = visuals,
                enabled = gating.enabled
            )
        }
    }
}

/**
 * The destination pill. It owns the label measurement because the fit decision
 * depends on the room the pill actually has, which only exists inside it.
 */
@Composable
private fun BottomNavPill(
    selectedDestination: BottomDestination?,
    onDestinationClick: (String) -> Unit,
    visuals: BottomNavVisuals,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val density = LocalDensity.current
    val navLabelStyle = MaterialTheme.typography.labelSmall
    val navLabels = bottomDestinations.map { stringResource(it.labelRes) }
    val textMeasurer = rememberTextMeasurer()
    val navLabelWidths = remember(navLabels, density, navLabelStyle) {
        navLabels.map { label ->
            with(density) {
                textMeasurer.measure(
                    text = AnnotatedString(label),
                    style = navLabelStyle,
                    maxLines = 1,
                    softWrap = false
                ).size.width.toDp()
            }
        }
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(
                if (palette.isDark) {
                    palette.surfaceHigh.copy(alpha = 0.96f)
                } else {
                    palette.surface
                }
            )
            .border(
                BorderStroke(
                    BeamUi.borderHairline,
                    palette.bottomNavBorder.copy(alpha = if (palette.isDark) 0.56f else 0.72f)
                ),
                RoundedCornerShape(percent = 50)
            )
            .padding(horizontal = BeamUi.space4),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth()
        ) {
            val layout = bottomNavLayoutFor(
                singleColumnLabelWidth = bottomNavLabelAvailableWidth(maxWidth, 4),
                twoColumnLabelWidth = bottomNavLabelAvailableWidth(maxWidth, 2),
                fullRowLabelWidth = bottomNavLabelAvailableWidth(maxWidth, 1),
                labelWidths = navLabelWidths
            )
            BottomNavDestinationGrid(
                layout = layout,
                selectedDestination = selectedDestination,
                onDestinationClick = onDestinationClick,
                visuals = visuals,
                enabled = enabled
            )
        }
    }
}

/**
 * Crossfades one bottom-shell layer. The layers stay measured, so the shift is
 * a draw-time translation and can never move the content above the slot.
 * Reduced motion keeps the swap instant instead of sliding it.
 */
@Composable
private fun Modifier.selectionLayer(active: Boolean, reducedMotion: Boolean): Modifier {
    val spec = if (reducedMotion) {
        snap<Float>()
    } else {
        tween(
            durationMillis = BeamMotion.durationSelectionSwap,
            easing = BeamMotion.easingStandard
        )
    }
    val layerAlpha by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = spec,
        label = "bottomShellLayerAlpha"
    )
    val hiddenShiftPx = with(LocalDensity.current) { BeamUi.space8.toPx() }
    val layerShift by animateFloatAsState(
        targetValue = if (active) 0f else hiddenShiftPx,
        animationSpec = spec,
        label = "bottomShellLayerShift"
    )
    return graphicsLayer {
        alpha = layerAlpha
        translationY = if (reducedMotion) 0f else layerShift
    }
        .zIndex(if (active) 1f else 0f)
        .focusProperties { canFocus = active }
        .semantics {
            if (!active) hideFromAccessibility()
        }
}

private data class BottomNavItemState(
    val selected: Boolean,
    val isFirst: Boolean,
    val isLast: Boolean,
    val layout: BottomNavLayout,
    val enabled: Boolean
)

@Composable
private fun BottomNavDestinationGrid(
    layout: BottomNavLayout,
    selectedDestination: BottomDestination?,
    onDestinationClick: (String) -> Unit,
    visuals: BottomNavVisuals,
    enabled: Boolean
) {
    val rows = when (layout) {
        BottomNavLayout.FourColumns -> listOf(bottomDestinations)
        BottomNavLayout.TwoByTwo -> bottomDestinations.chunked(2)
        BottomNavLayout.FullWidthRows -> bottomDestinations.map(::listOf)
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
    ) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space4),
                verticalAlignment = Alignment.CenterVertically
            ) {
                row.forEach { destination ->
                    val index = bottomDestinations.indexOf(destination)
                    BeamDocsBottomNavigationItem(
                        destination = destination,
                        state = BottomNavItemState(
                            selected = selectedDestination == destination,
                            isFirst = index == 0,
                            isLast = index == bottomDestinations.lastIndex,
                            layout = layout,
                            enabled = enabled
                        ),
                        visuals = visuals,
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
    state: BottomNavItemState,
    visuals: BottomNavVisuals,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val contentColor = if (state.selected) visuals.selectedContentColor else visuals.inactiveContentColor
    val selectedContainerColor by animateColorAsState(
        targetValue = if (state.selected) visuals.selectedContainerColor else Color.Transparent,
        animationSpec = BeamMotion.fast(),
        label = "bottomNavSelectedContainer"
    )
    val label = stringResource(destination.labelRes)
    val isRow = state.layout == BottomNavLayout.FullWidthRows
    val itemContentModifier = Modifier
        .fillMaxWidth()
        .heightIn(min = BeamUi.bottomNavSelectedItemHeight)
        .clip(bottomNavItemPressShape(isFirst = state.isFirst, isLast = state.isLast))
        .background(selectedContainerColor)
        .selectable(
            selected = state.selected,
            onClick = onClick,
            enabled = state.enabled,
            role = Role.Tab
        )
        .padding(horizontal = BeamUi.space6, vertical = BeamUi.space4)
    if (isRow) {
        Row(
            modifier = modifier.then(itemContentModifier),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            Icon(
                imageVector = if (state.selected) destination.activeIcon else destination.icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(BeamUi.bottomNavIconSize)
            )
            BottomNavDestinationLabel(label, contentColor, state.selected, maxLines = 2)
        }
    } else {
        Column(
        modifier = modifier
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Column(
            modifier = itemContentModifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            // The pill has a min height, so without the centered alignment the
            // slack lands entirely below the content and the icon rides high.
            verticalArrangement = Arrangement.spacedBy(BeamUi.space4, Alignment.CenterVertically)
        ) {
            Icon(
                imageVector = if (state.selected) destination.activeIcon else destination.icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(BeamUi.bottomNavIconSize)
            )
            BottomNavDestinationLabel(label, contentColor, state.selected, maxLines = 2)
        }
    }
    }
}

@Composable
private fun BottomNavDestinationLabel(
    label: String,
    contentColor: Color,
    selected: Boolean,
    maxLines: Int
) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        color = contentColor,
        maxLines = maxLines
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BeamDocsCenterScanAction(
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
    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .heightIn(min = BeamUi.bottomNavScanActionHeight)
                .clip(RoundedCornerShape(BeamRadius.compactAction))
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
                    RoundedCornerShape(BeamRadius.compactAction)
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

/**
 * The top-level shell owns the one stable bottom footprint shared by navigation
 * and document-selection actions. Both layers stay measured so entering
 * selection never changes the content bounds above this slot.
 */
@Composable
internal fun BottomShellSlot(
    selectedDestination: BottomDestination?,
    selectionChrome: DocumentSelectionChrome?,
    normalShellVisible: Boolean,
    gating: BottomNavGating,
    actions: BottomNavActions,
    importMenuDismissKey: Any? = Unit,
    modifier: Modifier = Modifier
) {
    val selectionActive = selectionChrome != null && gating.enabled
    val navigationActive = normalShellVisible && !selectionActive && gating.enabled
    val reducedMotion = rememberBeamReducedMotionEnabled()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bottom_shell")
            .navigationBarsPadding()
            .then(modifier),
        contentAlignment = Alignment.Center
    ) {
        BeamDocsBottomNavigation(
            selectedDestination = selectedDestination,
            actions = actions,
            gating = BottomNavGating(
                enabled = navigationActive,
                scanEnabled = navigationActive && gating.scanEnabled,
                // Keep the same measured footprint under selection mode. The
                // whole inactive layer has no touch or accessibility focus via
                // selectionLayer, while its Scan slot prevents list jumps.
                showScanAction = gating.showScanAction
            ),
            importMenuDismissKey = importMenuDismissKey,
            modifier = Modifier.selectionLayer(
                active = navigationActive,
                reducedMotion = reducedMotion
            )
        )
        BulkActionBar(
            onMoveClick = selectionChrome?.onMove ?: {},
            onShareClick = selectionChrome?.onShare ?: {},
            onDeleteClick = selectionChrome?.onDelete ?: {},
            enabled = selectionActive,
            modifier = Modifier.selectionLayer(
                active = selectionActive,
                reducedMotion = reducedMotion
            )
        )
    }
}

private fun bottomNavItemPressShape(
    isFirst: Boolean,
    isLast: Boolean
) = RoundedCornerShape(
    topStart = if (isFirst) BeamUi.bottomNavNestedCornerRadius else BeamRadius.md,
    bottomStart = if (isFirst) BeamUi.bottomNavNestedCornerRadius else BeamRadius.md,
    topEnd = if (isLast) BeamUi.bottomNavNestedCornerRadius else BeamRadius.md,
    bottomEnd = if (isLast) BeamUi.bottomNavNestedCornerRadius else BeamRadius.md
)

private fun bottomNavVisuals(palette: BeamPalette): BottomNavVisuals =
    BottomNavVisuals(
        selectedContainerColor = palette.bottomNavSelectedContainer,
        selectedContentColor = palette.bottomNavSelectedContent,
        inactiveContentColor = palette.bottomNavContent,
        scanContainerColor = palette.bottomNavScanTop
    )

private data class BottomNavVisuals(
    val selectedContainerColor: Color,
    val selectedContentColor: Color,
    val inactiveContentColor: Color,
    val scanContainerColor: Color
)

private val bottomDestinations = listOf(
    BottomDestination.Start,
    BottomDestination.Folders,
    BottomDestination.Favorites,
    BottomDestination.Settings
)

private val BottomDestination.labelRes: Int
    get() = when (this) {
        BottomDestination.Start -> CoreUiR.string.bottom_nav_home
        BottomDestination.Folders -> CoreUiR.string.folders
        BottomDestination.Favorites -> CoreUiR.string.favorites
        BottomDestination.Settings -> CoreUiR.string.settings
    }

private val BottomDestination.icon: ImageVector
    get() = when (this) {
        BottomDestination.Start -> BeamIcons.Home
        BottomDestination.Folders -> BeamIcons.Folder
        BottomDestination.Favorites -> BeamIcons.Favorite
        BottomDestination.Settings -> BeamIcons.Settings
    }

private val BottomDestination.activeIcon: ImageVector
    get() = when (this) {
        BottomDestination.Start -> BeamIcons.HomeActive
        BottomDestination.Folders -> BeamIcons.FolderSelectedActive
        BottomDestination.Favorites -> BeamIcons.FavoriteActive
        BottomDestination.Settings -> BeamIcons.SettingsActive
    }
