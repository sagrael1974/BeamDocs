package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified

/**
 * Layout, shape, and surface tokens for BeamDocs UI.
 * Baseline described in `BeamDocs_Project_Memory.md` and Implementation Plan.
 */
object BeamRadius {
    val sm = 8.dp
    val compactAction = 10.dp
    val md = 12.dp
    val lg = 16.dp
    val bottomShell = 18.dp
    val xl = 20.dp
    val sheet = 24.dp
    val pill = 999.dp
}

object BeamElevation {
    val none = 0.dp
    val subtle = 1.dp
    val raised = 2.dp
    val floating = 6.dp
    val modal = 8.dp
}

object BeamStateAlpha {
    const val DisabledContent = 0.38f
    const val DisabledContainer = 0.12f

    /**
     * How far the selected document card is blended from its resting surface
     * towards the Sage selection container. The checkbox and the selected
     * border carry the state; the fill only has to support them.
     */
    const val SelectedContainerSoftBlend = 0.5f
}

/**
 * Surface roles of the current theme. They read `MaterialTheme.colorScheme` and [BeamColors.current],
 * so they follow the design and mode the nearest theme provides, a screen's `BeamScreenTheme` included.
 */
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

    val borderSubtle: Color
        @Composable
        @ReadOnlyComposable
        get() = BeamColors.current.borderSoft

    /**
     * A group of rows read as one block: Foldery groups, the Settings sections and the Pro card.
     * Light mode is white with a soft outline and no shadow, so the block keeps its edge against
     * the canvas; dark mode keeps its tonal `surfaceLow` fill and draws no outline.
     */
    val groupContainer: Color
        @Composable
        @ReadOnlyComposable
        get() = BeamColors.current.let { palette ->
            if (palette.isDark) palette.surfaceLow else palette.surface
        }

    /**
     * A fill inside a group row (a folder icon tile, a loading placeholder, the swipe
     * reveal): one step above [groupContainer] in both themes. `surfaceMuted` is the
     * group fill itself in dark mode, so anything drawn with it inside a group vanished.
     */
    val groupInset: Color
        @Composable
        @ReadOnlyComposable
        get() = BeamColors.current.let { palette ->
            if (palette.isDark) palette.surface else palette.surfaceLow
        }

    /**
     * The track of a segmented switch on a group card (the theme choice on Opcje): `surfaceLow` in
     * light, the page background in dark, where `surfaceLow` is the card itself and the track vanished.
     */
    val groupTrack: Color
        @Composable
        @ReadOnlyComposable
        get() = BeamColors.current.let { palette ->
            if (palette.isDark) palette.bg else palette.surfaceLow
        }

    val groupBorderColor: Color
        @Composable
        @ReadOnlyComposable
        get() = BeamColors.current.let { palette ->
            if (palette.isDark) Color.Transparent else palette.borderSoft
        }

    val groupBorderWidth: Dp
        @Composable
        @ReadOnlyComposable
        get() = if (BeamColors.current.isDark) 0.dp else BeamUi.borderHairline

    /**
     * The group outline, or null where none is drawn. Consumers take this instead of building a
     * stroke from the width: `Modifier.border` reads a `0.dp` width as `Dp.Hairline` and would draw
     * a one-pixel line in dark mode.
     */
    val groupBorder: BorderStroke?
        @Composable
        @ReadOnlyComposable
        get() = groupBorderWidth.takeIf { it > 0.dp }?.let { width -> BorderStroke(width, groupBorderColor) }
}

@Immutable
data class BeamStateLayerColors(
    val pressedContainer: Color,
    val selectedContainer: Color,
    /** Selected fill for large surfaces such as document cards. */
    val selectedContainerSoft: Color,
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
                selectedContainerSoft = lerp(
                    palette.surface,
                    palette.selectedSurface,
                    BeamStateAlpha.SelectedContainerSoftBlend
                ),
                focusedBorder = palette.focusedBorder,
                disabledContent = palette.disabledContent,
                selectedBorder = palette.primary.copy(alpha = if (palette.isDark) 0.58f else 0.42f),
                featuredBorder = palette.primary.copy(alpha = if (palette.isDark) 0.42f else 0.32f),
                primaryRestingContainer = palette.surfaceMuted.copy(alpha = if (palette.isDark) 0.42f else 0.54f),
                primaryHoveredContainer = palette.surfaceMuted.copy(alpha = if (palette.isDark) 0.58f else 0.70f),
                primaryBorder = palette.borderSoft.copy(alpha = if (palette.isDark) 0.54f else 0.42f),
                neutralBorder = palette.borderSoft.copy(alpha = if (palette.isDark) 0.36f else 0.24f),
                faintBorder = palette.borderSoft.copy(alpha = if (palette.isDark) 0.28f else 0.18f),
                secondaryContent = palette.textSub.copy(alpha = if (palette.isDark) 0.92f else 0.88f),
                tertiaryContent = palette.textSub.copy(alpha = if (palette.isDark) 0.78f else 0.72f),
                secondaryMeta = palette.textSub.copy(alpha = if (palette.isDark) 0.96f else 0.90f),
                tertiaryMeta = palette.textSub.copy(alpha = if (palette.isDark) 0.80f else 0.72f)
            )
        }
}

object BeamType {
    /**
     * The 40 sp title of a top-level screen in the design of the surrounding screen (Start since step 2
     * slice 2.2). Quiet Professional keeps [BeamScreenTitleStyle].
     */
    val screenTitle: TextStyle
        @Composable
        @ReadOnlyComposable
        get() = currentScreenTitleStyle()

    val sectionHeader: TextStyle
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.typography.titleLarge

    val subsectionHeader: TextStyle
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.typography.titleMedium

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

    /** A section header's "view all" link: Medium, so the section title above it leads. */
    val sectionLinkLabel: TextStyle
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium)

    val actionLabel: TextStyle
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.typography.labelLarge

    /**
     * The label of a screen's one decisive action (PostScan's Save) in the design of the surrounding
     * screen: Redesign B `primary-action-label` (Bricolage 18 / 24 / 800); Quiet Professional `labelLarge`.
     * [actionLabel] stays the quick actions' label.
     */
    val primaryActionLabel: TextStyle
        @Composable
        @ReadOnlyComposable
        get() = currentPrimaryActionLabelStyle()

    /**
     * The label inside an input card (PostScan's name field) in the design of the surrounding screen:
     * Redesign B `field-label` (13 / 18 / 700); Quiet Professional `labelMedium`.
     */
    val fieldLabel: TextStyle
        @Composable
        @ReadOnlyComposable
        get() = currentFieldLabelStyle()

    val statusLabel: TextStyle
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.typography.labelMedium

    val caption: TextStyle
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.typography.labelMedium

    /** Saved-document card name. See [BeamDocumentListType]. */
    val documentCardTitle: TextStyle
        get() = BeamDocumentListType.cardTitle

    /** Saved-document card folder, page count and signed copy. */
    val documentCardMeta: TextStyle
        get() = BeamDocumentListType.cardMeta

    /** The folder badge of a Redesign B document card. */
    val documentFolderBadge: TextStyle
        get() = BeamDocumentListType.folderBadge

    /** Saved-document card deadline. */
    val documentCardStatus: TextStyle
        get() = BeamDocumentListType.cardStatus

    /** The day and "no document date" headings of a saved-document list. */
    val documentListDayHeading: TextStyle
        get() = BeamDocumentListType.dayHeading
}

@Immutable
data class BeamPalette(
    val isDark: Boolean,
    val bg: Color,
    val surfaceLowest: Color,
    val surfaceLow: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val surfaceHighest: Color,
    val surfaceVar: Color,
    val surfaceRaised: Color,
    val surfaceMuted: Color,
    val outline: Color,
    val borderSoft: Color,
    val outlineStrong: Color,
    val outlineVariant: Color,
    val divider: Color,
    val text: Color,
    val textPrimary: Color,
    val textSub: Color,
    val textMuted: Color,
    val textTertiary: Color,
    val iconPrimary: Color,
    val iconSecondary: Color,
    val primary: Color,
    /**
     * Primary-coloured text and links on a page or surface (`primary-label`, D4d): [primary] stays the
     * fill. Quiet Professional reads its `primary`, so a text moved onto this role keeps its colour.
     */
    val primaryLabel: Color,
    val primaryPressed: Color,
    val onPrimary: Color,
    val primaryCont: Color,
    val onPrimaryCont: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondaryCont: Color,
    val onSecondaryCont: Color,
    /** Iris: the mark of a Smart suggestion - its icon, label and review cue. */
    val smart: Color,
    val smartCont: Color,
    val success: Color,
    val onSuccess: Color,
    val successCont: Color,
    val onSuccessCont: Color,
    val warning: Color,
    val warningCont: Color,
    val onWarningCont: Color,
    val error: Color,
    val onError: Color,
    val errorCont: Color,
    val onErrorCont: Color,
    val tertiary: Color,
    val onTertiary: Color,
    val tertiaryCont: Color,
    val onTertiaryCont: Color,
    val inverseSurface: Color,
    val inverseOnSurface: Color,
    val inversePrimary: Color,
    val scrim: Color,
    val selectedSurface: Color,
    val pressedSurface: Color,
    val focusedBorder: Color,
    val fabContainer: Color,
    val fabContent: Color,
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
    /**
     * RGB scale for a document page thumbnail. In dark mode white paper is dimmed so it is not the
     * brightest thing on the screen (2026-10-01); light mode shows the page as it is.
     */
    val thumbnailBrightness: Float,
    val badgePendingContent: Color,
    val badgeDeadlineContent: Color,
    val overdueContent: Color,
    val badgeSuccessContainer: Color,
    val badgeSuccessContent: Color,
    val badgeProcessingContainer: Color,
    val badgeProcessingContent: Color,
    val favoriteStarFill: Color,
    val favoriteStarOutline: Color,
    val badgeErrorContainer: Color,
    val badgeErrorContent: Color,
    val smartSuggestionBorder: Color,
    val disabledContent: Color,
    val bottomNavContainer: Color,
    val bottomNavBorder: Color,
    val bottomNavContent: Color,
    val bottomNavSelectedContainer: Color,
    val bottomNavSelectedContent: Color,
    val bottomNavScanTop: Color,
    val bottomNavScanBottom: Color,
    val bottomNavScanContent: Color,
    /**
     * The band behind the shell's bottom bar (`bottom-shell-surface`, slice 2.3a). Quiet Professional
     * keeps the colours the slot painted before: the page background in light, the graphite
     * [BottomShellSurfaceDark] in dark. Detail's editor tool bar keeps `beamBottomBarSurface()`; its
     * reading dock is a capsule on `beamTabPillSurface` (`podglad-b-screen`).
     */
    val bottomShellSurface: Color,
    /**
     * Icons and labels of the selection bar in the bottom shell (`selection-bar-content`, slice 2.3b),
     * on the `bottom-nav-container` pill. Quiet Professional keeps the page's text ink ([text]), the
     * colour the bar used before, so nothing outside the shell changes.
     */
    val selectionBarContent: Color,
    /**
     * Start's "Ostatni skan" tile (`last-scan-tile-container` / `-content`). Quiet Professional has no
     * such tile and reads its primary fill and label, so the field exists in both designs.
     */
    val lastScanTileContainer: Color,
    val lastScanTileContent: Color,
    /**
     * The hero card of the privacy screen (`privacy-hero-*`, Options in B, P3): the brand navy in
     * light, a tonal container in dark. The shield on [privacyHeroTile] is [onPrimaryCont]. Quiet
     * Professional has no such card and reads its selected container, so the fields exist in both designs.
     */
    val privacyHeroContainer: Color,
    val privacyHeroTile: Color,
    val privacyHeroTitle: Color,
    val privacyHeroBody: Color,
    /**
     * The App Lock gate (`lock-gate-*`, Options in B, C1): one navy look with the same values in light
     * and dark. [lockGateIcon] is the lock on [lockGateBackground]. A disabled button is
     * [lockGateDisabledContent] on [lockGateTile]. Quiet Professional has no such look and reads its
     * page, card, text and primary roles, so the fields exist in both designs.
     */
    val lockGateBackground: Color,
    val lockGateTile: Color,
    val lockGateIcon: Color,
    val lockGateTitle: Color,
    val lockGateBody: Color,
    val lockGateButtonContainer: Color,
    val lockGateButtonContent: Color,
    val lockGateDisabledContent: Color,
)

internal val BeamPaletteDark = BeamPalette(
    isDark = true,
    bg = BackgroundDark,
    surfaceLowest = SurfaceLowestDark,
    surfaceLow = SurfaceLowDark,
    surface = SurfaceDark,
    surfaceHigh = SurfaceHighDark,
    surfaceHighest = SurfaceHighestDark,
    surfaceVar = SurfaceAltDark,
    surfaceRaised = SurfaceRaisedDark,
    surfaceMuted = SurfaceMutedDark,
    outline = OutlineDark,
    borderSoft = BorderSoftDark,
    outlineStrong = OutlineStrongDark,
    outlineVariant = OutlineVariantDark,
    divider = DividerDark,
    text = OnSurfaceDark,
    textPrimary = OnSurfaceDark,
    textSub = TextSubDark,
    textMuted = TextMutedDark,
    textTertiary = TextTertiaryDark,
    iconPrimary = IconPrimaryDark,
    iconSecondary = IconSecondaryDark,
    primary = PrimaryDark,
    primaryLabel = PrimaryDark,
    primaryPressed = PrimaryPressedDark,
    onPrimary = OnPrimaryDark,
    primaryCont = SelectedContainerDark,
    onPrimaryCont = OnSelectedContainerDark,
    secondary = SecondaryDark,
    onSecondary = OnSecondaryDark,
    secondaryCont = SecondaryContainerDark,
    onSecondaryCont = OnSecondaryContainerDark,
    smart = SmartDark,
    smartCont = SmartContainerDark,
    success = SuccessDark,
    onSuccess = OnSuccessDark,
    successCont = SuccessContainerDark,
    onSuccessCont = OnSuccessContainerDark,
    warning = WarningDark,
    warningCont = WarningContainerDark,
    onWarningCont = OnWarningContainerDark,
    error = ErrorDark,
    onError = OnErrorDark,
    errorCont = ErrorContainerDark,
    onErrorCont = OnErrorContainerDark,
    tertiary = TertiaryDark,
    onTertiary = OnTertiaryDark,
    tertiaryCont = TertiaryContainerDark,
    onTertiaryCont = OnTertiaryContainerDark,
    inverseSurface = InverseSurfaceDark,
    inverseOnSurface = InverseOnSurfaceDark,
    inversePrimary = InversePrimaryDark,
    scrim = ScrimDark,
    selectedSurface = SelectedSurfaceDark,
    pressedSurface = PressedSurfaceDark,
    focusedBorder = FocusedBorderDark,
    fabContainer = FabContainerDark,
    fabContent = FabContentDark,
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
    thumbnailBrightness = 0.9f,
    badgePendingContent = BadgePendingContentDark,
    badgeDeadlineContent = BadgeDeadlineContentDark,
    overdueContent = OverdueContentDark,
    badgeSuccessContainer = BadgeSuccessContainerDark,
    badgeSuccessContent = BadgeSuccessContentDark,
    badgeProcessingContainer = BadgeProcessingContainerDark,
    badgeProcessingContent = BadgeProcessingContentDark,
    favoriteStarFill = FavoriteStarFill,
    favoriteStarOutline = FavoriteStarOutline,
    badgeErrorContainer = BadgeErrorContainerDark,
    badgeErrorContent = BadgeErrorContentDark,
    smartSuggestionBorder = OutlineStrongDark,
    disabledContent = TextDisabledDark,
    bottomNavContainer = BottomNavContainerDark,
    bottomNavBorder = BottomNavBorderDark,
    bottomNavContent = BottomNavContentDark,
    bottomNavSelectedContainer = BottomNavSelectedContainerDark,
    bottomNavSelectedContent = BottomNavSelectedContentDark,
    bottomNavScanTop = BottomNavScanTopDark,
    bottomNavScanBottom = BottomNavScanBottomDark,
    bottomNavScanContent = BottomNavScanContentDark,
    bottomShellSurface = BottomShellSurfaceDark,
    selectionBarContent = OnSurfaceDark,
    lastScanTileContainer = PrimaryDark,
    lastScanTileContent = OnPrimaryDark,
    privacyHeroContainer = SelectedContainerDark,
    privacyHeroTile = SurfaceDark,
    privacyHeroTitle = OnSelectedContainerDark,
    privacyHeroBody = OnSelectedContainerDark,
    lockGateBackground = BackgroundDark,
    lockGateTile = SurfaceDark,
    lockGateIcon = TextSubDark,
    lockGateTitle = OnSurfaceDark,
    lockGateBody = TextSubDark,
    lockGateButtonContainer = PrimaryDark,
    lockGateButtonContent = OnPrimaryDark,
    lockGateDisabledContent = TextMutedDark,
)

internal val BeamPaletteLight = BeamPalette(
    isDark = false,
    bg = BackgroundLight,
    surfaceLowest = SurfaceLowestLight,
    surfaceLow = SurfaceLowLight,
    surface = SurfaceLight,
    surfaceHigh = SurfaceHighLight,
    surfaceHighest = SurfaceHighestLight,
    surfaceVar = SurfaceAltLight,
    surfaceRaised = SurfaceRaisedLight,
    surfaceMuted = SurfaceMutedLight,
    outline = OutlineLight,
    borderSoft = BorderSoftLight,
    outlineStrong = OutlineStrongLight,
    outlineVariant = OutlineVariantLight,
    divider = DividerLight,
    text = OnSurfaceLight,
    textPrimary = OnSurfaceLight,
    textSub = TextSubLight,
    textMuted = TextMutedLight,
    textTertiary = TextTertiaryLight,
    iconPrimary = IconPrimaryLight,
    iconSecondary = IconSecondaryLight,
    primary = PrimaryLight,
    primaryLabel = PrimaryLight,
    primaryPressed = PrimaryPressedLight,
    onPrimary = OnPrimaryLight,
    primaryCont = SelectedContainerLight,
    onPrimaryCont = OnSelectedContainerLight,
    secondary = SecondaryLight,
    onSecondary = OnSecondaryLight,
    secondaryCont = SecondaryContainerLight,
    onSecondaryCont = OnSecondaryContainerLight,
    smart = SmartLight,
    smartCont = SmartContainerLight,
    success = SuccessLight,
    onSuccess = OnSuccessLight,
    successCont = SuccessContainerLight,
    onSuccessCont = OnSuccessContainerLight,
    warning = WarningLight,
    warningCont = WarningContainerLight,
    onWarningCont = OnWarningContainerLight,
    error = ErrorLight,
    onError = OnErrorLight,
    errorCont = ErrorContainerLight,
    onErrorCont = OnErrorContainerLight,
    tertiary = TertiaryLight,
    onTertiary = OnTertiaryLight,
    tertiaryCont = TertiaryContainerLight,
    onTertiaryCont = OnTertiaryContainerLight,
    inverseSurface = InverseSurfaceLight,
    inverseOnSurface = InverseOnSurfaceLight,
    inversePrimary = InversePrimaryLight,
    scrim = ScrimLight,
    selectedSurface = SelectedSurfaceLight,
    pressedSurface = PressedSurfaceLight,
    focusedBorder = FocusedBorderLight,
    fabContainer = FabContainerLight,
    fabContent = FabContentLight,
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
    thumbnailBrightness = 1f,
    badgePendingContent = BadgePendingContentLight,
    badgeDeadlineContent = BadgeDeadlineContentLight,
    overdueContent = OverdueContentLight,
    badgeSuccessContainer = BadgeSuccessContainerLight,
    badgeSuccessContent = BadgeSuccessContentLight,
    badgeProcessingContainer = BadgeProcessingContainerLight,
    badgeProcessingContent = BadgeProcessingContentLight,
    favoriteStarFill = FavoriteStarFill,
    favoriteStarOutline = FavoriteStarOutline,
    badgeErrorContainer = BadgeErrorContainerLight,
    badgeErrorContent = BadgeErrorContentLight,
    smartSuggestionBorder = OutlineLight,
    disabledContent = TextDisabledLight,
    bottomNavContainer = BottomNavContainerLight,
    bottomNavBorder = BottomNavBorderLight,
    bottomNavContent = BottomNavContentLight,
    bottomNavSelectedContainer = BottomNavSelectedContainerLight,
    bottomNavSelectedContent = BottomNavSelectedContentLight,
    bottomNavScanTop = BottomNavScanTopLight,
    bottomNavScanBottom = BottomNavScanBottomLight,
    bottomNavScanContent = BottomNavScanContentLight,
    bottomShellSurface = BackgroundLight,
    selectionBarContent = OnSurfaceLight,
    lastScanTileContainer = PrimaryLight,
    lastScanTileContent = OnPrimaryLight,
    privacyHeroContainer = SelectedContainerLight,
    privacyHeroTile = SurfaceLight,
    privacyHeroTitle = OnSelectedContainerLight,
    privacyHeroBody = OnSelectedContainerLight,
    lockGateBackground = BackgroundLight,
    lockGateTile = SurfaceLight,
    lockGateIcon = TextSubLight,
    lockGateTitle = OnSurfaceLight,
    lockGateBody = TextSubLight,
    lockGateButtonContainer = PrimaryLight,
    lockGateButtonContent = OnPrimaryLight,
    lockGateDisabledContent = TextMutedLight,
)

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
    val settingsTrailingValueMaxWidth = 128.dp
    val settingsCompactRowBreakpoint = 340.dp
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
    /**
     * Date/time picker dialogs cap their width here instead of demanding it.
     * Material 3's own `DatePickerDialog` hard-codes `requiredWidth(360.dp)`,
     * which survives a screen narrower than that - at a raised display density
     * the surface is centred wider than the window and the confirm button is
     * clipped off the right edge. A cap lets the dialog shrink instead.
     */
    val pickerDialogMaxWidth = 360.dp
    val pickerDialogMaxHeight = 568.dp

    // Window breakpoints (Android window size classes)
    /** Below this window height a phone lies in landscape; stacking panes vertically starves the content. */
    val compactHeightBreakpoint = 480.dp
    /** The first window width that holds two panes side by side. */
    val mediumWidthBreakpoint = 600.dp
    /** A supporting side pane's starting width, before it adapts to the room and the text scale. */
    val sidePanePreferredWidth = 360.dp

    // Thumbnail Sizes
    /** Shared visual bounds for top-level empty-state illustrations. */
    val emptyStateIllustrationSize = 160.dp
    val thumbnailCompact = 64.dp
    val thumbnailMedium = 72.dp
    val thumbnailDetail = 120.dp // Explicitly larger for detail screen
    /** A saved-document row is never shorter than its thumbnail. */
    val documentRowMinHeight = 80.dp
    val documentChipIcon = 16.dp
    val documentMetadataItemMinHeight = 20.dp
    val compactPillPaddingVertical = 2.dp
    val searchIconButtonVisualSize = 40.dp
    /** A minimum, not a fixed height: the search field grows with its text at a large font scale. */
    val searchFieldMinHeight = 52.dp
    /** Redesign B's search field (Szukaj in B): a 60 dp pill. */
    val searchFieldMinHeightB = 60.dp
    /** The focused outline of Redesign B's search field; at rest it is [borderThin]. */
    val searchFieldFocusedBorderB = 2.dp
    /** The visible circle behind the search field's clear X (Szukaj in B), inside its 48 dp target. */
    val searchClearCircle = 28.dp
    /** The clear X drawn inside [searchClearCircle]. */
    val searchClearIcon = 14.dp
    /** Redesign B's back arrow in the search field (the board's 22). */
    val searchFieldBackIconB = 22.dp
    /** The search count line (the board's 18 / 10 / 20 around it): the overlay already sets the field 13 dp above and the list 16 dp in. */
    val searchCountTop = 5.dp
    val searchCountBottom = 10.dp
    val searchCountInset = 4.dp
    /** Space above the no-results tile, so it sits 118 dp under the field as on the board (the overlay adds 13 dp). */
    val searchEmptyTop = 105.dp
    /** The icon tile of the search no-results block (Szukaj in B). */
    val searchEmptyTile = 72.dp
    val searchEmptyTileRadius = 22.dp
    val searchEmptyTileIcon = 32.dp
    // Small state dot marking "something is active here" on a pill or icon action.
    val attentionDot = 6.dp
    // Diagonal nudge that lifts an attention dot off the corner of the icon it annotates.
    val attentionDotOffset = 3.dp
    val chipPaddingHorizontal = 10.dp
    val chipPaddingVertical = 6.dp
    val smartIconContainer = 32.dp
    /** Decorative circle behind the icon in a reminder schedule summary value. */
    val reminderSummaryIconContainer = 48.dp
    val settingsProCardPadding = 16.dp
    val settingsProCardContentSpacing = 12.dp
    val settingsProCardRowSpacing = 12.dp
    val settingsProCtaMinHeight = minTouchTarget
    val smartHintCompactPaddingHorizontal = 10.dp
    val smartHintCompactPaddingVertical = 6.dp
    val smartHintCompactIconSize = 18.dp
    val smartHintCompactActionMinHeight = minTouchTarget
    val signaturePreviewPadding = 8.dp
    val signatureActionIconSize = 18.dp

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
    val sheetDragHandleWidth = 42.dp
    val sheetDragHandleHeight = 4.dp
    val sheetDragHandleTopPadding = 18.dp
    val sheetDragHandleBottomPadding = 14.dp
    val bottomSheetBottomPadding = 28.dp
    val folderSheetListMaxHeight = 340.dp
    val dialogButtonRadius = BeamRadius.md

    // Design token extensions for accessibility & standard layouts
    val chipHeight = 36.dp // Visual chip height. Touch target remains min 48.dp
    val listRowMinHeight = 56.dp
    val folderRowMinHeight = 72.dp
    /** Folder hub rows are one step shorter than the home folder row above. */
    val folderHubRowMinHeight = 68.dp
    /**
     * Size of the folder icon tile. Also drives the folder row divider inset, so the
     * separator always starts where the folder title starts.
     */
    val folderRowIconContainer = 36.dp
    val settingsRowMinHeight = 68.dp
    /**
     * Slot the Settings row icon sits in, the same width as the folder icon tile. There is no
     * visible container; the slot only fixes where the title and the divider start.
     */
    val settingsRowIconContainer = 36.dp
    /** Redesign B grouped Settings row (Options in B, P2): minimum height at 1x and the leading icon disc. */
    val settingsGroupedRowMinHeight = 64.dp
    val settingsRowIconDisc = 44.dp
    /** Gap between the disc, the labels and the trailing part of a grouped Settings row. */
    val settingsGroupedRowGap = 14.dp
    /** Material 3 switch width (its track); the backup switch row measures beside / under with it (B1, B3). */
    val settingsSwitchWidth = 52.dp
    /** The round disc behind a Settings disclosure chevron (B1, the board's expand control). */
    val settingsDisclosureDisc = 48.dp
    val largeTextRowMinHeight = 88.dp
    val stickyBottomLargeTextPadding = 64.dp
    val fabMaxWidth = 320.dp
    val fabElevation = 3.dp
    val stickyBottomElevation = BeamElevation.modal
    val listBottomActionPadding = 140.dp
    val statusChipHeight = 28.dp
    val documentCardRadius = BeamRadius.lg
    /** Saved-document thumbnail, flush with the page margin (2026-09-24, after Luma). */
    val documentCardThumbnailSize = 80.dp
    val documentCardVerticalPadding = space8
    val documentCardOuterMinHeight =
        documentRowMinHeight + documentCardVerticalPadding + documentCardVerticalPadding
    val homeCardThumbnailSize = documentCardThumbnailSize
    val homeCardVerticalPadding = documentCardVerticalPadding
    val actionTileMinHeight = 64.dp
    val thumbnailSize = 64.dp
    val documentThumbnailMinSize = thumbnailCompact
    val documentThumbnailMaxSize = documentCardThumbnailSize
    val thumbnailRadius = BeamRadius.compactAction
    val thumbnailPlaceholderIconSize = iconLg
    val documentTrailingActionIconSize = 22.dp
    val topLevelHeaderMinHeight = 56.dp
    val topLevelHeaderWithSubtitleMinHeight = 92.dp
    val bottomNavShellHeight = 70.dp
    val bottomNavLargeTextShellHeight = 88.dp
    val bottomNavSlotHeight = bottomNavShellHeight - space10
    val bottomNavLargeTextSlotHeight = bottomNavLargeTextShellHeight - space10
    val bottomNavShellRadius = BeamRadius.bottomShell
    val bottomNavItemHeight = 50.dp
    val bottomNavSelectedItemWidth = 64.dp
    val bottomNavSelectedItemHeight = 44.dp
    // One size for every state. The selected destination is already carried by
    // the pill, the tint and the thicker active glyph; growing the icon on top
    // of that only made the row look unevenly sized.
    val bottomNavIconSize = iconLg
    val bottomNavScanActionHeight = minTouchTarget
    val bottomNavScanIconSize = iconLg

    /**
     * The navigation rail of a wide window of compact height. It is at least as wide as a tab's
     * indicator with its padding and grows with the widest label; Scan heads it as a square
     * action, the size of Material's rail FAB.
     */
    val navigationRailMinWidth = 80.dp
    val navigationRailScanActionSize = 56.dp

    /**
     * The bottom shell in Redesign B (step 2 slice 2.3a; `docs/design.md` -> Large font, the
     * `B-Start` board): a pill navigation bar at least [shellNavBarMinHeight] high with
     * [shellNavBarPadding] inside, [shellEdgeMargin] from the sides and [shellBottomMargin] above
     * the navigation-bar inset; four equal tabs, each a [shellNavIndicatorWidth] x
     * [shellNavIndicatorHeight] indicator around a [shellNavIconSize] icon over its label
     * ([shellNavTabGap] apart), the label growing with the font scale up to
     * [shellNavLabelMaxScale]; Scan a [shellScanFabSize] circle with a [shellScanIconSize] icon,
     * [shellBarFabGap] beside the bar or, when the labels do not fit beside it (always from
     * [shellLargeTextFontScale]), [shellFabAboveBar] above a full-width bar and [shellFabEndMargin]
     * from the end. The two-row bar of the largest text rounds its corners by
     * [shellNavCompactRadius]. Lists end [shellListEndGap] above whatever the shell puts over them.
     * Bottom variant only: the navigation rail and Detail's dock keep their own tokens.
     */
    val shellNavBarMinHeight = 72.dp
    val shellNavBarPadding = 6.dp
    val shellNavCompactRadius = 36.dp
    val shellNavIndicatorWidth = 52.dp
    val shellNavIndicatorHeight = 30.dp
    val shellNavIconSize = 22.dp
    val shellNavTabGap = space4
    val shellScanFabSize = 72.dp
    val shellScanIconSize = 28.dp
    val shellEdgeMargin = space12
    val shellBottomMargin = space16
    val shellBarFabGap = space10
    val shellFabAboveBar = space12
    val shellFabEndMargin = space16
    val shellListEndGap = space16
    const val shellNavLabelMaxScale = 1.3f
    const val shellLargeTextFontScale = 1.5f

    /**
     * The selection bar in the bottom shell (step 2 slice 2.3b): a pill like the tabs' (at least
     * [shellNavBarMinHeight], [shellEdgeMargin] from the sides, [shellBottomMargin] above the inset)
     * with [selectionBarPadding] inside, three actions [selectionBarActionGap] apart, each a
     * [selectionBarIconSize] icon over its label, the label capped like the tabs'
     * ([shellNavLabelMaxScale]).
     */
    val selectionBarPadding = space8
    val selectionBarActionGap = space6
    val selectionBarIconSize = 22.dp

    /**
     * End padding of a list above the bottom shell where no shell provides its own
     * (`LocalShellListEndPadding`: the navigation rail, tests, previews). The destination already ends above the
     * measured tabs, so the shell height is never added; the list only clears Scan floating above
     * them (its height plus Material's 16 dp action spacing) and keeps a 24 dp breathing gap, so
     * the last item can scroll fully clear of Scan.
     */
    val topLevelBottomShellListPadding = bottomNavScanActionHeight + space16 + space24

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
