package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified

/**
 * Layout, shape, and surface tokens for BeamDocs UI.
 * Baseline described in `BeamDocs_Project_Memory.md` and Implementation Plan.
 */
object BeamRadius {
    val xs = 6.dp
    val sm = 8.dp
    val compactAction = 10.dp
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
        get() = BeamColors.current.surfaceRaised

    val bottomNavigationContainer: Color
        @Composable
        @ReadOnlyComposable
        get() = BeamColors.current.bottomNavContainer

    val surfacePressed: Color
        @Composable
        @ReadOnlyComposable
        get() = BeamColors.current.pressedSurface

    val selectedSurface: Color
        @Composable
        @ReadOnlyComposable
        get() = BeamColors.current.selectedSurface

    val focusedBorder: Color
        @Composable
        @ReadOnlyComposable
        get() = BeamColors.current.focusedBorder

    val borderSubtle: Color
        @Composable
        @ReadOnlyComposable
        get() = BeamColors.current.borderSoft
}

@Immutable
data class BeamStateLayerColors(
    val pressedContainer: Color,
    val selectedContainer: Color,
    val focusedBorder: Color,
    val disabledContent: Color,
    val selectedBorder: Color,
    val featuredBorder: Color,
    val primaryRestingContainer: Color,
    val primaryHoveredContainer: Color,
    val primaryBorder: Color,
    val neutralBorder: Color,
    val faintBorder: Color,
    val secondaryContent: Color,
    val tertiaryContent: Color,
    val secondaryMeta: Color,
    val tertiaryMeta: Color
)

object BeamStateLayer {
    val current: BeamStateLayerColors
        @Composable
        @ReadOnlyComposable
        get() {
            val palette = BeamColors.current
            return BeamStateLayerColors(
                pressedContainer = palette.pressedSurface,
                selectedContainer = palette.selectedSurface,
                focusedBorder = palette.focusedBorder,
                disabledContent = palette.disabledContent,
                selectedBorder = palette.primary.copy(alpha = if (palette.isDark) 0.58f else 0.42f),
                featuredBorder = palette.primary.copy(alpha = if (palette.isDark) 0.42f else 0.32f),
                primaryRestingContainer = palette.surfaceMuted.copy(alpha = if (palette.isDark) 0.42f else 0.54f),
                primaryHoveredContainer = palette.surfaceMuted.copy(alpha = if (palette.isDark) 0.58f else 0.70f),
                primaryBorder = palette.borderSoft.copy(alpha = if (palette.isDark) 0.54f else 0.42f),
                neutralBorder = palette.borderSoft.copy(alpha = if (palette.isDark) 0.36f else 0.24f),
                faintBorder = palette.borderSoft.copy(alpha = if (palette.isDark) 0.28f else 0.18f),
                secondaryContent = palette.textSub.copy(alpha = if (palette.isDark) 0.76f else 0.68f),
                tertiaryContent = palette.textSub.copy(alpha = if (palette.isDark) 0.60f else 0.52f),
                secondaryMeta = palette.textSub.copy(alpha = if (palette.isDark) 0.82f else 0.74f),
                tertiaryMeta = palette.textSub.copy(alpha = if (palette.isDark) 0.60f else 0.52f)
            )
        }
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
    val info: Color = InfoBlue
    val premium: Color = WarningAmber
    val signature: Color = Teal600
    val favorite: Color = FavoriteLight
    val ocrProcessing: Color = ProcessingLight
    val ocrFailed: Color = ErrorRed
}

@Immutable
data class BeamPalette(
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val surfaceVar: Color,
    val surfaceRaised: Color,
    val surfaceMuted: Color,
    val borderSoft: Color,
    val outlineStrong: Color,
    val text: Color,
    val textSub: Color,
    val textMuted: Color,
    val textTertiary: Color,
    val primary: Color,
    val primaryPressed: Color,
    val onPrimary: Color,
    val primaryCont: Color,
    val onPrimaryCont: Color,
    val selectedSurface: Color,
    val pressedSurface: Color,
    val focusedBorder: Color,
    val fabContainer: Color,
    val fabContent: Color,
    val success: Color,
    val successCont: Color,
    val processing: Color,
    val processingCont: Color,
    val favorite: Color,
    val favoriteCont: Color,
    val accent: Color,
    val accentCont: Color,
    val premium: Color,
    val premiumCont: Color,
    val onPremium: Color,
    val danger: Color,
    val dangerCont: Color,
    val previewOverlay: Color,
    val onPreviewOverlay: Color,
    val actionDefaultContainer: Color,
    val actionEmphasizedContainer: Color,
    val actionDestructiveContainer: Color,
    val documentPillContainer: Color,
    val documentPillBorder: Color,
    val folderChipContainer: Color,
    val folderChipContent: Color,
    val documentThumbnailBorder: Color,
    val badgePendingContainer: Color,
    val badgePendingContent: Color,
    val badgePdfContainer: Color,
    val badgePdfContent: Color,
    val badgeDeadlineContainer: Color,
    val badgeDeadlineContent: Color,
    val overdueContainer: Color,
    val overdueContent: Color,
    val overdueBorder: Color,
    val badgeSuccessContainer: Color,
    val badgeSuccessContent: Color,
    val badgeProcessingContainer: Color,
    val badgeProcessingContent: Color,
    val badgeFavoriteContainer: Color,
    val badgeFavoriteContent: Color,
    val badgeErrorContainer: Color,
    val badgeErrorContent: Color,
    val compactBadgeBorder: Color,
    val compactBadgeContent: Color,
    val smartSuggestionBorder: Color,
    val premiumBorder: Color,
    val disabledContent: Color,
    val bottomNavContainer: Color,
    val bottomNavBorder: Color,
    val bottomNavContent: Color,
    val bottomNavSelectedContainer: Color,
    val bottomNavSelectedContent: Color,
    val bottomNavScanTop: Color,
    val bottomNavScanBottom: Color,
    val bottomNavScanContent: Color,
    val bottomNavScanHalo: Color
)

object BeamColors {
    val current: BeamPalette
        @Composable
        @ReadOnlyComposable
        get() {
            val scheme = MaterialTheme.colorScheme
            val isDark = scheme.surface.luminance() < 0.5f
            return if (isDark) {
                BeamPalette(
                    isDark = true,
                    bg = BackgroundDark,
                    surface = SurfaceDark,
                    surfaceVar = SurfaceAltDark,
                    surfaceRaised = SurfaceRaisedDark,
                    surfaceMuted = SurfaceMutedDark,
                    borderSoft = BorderSoftDark,
                    outlineStrong = OutlineStrongDark,
                    text = OnSurfaceDark,
                    textSub = TextSubDark,
                    textMuted = TextMutedDark,
                    textTertiary = TextTertiaryDark,
                    primary = PrimaryDark,
                    primaryPressed = PrimaryPressedDark,
                    onPrimary = OnPrimaryDark,
                    primaryCont = SelectedContainerDark,
                    onPrimaryCont = OnSelectedContainerDark,
                    selectedSurface = SelectedSurfaceDark,
                    pressedSurface = PressedSurfaceDark,
                    focusedBorder = FocusedBorderDark,
                    fabContainer = FabContainerDark,
                    fabContent = FabContentDark,
                    success = SuccessDark,
                    successCont = SuccessDark.copy(alpha = 0.18f),
                    processing = ProcessingDark,
                    processingCont = ProcessingContainerDark,
                    favorite = FavoriteDark,
                    favoriteCont = FavoriteContainerDark,
                    accent = AccentDark,
                    accentCont = AccentContainerDark,
                    premium = PremiumDark,
                    premiumCont = PremiumDark.copy(alpha = 0.18f),
                    onPremium = Color(0xFF003733),
                    danger = ErrorDark,
                    dangerCont = ErrorContainerDark,
                    previewOverlay = PreviewOverlayBase.copy(alpha = 0.65f),
                    onPreviewOverlay = Color.White,
                    actionDefaultContainer = SurfaceAltDark,
                    actionEmphasizedContainer = SelectedContainerDark,
                    actionDestructiveContainer = ErrorDark.copy(alpha = 0.18f),
                    documentPillContainer = Color.Transparent,
                    documentPillBorder = BorderSoftDark,
                    folderChipContainer = FolderChipContainerDark,
                    folderChipContent = FolderChipContentDark,
                    documentThumbnailBorder = DocumentThumbnailBorderDark,
                    badgePendingContainer = BadgePendingContainerDark,
                    badgePendingContent = BadgePendingContentDark,
                    badgePdfContainer = BadgePdfContainerDark,
                    badgePdfContent = BadgePdfContentDark,
                    badgeDeadlineContainer = BadgeDeadlineContainerDark,
                    badgeDeadlineContent = BadgeDeadlineContentDark,
                    overdueContainer = OverdueContainerDark,
                    overdueContent = OverdueContentDark,
                    overdueBorder = OverdueBorderDark,
                    badgeSuccessContainer = BadgeSuccessContainerDark,
                    badgeSuccessContent = BadgeSuccessContentDark,
                    badgeProcessingContainer = BadgeProcessingContainerDark,
                    badgeProcessingContent = BadgeProcessingContentDark,
                    badgeFavoriteContainer = BadgeFavoriteContainerDark,
                    badgeFavoriteContent = BadgeFavoriteContentDark,
                    badgeErrorContainer = BadgeErrorContainerDark,
                    badgeErrorContent = BadgeErrorContentDark,
                    compactBadgeBorder = OutlineStrongDark,
                    compactBadgeContent = OnSelectedContainerDark,
                    smartSuggestionBorder = OutlineStrongDark,
                    premiumBorder = PremiumDark.copy(alpha = 0.2f),
                    disabledContent = OnSurfaceDark.copy(alpha = 0.38f),
                    bottomNavContainer = BottomNavContainerDark,
                    bottomNavBorder = BottomNavBorderDark,
                    bottomNavContent = BottomNavContentDark,
                    bottomNavSelectedContainer = BottomNavSelectedContainerDark,
                    bottomNavSelectedContent = BottomNavSelectedContentDark,
                    bottomNavScanTop = BottomNavScanTopDark,
                    bottomNavScanBottom = BottomNavScanBottomDark,
                    bottomNavScanContent = BottomNavScanContentDark,
                    bottomNavScanHalo = BottomNavScanHaloDark
                )
            } else {
                BeamPalette(
                    isDark = false,
                    bg = BackgroundLight,
                    surface = SurfaceLight,
                    surfaceVar = SurfaceAltLight,
                    surfaceRaised = SurfaceRaisedLight,
                    surfaceMuted = SurfaceMutedLight,
                    borderSoft = BorderSoftLight,
                    outlineStrong = OutlineStrongLight,
                    text = OnSurfaceLight,
                    textSub = TextSubLight,
                    textMuted = TextMutedLight,
                    textTertiary = TextTertiaryLight,
                    primary = PrimaryLight,
                    primaryPressed = PrimaryPressedLight,
                    onPrimary = OnPrimaryLight,
                    primaryCont = SelectedContainerLight,
                    onPrimaryCont = OnSelectedContainerLight,
                    selectedSurface = SelectedSurfaceLight,
                    pressedSurface = PressedSurfaceLight,
                    focusedBorder = FocusedBorderLight,
                    fabContainer = FabContainerLight,
                    fabContent = FabContentLight,
                    success = SuccessLight,
                    successCont = SuccessContainerLight,
                    processing = ProcessingLight,
                    processingCont = ProcessingContainerLight,
                    favorite = FavoriteLight,
                    favoriteCont = FavoriteContainerLight,
                    accent = AccentLight,
                    accentCont = AccentContainerLight,
                    premium = PremiumLight,
                    premiumCont = PremiumContainerLight,
                    onPremium = PremiumTextLight,
                    danger = ErrorLight,
                    dangerCont = ErrorContainerLight,
                    previewOverlay = PreviewOverlayBase.copy(alpha = 0.65f),
                    onPreviewOverlay = Color.White,
                    actionDefaultContainer = SurfaceMutedLight,
                    actionEmphasizedContainer = SelectedContainerLight,
                    actionDestructiveContainer = ErrorContainerLight.copy(alpha = 0.6f),
                    documentPillContainer = DocumentPillContainerLight,
                    documentPillBorder = DocumentPillBorderLight,
                    folderChipContainer = FolderChipContainerLight,
                    folderChipContent = FolderChipContentLight,
                    documentThumbnailBorder = DocumentThumbnailBorderLight,
                    badgePendingContainer = BadgePendingContainerLight,
                    badgePendingContent = BadgePendingContentLight,
                    badgePdfContainer = BadgePdfContainerLight,
                    badgePdfContent = BadgePdfContentLight,
                    badgeDeadlineContainer = BadgeDeadlineContainerLight,
                    badgeDeadlineContent = BadgeDeadlineContentLight,
                    overdueContainer = OverdueContainerLight,
                    overdueContent = OverdueContentLight,
                    overdueBorder = OverdueBorderLight,
                    badgeSuccessContainer = BadgeSuccessContainerLight,
                    badgeSuccessContent = BadgeSuccessContentLight,
                    badgeProcessingContainer = BadgeProcessingContainerLight,
                    badgeProcessingContent = BadgeProcessingContentLight,
                    badgeFavoriteContainer = BadgeFavoriteContainerLight,
                    badgeFavoriteContent = BadgeFavoriteContentLight,
                    badgeErrorContainer = BadgeErrorContainerLight,
                    badgeErrorContent = BadgeErrorContentLight,
                    compactBadgeBorder = OutlineStrongLight,
                    compactBadgeContent = PrimaryLight,
                    smartSuggestionBorder = OutlineLight,
                    premiumBorder = PremiumLight.copy(alpha = 0.2f),
                    disabledContent = OnSurfaceLight.copy(alpha = 0.38f),
                    bottomNavContainer = BottomNavContainerLight,
                    bottomNavBorder = BottomNavBorderLight,
                    bottomNavContent = BottomNavContentLight,
                    bottomNavSelectedContainer = BottomNavSelectedContainerLight,
                    bottomNavSelectedContent = BottomNavSelectedContentLight,
                    bottomNavScanTop = BottomNavScanTopLight,
                    bottomNavScanBottom = BottomNavScanBottomLight,
                    bottomNavScanContent = BottomNavScanContentLight,
                    bottomNavScanHalo = BottomNavScanHaloLight
                )
            }
        }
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
        val adaptivePolicy: AdaptivePolicy,
        val screenPaddingHorizontal: Dp,
        val contentMaxWidth: Dp,
        val sectionSpacing: Dp,
        val itemSpacing: Dp,
        val cardSpacing: Dp,
        val thumbnailSize: Dp
    )

    @Immutable
    data class AdaptivePolicy(
        val widthClass: WidthClass,
        val fontScale: Float,
        val isLargeFontScale: Boolean,
        val isVeryLargeFontScale: Boolean,
        val isExtremeFontScale: Boolean,
        val useSingleColumnActions: Boolean,
        val useStackedActionCta: Boolean,
        val allowFunctionalTextWrap: Boolean,
        val titleMaxLines: Int,
        val supportingMaxLines: Int,
        val useLargeTextRows: Boolean,
        val bottomBarContentPadding: Dp
    ) {
        fun actionColumns(
            actionCount: Int,
            preferredColumns: Int
        ): Int {
            val safePreferred = preferredColumns.coerceAtLeast(1)
            val columns = when {
                actionCount <= 1 -> 1
                useSingleColumnActions -> 1
                isLargeFontScale || widthClass == WidthClass.Compact -> 2
                widthClass == WidthClass.Medium -> safePreferred.coerceAtMost(3)
                else -> safePreferred
            }
            return columns.coerceIn(1, actionCount.coerceAtLeast(1))
        }
    }

    // Spacing
    val space4 = 4.dp
    val space6 = 6.dp
    val space8 = 8.dp
    val space10 = 10.dp
    val space12 = 12.dp
    val space16 = 16.dp
    val space20 = 20.dp
    val space24 = 24.dp
    val space32 = 32.dp
    val space40 = 40.dp
    val space48 = 48.dp
    val borderThin = 1.dp
    val borderHairline = 0.5.dp

    // Touch Targets
    val minTouchTarget = 48.dp

    // Padding
    val compactPadding = 16.dp
    val mediumPadding = 24.dp
    val expandedPadding = 32.dp

    // Max Width
    val maxContentWidthMedium = 720.dp
    val maxContentWidthExpanded = 840.dp
    val dialogMaxWidth = 420.dp

    // Thumbnail Sizes
    val thumbnailCompact = 64.dp
    val thumbnailMedium = 72.dp
    val thumbnailDetail = 120.dp // Explicitly larger for detail screen
    val documentRowMinHeight = 76.dp
    val documentChipIcon = 16.dp
    val documentMetadataItemMinHeight = 20.dp
    val compactBadgePaddingVertical = 1.dp
    val compactPillPaddingVertical = 2.dp
    val compactPillVisualHeight = 40.dp
    val searchIconButtonVisualSize = 40.dp
    val chipPaddingHorizontal = 10.dp
    val chipPaddingVertical = 6.dp
    val smartIconContainer = 32.dp
    val smartActionIcon = 13.dp
    val settingsProIconContainer = 48.dp
    val settingsProIconRadius = 14.dp
    val settingsProCtaMinHeight = 40.dp
    val smartHintCompactPaddingHorizontal = 10.dp
    val smartHintCompactPaddingVertical = 6.dp
    val smartHintCompactIconSize = 18.dp
    val smartHintCompactActionMinHeight = minTouchTarget
    val signaturePreviewWidth = 100.dp
    val signaturePreviewHeight = 64.dp
    val signaturePreviewPadding = 8.dp
    val signatureActionIconSize = 18.dp
    val signatureContentSpacing = 6.dp

    // Legacy variables that might still be used temporarily during refactor
    val iconSm = 16.dp
    val iconMd = 20.dp
    val iconLg = 24.dp
    val buttonHeight = 52.dp
    val inputHeight = 56.dp
    val sheetTopRadius = 24.dp
    val sheetHorizontalPadding = 20.dp
    val sheetVerticalPadding = 8.dp
    val sheetContentSpacing = 12.dp
    val sheetMaxHeight = 640.dp
    val bottomSheetBottomPadding = 28.dp
    val folderSheetListMaxHeight = 340.dp
    val dialogButtonRadius = BeamRadius.md

    // Design token extensions for accessibility & standard layouts
    val compactSpacing = 16.dp
    val chipHeight = 36.dp // Visual chip height. Touch target remains min 48.dp
    val listRowMinHeight = 56.dp
    val folderRowMinHeight = 72.dp
    val folderIconContainer = minTouchTarget
    val settingsRowMinHeight = 68.dp
    val settingsRowIconContainer = 42.dp
    val settingsRowVerticalPadding = 14.dp
    val largeTextRowMinHeight = 88.dp
    val smartCardLargeTextPadding = 16.dp
    val stickyBottomLargeTextPadding = 64.dp
    val documentRowLargeTextSpacing = 12.dp
    val settingsThemePreviewMinHeight = 116.dp
    val settingsThemePreviewHeight = 54.dp
    val settingsThemePreviewPadding = 8.dp
    val settingsThemePreviewItemSpacing = 6.dp
    val settingsThemePreviewLineSpacing = 5.dp
    val settingsThemePreviewDotSize = 18.dp
    val settingsThemePreviewLineHeight = 7.dp
    val settingsThemePreviewLineWidthShort = 30.dp
    val settingsThemePreviewLineWidthLong = 44.dp
    val fabPadding = 16.dp
    val fabMaxWidth = 320.dp
    val fabElevation = 3.dp
    val stickyBottomElevation = BeamElevation.modal
    val listBottomActionPadding = 140.dp
    val statusChipHeight = 28.dp
    val documentStatusChipPaddingVertical = 3.dp
    val documentCardSelectedBorderWidth = 1.5.dp
    val documentCardShadowElevation = 1.dp
    val documentCardThumbnailSize = 76.dp
    val documentCardVerticalPadding = space8
    val homeCardThumbnailSize = documentCardThumbnailSize
    val homeCardVerticalPadding = documentCardVerticalPadding
    val compactActionVisualHeight = space32
    val actionTileMinHeight = 64.dp
    val actionIconContainer = 44.dp
    val thumbnailSize = 64.dp
    val documentThumbnailMinSize = thumbnailCompact
    val documentThumbnailMaxSize = documentCardThumbnailSize
    val thumbnailRadius = BeamRadius.compactAction
    val documentTrailingActionIconSize = 22.dp
    val bottomNavShellHeight = 70.dp
    val bottomNavLargeTextShellHeight = 88.dp
    val bottomNavShellRadius = 18.dp
    val bottomNavNestedCornerRadius = bottomNavShellRadius - space6
    val bottomNavItemHeight = 50.dp
    val bottomNavSelectedItemWidth = 64.dp
    val bottomNavSelectedItemHeight = 48.dp
    val bottomNavSelectedIconScale = 1.15f
    val bottomNavScanSize = 58.dp
    val bottomNavScanHalo = 0.dp
    val topLevelNestedFabClearance = bottomNavScanSize + fabPadding + space24

    fun topLevelScrollableBottomPadding(adaptivePolicy: AdaptivePolicy): Dp =
        listBottomActionPadding + adaptivePolicy.bottomBarContentPadding

    object Preview {
        val documentDetailHeight = 340.dp
        val postScanHeight = 252.dp
        val legacyPdfHeight = 280.dp
    }

    fun layoutFor(
        width: Dp,
        height: Dp = Dp.Unspecified,
        fontScale: Float = 1f
    ): LayoutMetrics {
        val widthClass = widthClassFor(width)
        val adaptivePolicy = adaptivePolicyFor(
            width = width,
            height = height,
            fontScale = fontScale
        )
        return when {
            width >= 840.dp -> LayoutMetrics(
                widthClass = WidthClass.Expanded,
                densityMode = DensityMode.Comfortable,
                adaptivePolicy = adaptivePolicy,
                screenPaddingHorizontal = expandedPadding,
                contentMaxWidth = maxContentWidthExpanded,
                sectionSpacing = space32,
                itemSpacing = space16,
                cardSpacing = space12,
                thumbnailSize = documentCardThumbnailSize
            )
            width >= 600.dp -> LayoutMetrics(
                widthClass = WidthClass.Medium,
                densityMode = DensityMode.Comfortable,
                adaptivePolicy = adaptivePolicy,
                screenPaddingHorizontal = mediumPadding,
                contentMaxWidth = maxContentWidthMedium,
                sectionSpacing = space24,
                itemSpacing = space16,
                cardSpacing = space12,
                thumbnailSize = documentCardThumbnailSize
            )
            else -> LayoutMetrics(
                widthClass = WidthClass.Compact,
                densityMode = DensityMode.Compact,
                adaptivePolicy = adaptivePolicy,
                screenPaddingHorizontal = compactPadding,
                contentMaxWidth = Dp.Infinity,
                sectionSpacing = space24,
                itemSpacing = space12,
                cardSpacing = space12,
                thumbnailSize = documentCardThumbnailSize
            )
        }
    }

    fun adaptivePolicyFor(
        width: Dp,
        height: Dp = Dp.Unspecified,
        fontScale: Float = 1f
    ): AdaptivePolicy {
        val widthClass = widthClassFor(width)
        val isLargeFontScale = fontScale >= 1.3f
        val isVeryLargeFontScale = fontScale >= 1.7f
        val isExtremeFontScale = fontScale >= 2.0f
        val isVeryNarrow = width < 320.dp
        val isShortScreen = height.isSpecified && height < 680.dp
        val useSingleColumnActions = isVeryNarrow || isVeryLargeFontScale || (isLargeFontScale && isShortScreen)
        return AdaptivePolicy(
            widthClass = widthClass,
            fontScale = fontScale,
            isLargeFontScale = isLargeFontScale,
            isVeryLargeFontScale = isVeryLargeFontScale,
            isExtremeFontScale = isExtremeFontScale,
            useSingleColumnActions = useSingleColumnActions,
            useStackedActionCta = useSingleColumnActions || isVeryLargeFontScale,
            allowFunctionalTextWrap = isLargeFontScale,
            titleMaxLines = when {
                isExtremeFontScale -> 3
                isVeryLargeFontScale -> 2
                else -> 1
            },
            supportingMaxLines = when {
                isExtremeFontScale -> 4
                isVeryLargeFontScale -> 3
                isLargeFontScale -> 2
                else -> 1
            },
            useLargeTextRows = isVeryLargeFontScale,
            bottomBarContentPadding = when {
                isExtremeFontScale -> stickyBottomLargeTextPadding
                isVeryLargeFontScale -> space48
                isLargeFontScale -> space32
                else -> space24
            }
        )
    }

    private fun widthClassFor(width: Dp): WidthClass = when {
        width >= 840.dp -> WidthClass.Expanded
        width >= 600.dp -> WidthClass.Medium
        else -> WidthClass.Compact
    }
}
