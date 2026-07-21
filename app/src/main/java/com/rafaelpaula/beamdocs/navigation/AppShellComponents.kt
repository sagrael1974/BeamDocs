package com.rafaelpaula.beamdocs.navigation

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.activity.compose.BackHandler
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamPalette
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateAlpha
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateLayer
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentSelectionChrome
import com.rafaelpaula.beamdocs.documents.ui.list.components.BulkActionBar

@Composable
internal fun BeamDocsBottomNavigation(
    currentRoute: String?,
    onDestinationClick: (String) -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val shellShape = RoundedCornerShape(BeamUi.bottomNavShellRadius)
    val visuals = bottomNavVisuals(palette = palette)
    val shellHeight = if (LocalDensity.current.fontScale >= 1.7f) {
        BeamUi.bottomNavLargeTextShellHeight
    } else {
        BeamUi.bottomNavShellHeight
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = BeamUi.space16,
                top = BeamUi.space8,
                end = BeamUi.space16,
                bottom = BeamUi.space12
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = BeamDocsBottomNavMaxWidth)
                .height(shellHeight)
                .shadow(BeamElevation.raised, shellShape, clip = false)
                .background(
                    if (palette.isDark) {
                        BeamSurface.bottomNavigationContainer.copy(alpha = 0.86f)
                    } else {
                        BeamSurface.bottomNavigationContainer
                    },
                    shellShape
                )
                .border(
                    BorderStroke(
                        BeamUi.borderHairline,
                        palette.bottomNavBorder.copy(alpha = if (palette.isDark) 0.56f else 0.86f)
                    ),
                    shellShape
                )
                .padding(horizontal = BeamUi.space6),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                bottomDestinations.forEachIndexed { index, destination ->
                    BeamDocsBottomNavigationItem(
                        destination = destination,
                        selected = currentRoute == destination.route,
                        isFirst = index == 0,
                        isLast = index == bottomDestinations.lastIndex,
                        visuals = visuals,
                        onClick = { onDestinationClick(destination.route) },
                        enabled = enabled,
                        modifier = Modifier.weight(1f)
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
internal fun Modifier.scanFabLayer(active: Boolean): Modifier {
    val alpha by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = BeamMotion.fast(),
        label = "scanFabVisibilityAlpha"
    )
    val scale by animateFloatAsState(
        targetValue = if (active) 1f else 0.92f,
        animationSpec = BeamMotion.fast(),
        label = "scanFabVisibilityScale"
    )
    return graphicsLayer {
        this.alpha = alpha
        scaleX = scale
        scaleY = scale
    }
        .focusProperties { canFocus = active }
        .semantics {
            if (!active) hideFromAccessibility()
        }
}

@Composable
private fun BeamDocsBottomNavigationItem(
    destination: BottomDestination,
    selected: Boolean,
    isFirst: Boolean,
    isLast: Boolean,
    visuals: BottomNavVisuals,
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val stateLayer = BeamStateLayer.current
    val useWideLargeTextItems = LocalDensity.current.fontScale >= 1.3f
    val contentColor = if (selected) visuals.selectedContentColor else visuals.inactiveContentColor
    val selectedContainerColor by animateColorAsState(
        targetValue = if (selected) visuals.selectedContainerColor else Color.Transparent,
        animationSpec = BeamMotion.fast(),
        label = "bottomNavSelectedContainer"
    )
    val selectedBorderColor by animateColorAsState(
        targetValue = if (selected) stateLayer.selectedBorder else Color.Transparent,
        animationSpec = BeamMotion.fast(),
        label = "bottomNavSelectedBorder"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) BeamUi.bottomNavSelectedIconScale else 1f,
        animationSpec = BeamMotion.fast(),
        label = "bottomNavIconScale"
    )
    val label = stringResource(destination.labelRes)
    Column(
        modifier = modifier
            .fillMaxHeight()
            .padding(vertical = BeamUi.space6),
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
                .border(
                    BorderStroke(BeamUi.borderThin, selectedBorderColor),
                    bottomNavItemPressShape(isFirst = isFirst, isLast = isLast)
                )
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
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier
                        .size(BeamUi.iconMd)
                        .graphicsLayer {
                            scaleX = iconScale
                            scaleY = iconScale
                        }
                )
            }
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

/**
 * The top-level shell owns the one stable bottom footprint shared by navigation
 * and document-selection actions. Both layers stay measured so entering
 * selection never changes the content bounds above this slot.
 */
@Composable
internal fun BottomShellSlot(
    currentRoute: String?,
    selectionChrome: DocumentSelectionChrome?,
    enabled: Boolean,
    onDestinationClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val selectionActive = selectionChrome != null && enabled
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bottom_shell")
            .navigationBarsPadding()
            .then(modifier),
        contentAlignment = Alignment.Center
    ) {
        BeamDocsBottomNavigation(
            currentRoute = currentRoute,
            onDestinationClick = onDestinationClick,
            enabled = enabled && !selectionActive,
            modifier = Modifier.selectionLayer(active = enabled && !selectionActive)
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun BeamDocsScanFab(
    onClick: () -> Unit,
    onImportPdfClick: () -> Unit,
    showCoachMark: Boolean,
    onCoachMarkDismiss: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val visuals = bottomNavVisuals(palette = palette)
    val haptic = LocalHapticFeedback.current
    val scanLabel = stringResource(R.string.scan_signature)
    val importLabel = stringResource(R.string.import_pdf)
    val closeLabel = stringResource(R.string.close)
    val coachTitle = stringResource(R.string.scan_fab_coach_title)
    val coachBody = stringResource(R.string.scan_fab_coach_body)
    var importExpanded by remember { mutableStateOf(false) }
    LaunchedEffect(enabled) {
        if (!enabled) importExpanded = false
    }
    val openImportMenu = {
        onCoachMarkDismiss()
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        importExpanded = true
    }
    val launchImport = {
        importExpanded = false
        onCoachMarkDismiss()
        onImportPdfClick()
    }
    val collapseImport = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        importExpanded = false
    }
    val fabWidth by animateDpAsState(
        targetValue = if (importExpanded) 224.dp else visuals.scanSize,
        animationSpec = BeamMotion.emphasized(),
        label = "scanFabWidth"
    )
    val fabCorner by animateDpAsState(
        targetValue = if (importExpanded) BeamRadius.pill else visuals.scanSize / 2,
        animationSpec = BeamMotion.emphasized(),
        label = "scanFabCorner"
    )
    val fabHorizontalPadding by animateDpAsState(
        targetValue = if (importExpanded) BeamUi.space16 else 0.dp,
        animationSpec = BeamMotion.emphasized(),
        label = "scanFabHorizontalPadding"
    )
    val scanContentAlpha by animateFloatAsState(
        targetValue = if (importExpanded) 0f else 1f,
        animationSpec = BeamMotion.fast(),
        label = "scanFabScanContentAlpha"
    )
    val importContentAlpha by animateFloatAsState(
        targetValue = if (importExpanded) 1f else 0f,
        animationSpec = BeamMotion.standard(),
        label = "scanFabImportContentAlpha"
    )
    val fabShellWidth = fabWidth + BeamUi.bottomNavScanHalo * 2
    val coachMarkWidth = 280.dp
    val shellWidth = if (showCoachMark) {
        maxOf(fabShellWidth, coachMarkWidth)
    } else {
        fabShellWidth
    }

    BackHandler(enabled = importExpanded && enabled) {
        collapseImport()
    }

    Box(
        modifier = modifier.width(shellWidth),
        contentAlignment = Alignment.CenterEnd
    ) {
        if (showCoachMark) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = -BeamUi.space4, y = -(BeamUi.space48 + BeamUi.space24))
                    .widthIn(min = 220.dp, max = coachMarkWidth)
                    .clickable(enabled = enabled, onClick = onCoachMarkDismiss),
                color = palette.surfaceRaised,
                contentColor = palette.text,
                shape = RoundedCornerShape(BeamRadius.lg),
                border = BorderStroke(BeamUi.borderHairline, palette.borderSoft),
                shadowElevation = BeamElevation.floating
            ) {
                Column(
                    modifier = Modifier.padding(BeamUi.space12),
                    verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
                ) {
                    Text(
                        text = coachTitle,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = coachBody,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSub,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .width(fabShellWidth)
                .height(visuals.scanSize + BeamUi.bottomNavScanHalo * 2)
                .shadow(
                    BeamElevation.floating,
                    RoundedCornerShape(fabCorner + BeamUi.bottomNavScanHalo),
                    clip = false
                ),
            contentAlignment = Alignment.CenterEnd
        ) {
            Box(
                modifier = Modifier
                    .width(fabShellWidth)
                    .height(visuals.scanSize + BeamUi.bottomNavScanHalo * 2)
                    .clip(RoundedCornerShape(fabCorner + BeamUi.bottomNavScanHalo))
                    .background(palette.bottomNavScanHalo)
            )
            Box(
                modifier = Modifier
                    .width(fabWidth)
                    .height(visuals.scanSize)
                    .clip(RoundedCornerShape(fabCorner))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                visuals.scanTopColor,
                                visuals.scanBottomColor
                            )
                        )
                    )
                    .combinedClickable(
                        enabled = enabled,
                        role = Role.Button,
                        onClick = {
                            if (importExpanded) {
                                launchImport()
                            } else {
                                onClick()
                            }
                        },
                        onLongClick = openImportMenu
                    )
                    .semantics {
                        role = Role.Button
                        contentDescription = if (importExpanded) importLabel else scanLabel
                        if (!importExpanded) {
                            customActions = listOf(
                                CustomAccessibilityAction(importLabel) {
                                    launchImport()
                                    true
                                }
                            )
                        }
                    }
                    .padding(horizontal = fabHorizontalPadding),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(fabCorner)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = BeamIcons.Scan,
                        contentDescription = null,
                        tint = palette.bottomNavScanContent.copy(alpha = scanContentAlpha),
                        modifier = Modifier.size(BeamUi.iconLg)
                    )
                }
                if (importContentAlpha > 0.01f) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(
                                BeamUi.space8,
                                Alignment.CenterHorizontally
                            ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = BeamIcons.PdfDocument,
                                contentDescription = null,
                                tint = palette.bottomNavScanContent.copy(alpha = importContentAlpha),
                                modifier = Modifier.size(BeamUi.iconMd)
                            )
                            Text(
                                text = importLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.bottomNavScanContent.copy(alpha = importContentAlpha),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(
                                    enabled = importExpanded,
                                    role = Role.Button,
                                    onClick = collapseImport
                                )
                                .semantics {
                                    contentDescription = closeLabel
                                    role = Role.Button
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(
                                        palette.bottomNavScanContent.copy(
                                            alpha = BeamStateAlpha.Selected * importContentAlpha
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = BeamIcons.Close,
                                    contentDescription = null,
                                    tint = palette.bottomNavScanContent.copy(alpha = importContentAlpha),
                                    modifier = Modifier.size(BeamUi.iconSm)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private val BeamDocsBottomNavMaxWidth = 520.dp

private fun bottomNavVisuals(palette: BeamPalette): BottomNavVisuals =
    BottomNavVisuals(
        selectedContainerColor = palette.bottomNavSelectedContainer,
        selectedContentColor = palette.bottomNavSelectedContent,
        inactiveContentColor = palette.iconSecondary,
        scanSize = BeamUi.bottomNavScanSize,
        scanTopColor = palette.bottomNavScanTop,
        scanBottomColor = palette.bottomNavScanBottom
    )

private data class BottomNavVisuals(
    val selectedContainerColor: Color,
    val selectedContentColor: Color,
    val inactiveContentColor: Color,
    val scanSize: Dp,
    val scanTopColor: Color,
    val scanBottomColor: Color
)

private data class BottomDestination(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector,
    val activeIcon: ImageVector
)

private val bottomDestinations = listOf(
    BottomDestination(Routes.DOCUMENTS, R.string.bottom_nav_home, BeamIcons.Home, BeamIcons.HomeActive),
    BottomDestination(Routes.FOLDERS, R.string.folders, BeamIcons.Folder, BeamIcons.FolderSelectedActive),
    BottomDestination(Routes.FAVORITES, R.string.favorites, BeamIcons.Favorite, BeamIcons.FavoriteActive),
    BottomDestination(Routes.SETTINGS, R.string.bottom_nav_settings, BeamIcons.Settings, BeamIcons.SettingsActive)
)

internal val topLevelRoutes = bottomDestinations.map { it.route }.toSet()
