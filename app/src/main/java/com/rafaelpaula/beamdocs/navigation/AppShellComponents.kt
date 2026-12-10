package com.rafaelpaula.beamdocs.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.rafaelpaula.beamdocs.core.ui.R as CoreUiR
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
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
 * The normal bottom-shell layer (Redesign B, slice 2.3a): the pill of four labelled tabs,
 * [BeamUi.shellEdgeMargin] from the sides and [BeamUi.shellBottomMargin] above the navigation-bar
 * inset. With Scan beside the pill ([ShellBarVariant.ScanBeside]) the layer holds Scan's room at the
 * end whether or not Scan is shown, so hiding Scan never moves the tabs; Scan itself is drawn by
 * the shell into that room ([shellScanPlacement]). The band behind the layer is the slot's.
 */
@Composable
internal fun BeamDocsBottomNavigation(
    selectedDestination: BottomDestination?,
    onDestinationClick: (String) -> Unit,
    variant: ShellBarVariant,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = BeamUi.shellEdgeMargin, end = BeamUi.shellEdgeMargin, bottom = BeamUi.shellBottomMargin),
        horizontalArrangement = Arrangement.spacedBy(BeamUi.shellBarFabGap),
        verticalAlignment = Alignment.Bottom
    ) {
        BottomNavTabs(
            selectedDestination = selectedDestination,
            onDestinationClick = onDestinationClick,
            variant = variant,
            enabled = enabled,
            modifier = Modifier.weight(1f)
        )
        if (variant == ShellBarVariant.ScanBeside) {
            Spacer(modifier = Modifier.size(BeamUi.shellScanFabSize))
        }
    }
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

/** The tabs the bar and the rail render, in [BottomDestination]'s declared order. */
internal val bottomDestinations: List<BottomDestination> = BottomDestination.entries

internal val BottomDestination.labelRes: Int
    get() = when (this) {
        BottomDestination.Start -> CoreUiR.string.bottom_nav_home
        BottomDestination.Folders -> CoreUiR.string.documents_header
        BottomDestination.DueDates -> CoreUiR.string.reminders_screen_title
        BottomDestination.Settings -> CoreUiR.string.options
    }

internal val BottomDestination.icon: ImageVector
    get() = when (this) {
        BottomDestination.Start -> BeamIcons.Home
        BottomDestination.Folders -> BeamIcons.Document
        BottomDestination.DueDates -> BeamIcons.DueDate
        BottomDestination.Settings -> BeamIcons.Settings
    }

/** The selected tab's icon: the same outline as [icon], drawn at the 2.0 stroke. No tab has a filled variant. */
internal val BottomDestination.activeIcon: ImageVector
    get() = when (this) {
        BottomDestination.Start -> BeamIcons.HomeActive
        BottomDestination.Folders -> BeamIcons.DocumentActive
        BottomDestination.DueDates -> BeamIcons.DueDateActive
        BottomDestination.Settings -> BeamIcons.SettingsActive
    }
