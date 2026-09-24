package com.rafaelpaula.beamdocs.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import com.rafaelpaula.beamdocs.core.ui.R as CoreUiR
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamPalette
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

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

/**
 * The normal bottom-shell layer: the right-aligned Scan row above the four labelled tabs. It draws
 * no surface of its own; [BottomShellSlot] paints the full-width band behind the tabs from the
 * height reported through [onTabsHeightChanged].
 */
@Composable
internal fun BeamDocsBottomNavigation(
    selectedDestination: BottomDestination?,
    actions: BottomNavActions,
    gating: BottomNavGating = BottomNavGating(),
    importMenuDismissKey: Any? = Unit,
    onTabsHeightChanged: (Int) -> Unit = {},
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
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = BeamUi.space12,
                top = BeamUi.space8,
                end = BeamUi.space12,
                bottom = NavigationBandBelowTabs
            ),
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
            // Settings and the first-start Home welcome carry no Scan. Keep
            // its slot so the navigation bar stays at the same height on
            // every tab instead of jumping when one of them is selected.
            Spacer(Modifier.height(BeamUi.bottomNavScanActionHeight))
        }
        BottomNavTabs(
            selectedDestination = selectedDestination,
            onDestinationClick = actions.onDestinationClick,
            visuals = visuals,
            enabled = gating.enabled,
            modifier = Modifier.onSizeChanged { onTabsHeightChanged(it.height) }
        )
    }
}

private fun bottomNavVisuals(palette: BeamPalette): BottomNavVisuals =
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
