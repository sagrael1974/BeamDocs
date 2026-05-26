package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Layout, shape, and surface tokens for BeamDocs UI.
 * Baseline described in `BeamDocs_Project_Memory.md` and Implementation Plan.
 */
object BeamRadius {
    val xs = 6.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val sheet = 24.dp
    val pill = 999.dp
}

object BeamElevation {
    val none = 0.dp
    val raised = 2.dp
    val floating = 6.dp
    val modal = 8.dp
}

object BeamSurface {
    val background: Color
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.colorScheme.background

    val surface: Color
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.colorScheme.surface

    val surfaceRaised: Color
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.colorScheme.surfaceVariant

    val surfaceFloating: Color
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.colorScheme.surfaceVariant // Using surfaceVariant as fallback for floating

    val surfacePressed: Color
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.colorScheme.outlineVariant

    val borderSubtle: Color
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.colorScheme.outlineVariant
}

object BeamType {
    val screenTitle: TextStyle
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.typography.headlineLarge

    val sectionTitle: TextStyle
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.typography.titleLarge

    val cardTitle: TextStyle
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.typography.titleMedium

    val cardMeta: TextStyle
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.typography.bodyMedium

    val chipLabel: TextStyle
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.typography.labelLarge

    val buttonLabel: TextStyle
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.typography.labelLarge

    val actionLabel: TextStyle
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.typography.labelLarge

    val statusLabel: TextStyle
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.typography.labelMedium

    val supportingText: TextStyle
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.typography.bodyMedium

    val caption: TextStyle
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.typography.labelMedium
}

object BeamSemanticColors {
    val success: Color = SuccessGreen
    val warning: Color = WarningAmber
    val destructive: Color = ErrorRed
    val info: Color = Teal400
    val premium: Color = WarningAmber
    val signature: Color = Teal600
    val ocrProcessing: Color = Teal400
    val ocrFailed: Color = ErrorRed
}

enum class DensityMode {
    Compact,
    Comfortable
}

object BeamUi {
    enum class WidthClass {
        Compact,
        Medium,
        Expanded
    }

    @Immutable
    data class LayoutMetrics(
        val widthClass: WidthClass,
        val densityMode: DensityMode,
        val screenPaddingHorizontal: Dp,
        val contentMaxWidth: Dp,
        val sectionSpacing: Dp,
        val itemSpacing: Dp,
        val cardSpacing: Dp,
        val thumbnailSize: Dp
    )

    // Spacing
    val space4 = 4.dp
    val space8 = 8.dp
    val space12 = 12.dp
    val space16 = 16.dp
    val space20 = 20.dp
    val space24 = 24.dp
    val space32 = 32.dp
    val space40 = 40.dp
    val space48 = 48.dp

    // Touch Targets
    val minTouchTarget = 48.dp

    // Padding
    val compactPadding = 16.dp
    val mediumPadding = 24.dp
    val expandedPadding = 32.dp

    // Max Width
    val maxContentWidthMedium = 720.dp
    val maxContentWidthExpanded = 840.dp

    // Thumbnail Sizes
    val thumbnailCompact = 64.dp
    val thumbnailMedium = 72.dp
    val thumbnailDetail = 120.dp // Explicitly larger for detail screen

    // Legacy variables that might still be used temporarily during refactor
    val iconSm = 16.dp
    val iconMd = 20.dp
    val iconLg = 24.dp
    val buttonHeight = 52.dp
    val inputHeight = 56.dp
    val sheetTopRadius = 24.dp

    // Design token extensions for accessibility & standard layouts
    val compactSpacing = 16.dp
    val chipHeight = 36.dp // Visual chip height. Touch target remains min 48.dp
    val listRowMinHeight = 56.dp
    val fabPadding = 16.dp
    val statusChipHeight = 28.dp
    val actionTileMinHeight = 64.dp
    val actionIconContainer = 44.dp
    val thumbnailSize = 64.dp

    fun layoutFor(width: Dp): LayoutMetrics {
        return when {
            width >= 840.dp -> LayoutMetrics(
                widthClass = WidthClass.Expanded,
                densityMode = DensityMode.Comfortable,
                screenPaddingHorizontal = expandedPadding,
                contentMaxWidth = maxContentWidthExpanded,
                sectionSpacing = space32,
                itemSpacing = space16,
                cardSpacing = space12,
                thumbnailSize = thumbnailMedium
            )
            width >= 600.dp -> LayoutMetrics(
                widthClass = WidthClass.Medium,
                densityMode = DensityMode.Comfortable,
                screenPaddingHorizontal = mediumPadding,
                contentMaxWidth = maxContentWidthMedium,
                sectionSpacing = space24,
                itemSpacing = space16,
                cardSpacing = space12,
                thumbnailSize = thumbnailMedium
            )
            else -> LayoutMetrics(
                widthClass = WidthClass.Compact,
                densityMode = DensityMode.Compact,
                screenPaddingHorizontal = compactPadding,
                contentMaxWidth = Dp.Infinity,
                sectionSpacing = space24,
                itemSpacing = space12,
                cardSpacing = space8,
                thumbnailSize = thumbnailCompact
            )
        }
    }
}
