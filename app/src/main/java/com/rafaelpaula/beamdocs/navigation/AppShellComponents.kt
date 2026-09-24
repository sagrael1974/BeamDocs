package com.rafaelpaula.beamdocs.navigation

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.rafaelpaula.beamdocs.core.ui.R as CoreUiR
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamPalette
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * Navigation, scan and import callbacks the bottom shell forwards. Grouped so
 * the shell slot and the Scan action do not each carry them as loose parameters.
 */
internal data class BottomNavActions(
    val onDestinationClick: (String) -> Unit,
    val onScanClick: () -> Unit,
    val onImportPdfClick: () -> Unit
)

/**
 * The normal bottom-shell layer: the four labelled tabs. It draws no surface of its own;
 * [BottomShellSlot] paints the band behind it, and Scan floats above it on its own.
 */
@Composable
internal fun BeamDocsBottomNavigation(
    selectedDestination: BottomDestination?,
    onDestinationClick: (String) -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    BottomNavTabs(
        selectedDestination = selectedDestination,
        onDestinationClick = onDestinationClick,
        visuals = bottomNavVisuals(palette = BeamColors.current),
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = BeamUi.space12,
                top = BeamUi.space8,
                end = BeamUi.space12,
                bottom = BeamUi.space4
            )
    )
}

internal fun bottomNavVisuals(palette: BeamPalette): BottomNavVisuals =
    BottomNavVisuals(
        selectedContainerColor = palette.bottomNavSelectedContainer,
        selectedContentColor = palette.bottomNavSelectedContent,
        inactiveContentColor = palette.bottomNavContent,
        scanContainerColor = palette.bottomNavScanTop
    )

internal data class BottomNavVisuals(
    val selectedContainerColor: Color,
    val selectedContentColor: Color,
    val inactiveContentColor: Color,
    val scanContainerColor: Color
)

internal val bottomDestinations = listOf(
    BottomDestination.Start,
    BottomDestination.Folders,
    BottomDestination.Favorites,
    BottomDestination.Settings
)

internal val BottomDestination.labelRes: Int
    get() = when (this) {
        BottomDestination.Start -> CoreUiR.string.bottom_nav_home
        BottomDestination.Folders -> CoreUiR.string.folders
        BottomDestination.Favorites -> CoreUiR.string.favorites
        BottomDestination.Settings -> CoreUiR.string.settings
    }

internal val BottomDestination.icon: ImageVector
    get() = when (this) {
        BottomDestination.Start -> BeamIcons.Home
        BottomDestination.Folders -> BeamIcons.Folder
        BottomDestination.Favorites -> BeamIcons.Favorite
        BottomDestination.Settings -> BeamIcons.Settings
    }

internal val BottomDestination.activeIcon: ImageVector
    get() = when (this) {
        BottomDestination.Start -> BeamIcons.HomeActive
        BottomDestination.Folders -> BeamIcons.FolderSelectedActive
        BottomDestination.Favorites -> BeamIcons.FavoriteActive
        BottomDestination.Settings -> BeamIcons.SettingsActive
    }
