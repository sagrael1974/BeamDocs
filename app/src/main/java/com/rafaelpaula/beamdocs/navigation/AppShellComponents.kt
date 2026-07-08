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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamPalette
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
internal fun BeamDocsBottomNavigation(
    currentRoute: String?,
    hasSavedReminders: Boolean,
    onDestinationClick: (String) -> Unit
) {
    val palette = BeamColors.current
    val shellShape = RoundedCornerShape(BeamUi.bottomNavShellRadius)
    val visuals = bottomNavVisuals(
        palette = palette,
        scanEmphasis = currentRoute == Routes.DOCUMENTS
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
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
                .height(BeamUi.bottomNavShellHeight)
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
                        palette.bottomNavBorder.copy(alpha = if (palette.isDark) 0.56f else 0.42f)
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
                        showReminderIndicator = hasSavedReminders && destination.route == Routes.FOLDERS,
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
    selected: Boolean,
    isFirst: Boolean,
    isLast: Boolean,
    showReminderIndicator: Boolean,
    visuals: BottomNavVisuals,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val contentColor = if (selected) visuals.selectedContentColor else palette.bottomNavContent
    val label = stringResource(destination.labelRes)
    val reminderStateDescription = stringResource(R.string.reminders_screen_title)
    Column(
        modifier = modifier
            .fillMaxHeight()
            .padding(vertical = BeamUi.space6),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Column(
            modifier = Modifier
                .width(BeamUi.bottomNavSelectedItemWidth)
                .height(BeamUi.bottomNavSelectedItemHeight)
                .clip(bottomNavItemPressShape(isFirst = isFirst, isLast = isLast))
                .selectable(
                    selected = selected,
                    onClick = onClick,
                    role = Role.Tab
                )
                .semantics {
                    if (showReminderIndicator) {
                        stateDescription = reminderStateDescription
                    }
                }
                .padding(horizontal = BeamUi.space6, vertical = BeamUi.space4),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
        ) {
            Box {
                Icon(
                    imageVector = destination.icon,
                    contentDescription = label,
                    tint = contentColor,
                    modifier = Modifier.size(BeamUi.iconMd)
                )
                if (showReminderIndicator) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = BeamUi.space6, y = (-2).dp)
                            .size(16.dp),
                        shape = CircleShape,
                        color = palette.surfaceRaised,
                        contentColor = palette.primary,
                        border = BorderStroke(
                            BeamUi.borderHairline,
                            palette.borderSoft.copy(alpha = if (palette.isDark) 0.54f else 0.72f)
                        )
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(10.dp)
                            )
                        }
                    }
                }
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
    scanEmphasis: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val visuals = bottomNavVisuals(palette = palette, scanEmphasis = scanEmphasis)
    val haptic = LocalHapticFeedback.current
    val scanLabel = stringResource(R.string.scan_signature)
    val importLabel = stringResource(R.string.import_pdf)
    val closeLabel = stringResource(R.string.close)
    val coachTitle = stringResource(R.string.scan_fab_coach_title)
    val coachBody = stringResource(R.string.scan_fab_coach_body)
    var importExpanded by remember { mutableStateOf(false) }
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

    BackHandler(enabled = importExpanded) {
        collapseImport()
    }

    Box(
        modifier = modifier.width(fabWidth + BeamUi.bottomNavScanHalo * 2),
        contentAlignment = Alignment.CenterEnd
    ) {
        if (showCoachMark) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = -BeamUi.space4, y = -(BeamUi.space48 + BeamUi.space24))
                    .widthIn(min = 220.dp, max = 280.dp)
                    .clickable(onClick = onCoachMarkDismiss),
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
                .width(fabWidth + BeamUi.bottomNavScanHalo * 2)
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
                    .width(fabWidth + BeamUi.bottomNavScanHalo * 2)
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
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .padding(top = BeamUi.space6, bottom = BeamUi.space8)
                        .clip(RoundedCornerShape(fabCorner)),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(contentAlignment = Alignment.TopEnd) {
                        Icon(
                            imageVector = BeamBottomNavIcons.Scan,
                            contentDescription = null,
                            tint = palette.bottomNavScanContent.copy(alpha = scanContentAlpha),
                            modifier = Modifier.size(BeamUi.iconMd)
                        )
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .offset(x = 2.dp, y = (-2).dp)
                                .clip(CircleShape)
                                .background(palette.bottomNavScanContent.copy(alpha = 0.82f * scanContentAlpha))
                        )
                    }
                    Text(
                        text = scanLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.bottomNavScanContent.copy(alpha = scanContentAlpha),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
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
                                imageVector = Icons.Default.PictureAsPdf,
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
                                    .background(palette.bottomNavScanContent.copy(alpha = 0.18f * importContentAlpha)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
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

private fun bottomNavVisuals(
    palette: BeamPalette,
    scanEmphasis: Boolean
): BottomNavVisuals =
    if (scanEmphasis) {
        BottomNavVisuals(
            selectedContentColor = palette.primary,
            scanSize = BeamUi.bottomNavScanSize,
            scanTopColor = palette.bottomNavScanTop,
            scanBottomColor = palette.bottomNavScanBottom
        )
    } else {
        BottomNavVisuals(
            selectedContentColor = palette.primary,
            scanSize = 52.dp,
            scanTopColor = palette.bottomNavScanTop,
            scanBottomColor = palette.bottomNavScanBottom
        )
    }

private data class BottomNavVisuals(
    val selectedContentColor: Color,
    val scanSize: Dp,
    val scanTopColor: Color,
    val scanBottomColor: Color
)

private data class BottomDestination(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector
)

private val bottomDestinations = listOf(
    BottomDestination(Routes.DOCUMENTS, R.string.bottom_nav_home, BeamBottomNavIcons.Home),
    BottomDestination(Routes.FOLDERS, R.string.folders, BeamBottomNavIcons.Folders),
    BottomDestination(Routes.FAVORITES, R.string.favorites, BeamBottomNavIcons.Favorites),
    BottomDestination(Routes.SETTINGS, R.string.bottom_nav_settings, BeamBottomNavIcons.Settings)
)

internal val topLevelRoutes = bottomDestinations.map { it.route }.toSet()

private object BeamBottomNavIcons {
    val Home: ImageVector = ImageVector.Builder(
        name = "BeamBottomNavHome",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(4f, 11.5f)
            lineTo(12f, 5f)
            lineTo(20f, 11.5f)
            verticalLineTo(20f)
            horizontalLineTo(15f)
            verticalLineTo(15f)
            horizontalLineTo(9f)
            verticalLineTo(20f)
            horizontalLineTo(4f)
            verticalLineTo(11.5f)
            close()
        }
    }.build()

    val Folders: ImageVector = ImageVector.Builder(
        name = "BeamBottomNavFolders",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(4f, 7f)
            horizontalLineTo(10f)
            lineTo(12f, 9f)
            horizontalLineTo(20f)
            verticalLineTo(19f)
            horizontalLineTo(4f)
            verticalLineTo(7f)
            close()
        }
    }.build()

    val Scan: ImageVector = ImageVector.Builder(
        name = "BeamBottomNavScan",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round
        ) {
            moveTo(7f, 4f)
            horizontalLineTo(5f)
            curveTo(4.45f, 4f, 4f, 4.45f, 4f, 5f)
            verticalLineTo(7f)
            moveTo(17f, 4f)
            horizontalLineTo(19f)
            curveTo(19.55f, 4f, 20f, 4.45f, 20f, 5f)
            verticalLineTo(7f)
            moveTo(7f, 20f)
            horizontalLineTo(5f)
            curveTo(4.45f, 20f, 4f, 19.55f, 4f, 19f)
            verticalLineTo(17f)
            moveTo(17f, 20f)
            horizontalLineTo(19f)
            curveTo(19.55f, 20f, 20f, 19.55f, 20f, 19f)
            verticalLineTo(17f)
        }
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round
        ) {
            moveTo(15.2f, 12f)
            curveTo(15.2f, 13.77f, 13.77f, 15.2f, 12f, 15.2f)
            curveTo(10.23f, 15.2f, 8.8f, 13.77f, 8.8f, 12f)
            curveTo(8.8f, 10.23f, 10.23f, 8.8f, 12f, 8.8f)
            curveTo(13.77f, 8.8f, 15.2f, 10.23f, 15.2f, 12f)
            close()
        }
    }.build()

    val Favorites: ImageVector = ImageVector.Builder(
        name = "BeamBottomNavFavorites",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(12f, 4.2f)
            lineTo(14.35f, 8.95f)
            lineTo(19.6f, 9.72f)
            lineTo(15.8f, 13.42f)
            lineTo(16.7f, 18.65f)
            lineTo(12f, 16.18f)
            lineTo(7.3f, 18.65f)
            lineTo(8.2f, 13.42f)
            lineTo(4.4f, 9.72f)
            lineTo(9.65f, 8.95f)
            lineTo(12f, 4.2f)
            close()
        }
    }.build()

    val Settings: ImageVector = ImageVector.Builder(
        name = "BeamBottomNavSettings",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f
        ) {
            moveTo(15.5f, 12f)
            curveTo(15.5f, 13.93f, 13.93f, 15.5f, 12f, 15.5f)
            curveTo(10.07f, 15.5f, 8.5f, 13.93f, 8.5f, 12f)
            curveTo(8.5f, 10.07f, 10.07f, 8.5f, 12f, 8.5f)
            curveTo(13.93f, 8.5f, 15.5f, 10.07f, 15.5f, 12f)
            close()
        }
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.4f,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(19f, 12f)
            curveTo(19f, 11.6f, 18.97f, 11.2f, 18.9f, 10.8f)
            lineTo(20.9f, 9.3f)
            lineTo(18.9f, 5.8f)
            lineTo(16.5f, 6.8f)
            curveTo(15.9f, 6.35f, 15.23f, 5.98f, 14.5f, 5.7f)
            lineTo(14.2f, 3f)
            horizontalLineTo(9.8f)
            lineTo(9.5f, 5.7f)
            curveTo(8.77f, 5.98f, 8.1f, 6.35f, 7.5f, 6.8f)
            lineTo(5.1f, 5.8f)
            lineTo(3.1f, 9.3f)
            lineTo(5.1f, 10.8f)
            curveTo(5.03f, 11.2f, 5f, 11.6f, 5f, 12f)
            curveTo(5f, 12.4f, 5.03f, 12.8f, 5.1f, 13.2f)
            lineTo(3.1f, 14.7f)
            lineTo(5.1f, 18.2f)
            lineTo(7.5f, 17.2f)
            curveTo(8.1f, 17.65f, 8.77f, 18.02f, 9.5f, 18.3f)
            lineTo(9.8f, 21f)
            horizontalLineTo(14.2f)
            lineTo(14.5f, 18.3f)
            curveTo(15.23f, 18.02f, 15.9f, 17.65f, 16.5f, 17.2f)
            lineTo(18.9f, 18.2f)
            lineTo(20.9f, 14.7f)
            lineTo(18.9f, 13.2f)
            curveTo(18.97f, 12.8f, 19f, 12.4f, 19f, 12f)
            close()
        }
    }.build()
}
