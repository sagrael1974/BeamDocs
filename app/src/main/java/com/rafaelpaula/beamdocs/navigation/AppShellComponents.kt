package com.rafaelpaula.beamdocs.navigation

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.navigation.Routes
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
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = BeamDocsBottomNavMaxWidth)
                .height(BeamDocsBottomNavHeight),
            shape = RoundedCornerShape(BeamRadius.sheet),
            color = BeamSurface.bottomNavigationContainer,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            tonalElevation = BeamElevation.raised,
            shadowElevation = BeamElevation.floating,
            border = BorderStroke(BeamUi.borderHairline, BeamSurface.borderSubtle)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .padding(horizontal = BeamUi.space4),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                bottomDestinations.forEach { destination ->
                    BeamDocsBottomNavigationItem(
                        destination = destination,
                        selected = currentRoute == destination.route,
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
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val contentColor = if (selected) selectedContentColor(palette) else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = modifier
            .fillMaxHeight()
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.Tab
            )
            .padding(vertical = BeamUi.space8),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(BeamRadius.lg))
                .background(if (selected) palette.primaryCont else Color.Transparent)
                .padding(horizontal = BeamUi.space8, vertical = BeamUi.space4),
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
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun selectedContentColor(palette: BeamPalette) =
    if (palette.isDark) palette.onPrimaryCont else palette.primaryPressed

@Composable
internal fun BeamDocsScanFab(
    onClick: () -> Unit,
    pulse: Boolean,
    modifier: Modifier = Modifier
) {
    if (!pulse) {
        FloatingActionButton(
            onClick = onClick,
            modifier = modifier,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ) {
            Icon(
                imageVector = Icons.Default.CameraAlt,
                contentDescription = stringResource(R.string.scan_paper_document)
            )
        }
        return
    }

    val transition = rememberInfiniteTransition(label = "scan_fab_empty_pulse")
    val pulseProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800),
            repeatMode = RepeatMode.Restart
        ),
        label = "scan_fab_empty_pulse_progress"
    )
    val ringAlpha = (1f - pulseProgress).coerceIn(0f, 1f)

    Box(
        modifier = modifier.size(96.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(74.dp)
                .graphicsLayer {
                    alpha = 0.22f * ringAlpha
                    scaleX = 1f + pulseProgress * 0.34f
                    scaleY = 1f + pulseProgress * 0.34f
                }
                .border(
                    width = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(BeamRadius.pill)
                )
        )
        Box(
            modifier = Modifier
                .size(66.dp)
                .graphicsLayer {
                    alpha = 0.26f * ringAlpha
                    scaleX = 1f + pulseProgress * 0.18f
                    scaleY = 1f + pulseProgress * 0.18f
                }
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(BeamRadius.pill)
                )
        )
        FloatingActionButton(
            onClick = onClick,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ) {
            Icon(
                imageVector = Icons.Default.CameraAlt,
                contentDescription = stringResource(R.string.scan_paper_document)
            )
        }
    }
}

private val BeamDocsBottomNavHeight = 68.dp
private val BeamDocsBottomNavMaxWidth = 520.dp

private data class BottomDestination(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector
)

private val bottomDestinations = listOf(
    BottomDestination(Routes.DOCUMENTS, R.string.bottom_nav_home, Icons.Default.Home),
    BottomDestination(Routes.FOLDERS, R.string.folders, Icons.Default.Folder),
    BottomDestination(Routes.DOCUMENT_REMINDERS, R.string.reminders_screen_title, Icons.Default.Event),
    BottomDestination(Routes.SETTINGS, R.string.settings, Icons.Default.Settings)
)

internal val topLevelRoutes = bottomDestinations.map { it.route }.toSet()

internal val scanFabRoutes = setOf(
    Routes.DOCUMENTS,
    Routes.FOLDERS,
    Routes.DOCUMENT_REMINDERS
)
