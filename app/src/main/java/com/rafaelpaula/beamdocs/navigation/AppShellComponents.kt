package com.rafaelpaula.beamdocs.navigation

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.core.ui.R as CoreUiR
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamPalette
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
internal fun BeamDocsBottomNavigation(
    currentRoute: String?,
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
                    BeamSurface.bottomNavigationContainer.copy(
                        alpha = if (palette.isDark) 0.86f else 0.80f
                    ),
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
                bottomDestinations.forEach { destination ->
                    BeamDocsBottomNavigationItem(
                        destination = destination,
                        selected = currentRoute == destination.route,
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
    visuals: BottomNavVisuals,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val contentColor = if (selected) visuals.selectedContentColor else palette.bottomNavContent
    val selectedShape = RoundedCornerShape(BeamRadius.md)
    Column(
        modifier = modifier
            .fillMaxHeight()
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.Tab
            )
            .padding(vertical = BeamUi.space6),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Column(
            modifier = Modifier
                .width(BeamUi.bottomNavSelectedItemWidth)
                .height(BeamUi.bottomNavSelectedItemHeight)
                .clip(selectedShape)
                .background(if (selected) visuals.selectedContainerColor else Color.Transparent)
                .then(
                    if (selected) {
                        Modifier.border(
                            BorderStroke(
                                BeamUi.borderHairline,
                                visuals.selectedBorderColor
                            ),
                            selectedShape
                        )
                    } else {
                        Modifier
                    }
                )
                .padding(horizontal = BeamUi.space6, vertical = BeamUi.space4),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
        ) {
            Icon(
                imageVector = destination.icon,
                contentDescription = stringResource(destination.labelRes),
                tint = contentColor,
                modifier = Modifier.size(BeamUi.iconMd)
            )
            Text(
                text = stringResource(destination.labelRes),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun BeamDocsScanFab(
    onClick: () -> Unit,
    onImportPdfClick: () -> Unit,
    showCoachMark: Boolean,
    onCoachMarkDismiss: () -> Unit,
    pulse: Boolean,
    scanEmphasis: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val visuals = bottomNavVisuals(palette = palette, scanEmphasis = scanEmphasis)
    val pulseProgress = if (pulse) {
        val transition = rememberInfiniteTransition(label = "bottom_scan_pulse")
        val progress by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1800),
                repeatMode = RepeatMode.Restart
            ),
            label = "bottom_scan_pulse_progress"
        )
        progress
    } else {
        0f
    }
    val ringAlpha = (1f - pulseProgress).coerceIn(0f, 1f)
    val scanLabel = stringResource(R.string.scan_signature)
    val importLabel = stringResource(R.string.import_pdf)
    val coachTitle = stringResource(R.string.scan_fab_coach_title)
    val coachBody = stringResource(R.string.scan_fab_coach_body)
    var menuExpanded by remember { mutableStateOf(false) }
    val openImportMenu = {
        onCoachMarkDismiss()
        menuExpanded = true
    }
    val launchImport = {
        menuExpanded = false
        onCoachMarkDismiss()
        onImportPdfClick()
    }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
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
        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            modifier = Modifier.widthIn(min = 196.dp)
        ) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = importLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.PictureAsPdf,
                        contentDescription = null
                    )
                },
                onClick = launchImport
            )
        }
        if (pulse) {
            Box(
                modifier = Modifier
                    .size(visuals.scanSize + BeamUi.space16)
                    .graphicsLayer {
                        alpha = 0.16f * ringAlpha
                        scaleX = 1f + pulseProgress * 0.18f
                        scaleY = 1f + pulseProgress * 0.18f
                    }
                    .border(
                        width = 2.dp,
                        color = palette.bottomNavScanBottom,
                        shape = CircleShape
                    )
            )
        }
        Box(
            modifier = Modifier
                .size(visuals.scanSize + BeamUi.bottomNavScanHalo * 2)
                .shadow(BeamElevation.floating, CircleShape, clip = false),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(visuals.scanSize + BeamUi.bottomNavScanHalo * 2)
                    .clip(CircleShape)
                    .background(palette.bottomNavScanHalo)
            )
            Column(
                modifier = Modifier
                    .size(visuals.scanSize)
                    .clip(CircleShape)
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
                        onClick = onClick,
                        onLongClick = openImportMenu
                    )
                    .semantics {
                        role = Role.Button
                        contentDescription = scanLabel
                        customActions = listOf(
                            CustomAccessibilityAction(importLabel) {
                                launchImport()
                                true
                            }
                        )
                    }
                    .padding(top = BeamUi.space6, bottom = BeamUi.space8),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(contentAlignment = Alignment.TopEnd) {
                    Icon(
                        imageVector = BeamBottomNavIcons.Scan,
                        contentDescription = null,
                        tint = palette.bottomNavScanContent,
                        modifier = Modifier.size(BeamUi.iconMd)
                    )
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .offset(x = 2.dp, y = (-2).dp)
                            .clip(CircleShape)
                            .background(palette.bottomNavScanContent.copy(alpha = 0.82f))
                    )
                }
                Text(
                    text = scanLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.bottomNavScanContent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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
            scanEmphasis = true,
            selectedContainerColor = palette.bottomNavSelectedContainer.copy(
                alpha = if (palette.isDark) 0.58f else 0.38f
            ),
            selectedContentColor = palette.bottomNavSelectedContent.copy(
                alpha = if (palette.isDark) 0.88f else 0.80f
            ),
            selectedBorderColor = palette.bottomNavSelectedContent.copy(
                alpha = if (palette.isDark) 0.16f else 0.10f
            ),
            scanSize = BeamUi.bottomNavScanSize,
            scanTopColor = palette.bottomNavScanTop.copy(
                alpha = if (palette.isDark) 0.88f else 0.82f
            ),
            scanBottomColor = palette.bottomNavScanBottom.copy(
                alpha = if (palette.isDark) 0.90f else 0.84f
            )
        )
    } else {
        BottomNavVisuals(
            scanEmphasis = false,
            selectedContainerColor = palette.bottomNavSelectedContainer.copy(
                alpha = if (palette.isDark) 0.34f else 0.22f
            ),
            selectedContentColor = palette.bottomNavSelectedContent.copy(
                alpha = if (palette.isDark) 0.72f else 0.64f
            ),
            selectedBorderColor = palette.bottomNavSelectedContent.copy(
                alpha = if (palette.isDark) 0.08f else 0.06f
            ),
            scanSize = 52.dp,
            scanTopColor = palette.bottomNavScanTop.copy(
                alpha = if (palette.isDark) 0.58f else 0.50f
            ),
            scanBottomColor = palette.bottomNavScanBottom.copy(
                alpha = if (palette.isDark) 0.62f else 0.54f
            )
        )
    }

private data class BottomNavVisuals(
    val scanEmphasis: Boolean,
    val selectedContainerColor: Color,
    val selectedContentColor: Color,
    val selectedBorderColor: Color,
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
    BottomDestination(Routes.SETTINGS, CoreUiR.string.settings, BeamBottomNavIcons.Settings)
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
