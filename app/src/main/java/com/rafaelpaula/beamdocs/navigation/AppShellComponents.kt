package com.rafaelpaula.beamdocs.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.material3.DropdownMenu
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
import androidx.compose.ui.graphics.Brush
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
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.ui.R as CoreUiR
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamPalette
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateAlpha
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentSelectionChrome
import com.rafaelpaula.beamdocs.documents.ui.list.components.BulkActionBar

@Composable
internal fun BeamDocsBottomNavigation(
    selectedDestination: BottomDestination?,
    onDestinationClick: (String) -> Unit,
    onScanClick: () -> Unit,
    onImportPdfClick: () -> Unit,
    enabled: Boolean = true,
    scanEnabled: Boolean = enabled,
    showScanAction: Boolean = true,
    importMenuDismissKey: Any? = Unit,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val visuals = bottomNavVisuals(palette = palette)
    var importMenuExpanded by remember { mutableStateOf(false) }
    LaunchedEffect(enabled, scanEnabled, showScanAction) {
        if (!enabled || !scanEnabled || !showScanAction) {
            importMenuExpanded = false
        }
    }
    LaunchedEffect(importMenuDismissKey) {
        if (importMenuExpanded) {
            importMenuExpanded = false
        }
    }
    val density = LocalDensity.current
    val shellHeight = if (density.fontScale >= 1.7f) {
        BeamUi.bottomNavLargeTextSlotHeight
    } else {
        BeamUi.bottomNavSlotHeight
    }
    val navPillHeight = shellHeight
    // Wide items and the label style must match what the item actually renders,
    // otherwise the fit decision below is measured against the wrong box.
    val useWideLargeTextItems = density.fontScale >= 1.3f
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
    val adaptivePolicy = BeamUi.adaptivePolicyFor(
        width = LocalConfiguration.current.screenWidthDp.dp,
        fontScale = density.fontScale
    )
    Box(
        modifier = modifier
            .fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(shellHeight)
                .padding(horizontal = BeamUi.space12),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(),
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space10),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(navPillHeight)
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight()
                    ) {
                        // Labels are measured against the room a destination
                        // actually has. Clipping is a spec violation, so when a
                        // label (German `Einstellungen`) cannot fit, the whole bar
                        // falls back to icon-priority instead of ellipsizing.
                        val showLabels = shouldShowBottomNavLabels(
                            availableLabelWidth = bottomNavLabelAvailableWidth(
                                navPillInnerWidth = maxWidth,
                                destinationCount = bottomDestinations.size,
                                useWideItems = useWideLargeTextItems
                            ),
                            labelWidths = navLabelWidths,
                            policy = adaptivePolicy
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(),
                            horizontalArrangement = Arrangement.spacedBy(0.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            bottomDestinations.forEachIndexed { index, destination ->
                                BeamDocsBottomNavigationItem(
                                    destination = destination,
                                    selected = selectedDestination == destination,
                                    isFirst = index == 0,
                                    isLast = index == bottomDestinations.lastIndex,
                                    visuals = visuals,
                                    showLabel = showLabels,
                                    onClick = { onDestinationClick(destination.route) },
                                    enabled = enabled,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
                if (showScanAction) {
                    BeamDocsCenterScanAction(
                        onClick = {
                            importMenuExpanded = false
                            onScanClick()
                        },
                        onImportMenuRequest = {
                            if (scanEnabled) {
                                importMenuExpanded = !importMenuExpanded
                            }
                        },
                        importMenuExpanded = importMenuExpanded,
                        onImportMenuDismiss = { importMenuExpanded = false },
                        onImportPdfClick = {
                            importMenuExpanded = false
                            onImportPdfClick()
                        },
                        enabled = scanEnabled,
                        visuals = visuals,
                        modifier = Modifier.size(BeamUi.bottomNavScanSize)
                    )
                }
            }
        }
    }
}

private fun Modifier.selectionLayer(active: Boolean): Modifier =
    graphicsLayer {
        alpha = if (active) 1f else 0f
    }
        .zIndex(if (active) 1f else 0f)
        .focusProperties { canFocus = active }
        .semantics {
            if (!active) hideFromAccessibility()
        }

@Composable
private fun BeamDocsBottomNavigationItem(
    destination: BottomDestination,
    selected: Boolean,
    isFirst: Boolean,
    isLast: Boolean,
    visuals: BottomNavVisuals,
    showLabel: Boolean,
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val useWideLargeTextItems = LocalDensity.current.fontScale >= 1.3f
    val contentColor = if (selected) visuals.selectedContentColor else visuals.inactiveContentColor
    val selectedContainerColor by animateColorAsState(
        targetValue = if (selected) visuals.selectedContainerColor else Color.Transparent,
        animationSpec = BeamMotion.fast(),
        label = "bottomNavSelectedContainer"
    )
    val iconSize by animateDpAsState(
        targetValue = if (selected) BeamUi.bottomNavSelectedIconSize else BeamUi.bottomNavIconSize,
        animationSpec = BeamMotion.fast(),
        label = "bottomNavIconSize"
    )
    val label = stringResource(destination.labelRes)
    Column(
        modifier = modifier
            .fillMaxHeight()
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Column(
            modifier = (if (useWideLargeTextItems) {
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = BeamUi.space4)
            } else {
                Modifier.width(BeamUi.bottomNavSelectedItemWidth)
            })
                .heightIn(min = BeamUi.bottomNavSelectedItemHeight)
                .clip(bottomNavItemPressShape(isFirst = isFirst, isLast = isLast))
                .background(selectedContainerColor)
                .selectable(
                    selected = selected,
                    onClick = onClick,
                    enabled = enabled,
                    role = Role.Tab
                )
                .padding(horizontal = BeamUi.space6, vertical = BeamUi.space4),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
        ) {
            Box(
                modifier = Modifier.size(BeamUi.iconLg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (selected) destination.activeIcon else destination.icon,
                    // Icon-priority fallback: with the label hidden the icon is the
                    // only thing left, so it has to name the destination itself.
                    contentDescription = if (showLabel) null else label,
                    tint = contentColor,
                    modifier = Modifier.size(iconSize)
                )
            }
            if (showLabel) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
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
    val scanDocumentLabel = stringResource(R.string.cd_scan_fab)
    val importPdfLabel = stringResource(R.string.import_pdf)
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
                .size(BeamUi.bottomNavScanSize)
                .clip(CircleShape)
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
                .background(
                    Brush.verticalGradient(
                        listOf(
                            visuals.scanTopColor.copy(alpha = containerAlpha),
                            visuals.scanBottomColor.copy(alpha = containerAlpha)
                        )
                    )
                )
                .border(
                    BorderStroke(
                        BeamUi.borderHairline,
                        palette.bottomNavBorder.copy(alpha = if (palette.isDark) 0.46f else 0.30f)
                    ),
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = BeamIcons.Scan,
                contentDescription = null,
                tint = palette.bottomNavScanContent.copy(alpha = contentAlpha),
                modifier = Modifier.size(BeamUi.bottomNavScanIconSize)
            )
        }
        DropdownMenu(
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
    enabled: Boolean,
    scanEnabled: Boolean,
    showScanAction: Boolean = true,
    onDestinationClick: (String) -> Unit,
    onScanClick: () -> Unit,
    onImportPdfClick: () -> Unit,
    importMenuDismissKey: Any? = Unit,
    modifier: Modifier = Modifier
) {
    val selectionActive = selectionChrome != null && enabled
    val navigationActive = normalShellVisible && !selectionActive && enabled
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
            onDestinationClick = onDestinationClick,
            onScanClick = onScanClick,
            onImportPdfClick = onImportPdfClick,
            enabled = navigationActive,
            scanEnabled = navigationActive && scanEnabled,
            showScanAction = navigationActive && showScanAction,
            importMenuDismissKey = importMenuDismissKey,
            modifier = Modifier.selectionLayer(active = navigationActive)
        )
        BulkActionBar(
            onMoveClick = selectionChrome?.onMove ?: {},
            onShareClick = selectionChrome?.onShare ?: {},
            onDeleteClick = selectionChrome?.onDelete ?: {},
            enabled = selectionActive,
            modifier = Modifier.selectionLayer(active = selectionActive)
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
        scanTopColor = palette.bottomNavScanTop,
        scanBottomColor = palette.bottomNavScanBottom
    )

private data class BottomNavVisuals(
    val selectedContainerColor: Color,
    val selectedContentColor: Color,
    val inactiveContentColor: Color,
    val scanTopColor: Color,
    val scanBottomColor: Color
)

private val bottomDestinations = listOf(
    BottomDestination.Start,
    BottomDestination.Folders,
    BottomDestination.Favorites,
    BottomDestination.Settings
)

private val BottomDestination.labelRes: Int
    get() = when (this) {
        BottomDestination.Start -> R.string.bottom_nav_home
        BottomDestination.Folders -> R.string.folders
        BottomDestination.Favorites -> R.string.favorites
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
