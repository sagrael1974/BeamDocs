package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Redesign B palettes and colour schemes (F1 of the Redesign B foundation), built from the roles in
 * [RedesignBColor]. Since F4a the theme switch (`beamThemeValues`) reads them; a screen renders them
 * once it opts in through the screen registry (`BeamScreen.kt`, Start since step 2 slice 2.1), and
 * `ScannerAppTheme` and every other screen keep the Quiet Professional pair.
 *
 * Every field of [BeamPalette] and every role of the pinned Material 3 [ColorScheme] has an entry in
 * the field-to-role maps below, and `RedesignBPaletteMapTest` holds the two declarations (the
 * constructor calls and the maps) equal, so a field added to either API or left on a Quiet
 * Professional value without a [RedesignBSource.Kept] entry fails there. The same map is written out
 * in `docs/design.md` -> Redesign B.
 *
 * The Material surface-container roles follow the canvas ladder rank for rank, as Quiet Professional
 * does: the canvas gives light `surface` white over a tinted `surface-low`, and dark `surface-low`,
 * `surface-high` and the muted/raised steps the same value, so the roles are not monotone; the dark
 * steps that exist keep the 1.07 floor in `RedesignBPaletteContractTest`.
 */
internal sealed interface RedesignBSource {
    /** A colour role of [RedesignBColor] for the same mode. */
    data class Token(val key: String) : RedesignBSource

    /** One half of a folder pair: the container, or its ink. */
    data class Folder(val name: String, val ink: Boolean) : RedesignBSource

    /** The same value as another field (palette) or role (scheme) of the same instance. */
    data class Alias(val of: String) : RedesignBSource

    /** Deliberately the Quiet Professional value of the same mode (palette fields only). */
    data object Kept : RedesignBSource

    /** A value that is not a role colour (a flag or a transparent colour). */
    data class Value(val value: Any) : RedesignBSource
}

internal val RedesignBPaletteLight: BeamPalette =
    redesignBPalette(RedesignBColor.light, RedesignBColor.folderLight, BeamPaletteLight, dark = false)

internal val RedesignBPaletteDark: BeamPalette =
    redesignBPalette(RedesignBColor.dark, RedesignBColor.folderDark, BeamPaletteDark, dark = true)

internal val RedesignBLightColorScheme: ColorScheme = redesignBScheme(RedesignBColor.light, dark = false)

internal val RedesignBDarkColorScheme: ColorScheme = redesignBScheme(RedesignBColor.dark, dark = true)

/**
 * Colour roles that no palette field or scheme role reads. They are named here so that F4 and the
 * screen slices wire them (snackbar host, overdue pill, home tiles) instead of
 * inventing a second value.
 */
internal val RedesignBNamedRoles: Set<String> = setOf(
    "on-selected-container",
    "overdue-pill-container",
    "overdue-pill-content",
    "overdue-card-outline",
    "snackbar-container",
    "snackbar-message",
    "snackbar-action",
    "snackbar-dismiss",
    "document-paper",
    "favorites-counter-container",
    "favorites-counter-content"
)

private fun redesignBPalette(
    t: Map<String, Color>,
    folders: Map<String, Pair<Color, Color>>,
    qp: BeamPalette,
    dark: Boolean
): BeamPalette {
    fun k(key: String): Color = t.getValue(key)
    val unfiled = folders.getValue("bez-folderu")
    return BeamPalette(
        isDark = dark,
        bg = k("background"),
        surfaceLowest = k("surface-lowest"),
        surfaceLow = k("surface-low"),
        surface = k("surface"),
        surfaceHigh = k("surface-high"),
        surfaceHighest = k("surface-highest"),
        surfaceVar = k("surface-alt"),
        surfaceRaised = k("surface-raised"),
        surfaceMuted = k("surface-muted"),
        outline = k("outline"),
        borderSoft = k("border-soft"),
        outlineStrong = k("outline-strong"),
        outlineVariant = k("outline-variant"),
        divider = k("divider"),
        text = k("on-surface"),
        textPrimary = k("on-surface"),
        textSub = k("text-sub"),
        textMuted = k("text-muted"),
        textTertiary = k("text-muted"),
        iconPrimary = k("icon-primary"),
        iconSecondary = k("icon-secondary"),
        primary = k("primary"),
        primaryLabel = k("primary-label"),
        primaryPressed = k("primary-pressed"),
        onPrimary = k("on-primary"),
        primaryCont = k("primary-container"),
        onPrimaryCont = k("on-primary-container"),
        secondary = k("secondary"),
        onSecondary = k("on-secondary"),
        secondaryCont = k("secondary-container"),
        onSecondaryCont = k("on-secondary-container"),
        smart = k("smart"),
        smartCont = k("smart-container"),
        success = k("success"),
        onSuccess = k("on-success"),
        successCont = k("success-container"),
        onSuccessCont = k("on-success-container"),
        warning = k("warning"),
        warningCont = k("warning-container"),
        onWarningCont = k("on-warning-container"),
        error = k("error"),
        onError = k("on-error"),
        errorCont = k("error-container"),
        onErrorCont = k("on-error-container"),
        tertiary = k("secondary"),
        onTertiary = k("on-secondary"),
        tertiaryCont = k("secondary-container"),
        onTertiaryCont = k("on-secondary-container"),
        inverseSurface = k("inverse-surface"),
        inverseOnSurface = k("inverse-on-surface"),
        inversePrimary = k("inverse-primary"),
        scrim = k("scrim"),
        selectedSurface = k("selected-container"),
        pressedSurface = k("surface-high"),
        focusedBorder = k("focused-border"),
        fabContainer = k("fab-container"),
        fabContent = k("fab-content"),
        danger = k("error"),
        dangerCont = k("error-container"),
        previewOverlay = qp.previewOverlay,
        onPreviewOverlay = qp.onPreviewOverlay,
        actionDefaultContainer = k("surface-muted"),
        actionEmphasizedContainer = k("primary-container"),
        actionDestructiveContainer = k("error-container"),
        documentPillContainer = k("surface-low"),
        documentPillBorder = k("border-soft"),
        folderChipContainer = unfiled.first,
        folderChipContent = unfiled.second,
        documentThumbnailBorder = qp.documentThumbnailBorder,
        thumbnailBrightness = qp.thumbnailBrightness,
        badgePendingContent = k("text-sub"),
        badgeDeadlineContent = k("badge-deadline-content"),
        overdueContent = k("overdue-content"),
        badgeSuccessContainer = k("success-container"),
        badgeSuccessContent = k("on-success-container"),
        badgeProcessingContainer = k("secondary-container"),
        badgeProcessingContent = k("on-secondary-container"),
        favoriteStarFill = k("favorite-star-fill"),
        favoriteStarOutline = k("favorite-star-outline"),
        badgeErrorContainer = k("error-container"),
        badgeErrorContent = k("on-error-container"),
        smartSuggestionBorder = k("outline"),
        disabledContent = k("text-disabled"),
        bottomNavContainer = k("bottom-nav-container"),
        bottomNavBorder = k("divider"),
        bottomNavContent = k("bottom-nav-content"),
        bottomNavSelectedContainer = k("bottom-nav-selected-container"),
        bottomNavSelectedContent = k("bottom-nav-selected-content"),
        bottomNavScanTop = k("bottom-nav-scan-top"),
        bottomNavScanBottom = k("bottom-nav-scan-bottom"),
        bottomNavScanContent = k("bottom-nav-scan-content"),
        bottomShellSurface = k("bottom-shell-surface"),
        selectionBarContent = k("selection-bar-content"),
        lastScanTileContainer = k("last-scan-tile-container"),
        lastScanTileContent = k("last-scan-tile-content"),
        privacyHeroContainer = k("privacy-hero-container"),
        privacyHeroTile = k("privacy-hero-tile"),
        privacyHeroTitle = k("privacy-hero-title"),
        privacyHeroBody = k("privacy-hero-body"),
        lockGateBackground = k("lock-gate-background"),
        lockGateTile = k("lock-gate-tile"),
        lockGateIcon = k("lock-gate-icon"),
        lockGateTitle = k("lock-gate-title"),
        lockGateBody = k("lock-gate-body"),
        lockGateButtonContainer = k("lock-gate-button-container"),
        lockGateButtonContent = k("lock-gate-button-content"),
        lockGateDisabledContent = k("lock-gate-disabled-content")
    )
}

/**
 * `lightColorScheme()`/`darkColorScheme()` only differ in the defaults of roles this function then
 * sets; all 48 roles of the pinned Material 3 version are named, none is left on a Material default.
 */
private fun redesignBScheme(t: Map<String, Color>, dark: Boolean): ColorScheme {
    fun k(key: String): Color = t.getValue(key)
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = k("primary"),
        onPrimary = k("on-primary"),
        primaryContainer = k("primary-container"),
        onPrimaryContainer = k("on-primary-container"),
        inversePrimary = k("inverse-primary"),
        secondary = k("secondary"),
        onSecondary = k("on-secondary"),
        secondaryContainer = k("secondary-container"),
        onSecondaryContainer = k("on-secondary-container"),
        tertiary = k("secondary"),
        onTertiary = k("on-secondary"),
        tertiaryContainer = k("secondary-container"),
        onTertiaryContainer = k("on-secondary-container"),
        background = k("background"),
        onBackground = k("on-surface"),
        surface = k("surface"),
        onSurface = k("on-surface"),
        surfaceVariant = k("surface-raised"),
        onSurfaceVariant = k("on-surface-variant"),
        surfaceTint = Color.Transparent,
        inverseSurface = k("inverse-surface"),
        inverseOnSurface = k("inverse-on-surface"),
        error = k("error"),
        onError = k("on-error"),
        errorContainer = k("error-container"),
        onErrorContainer = k("on-error-container"),
        outline = k("outline-strong"),
        outlineVariant = k("outline-variant"),
        scrim = k("scrim"),
        surfaceBright = k("surface-bright"),
        surfaceDim = k("surface-dim"),
        surfaceContainer = k("surface"),
        surfaceContainerHigh = k("surface-high"),
        surfaceContainerHighest = k("surface-highest"),
        surfaceContainerLow = k("surface-low"),
        surfaceContainerLowest = k("surface-lowest"),
        primaryFixed = k("primary-container"),
        primaryFixedDim = k("primary"),
        onPrimaryFixed = k("on-primary-container"),
        onPrimaryFixedVariant = k("on-primary-container"),
        secondaryFixed = k("secondary-container"),
        secondaryFixedDim = k("secondary"),
        onSecondaryFixed = k("on-secondary-container"),
        onSecondaryFixedVariant = k("on-secondary-container"),
        tertiaryFixed = k("secondary-container"),
        tertiaryFixedDim = k("secondary"),
        onTertiaryFixed = k("on-secondary-container"),
        onTertiaryFixedVariant = k("on-secondary-container")
    )
}

/** Field-to-role map of [BeamPalette] for the instance of the given mode. */
internal fun redesignBPaletteSources(dark: Boolean): Map<String, RedesignBSource> {
    return linkedMapOf<String, RedesignBSource>(
        "isDark" to RedesignBSource.Value(dark),
        "bg" to token("background"),
        "surfaceLowest" to token("surface-lowest"),
        "surfaceLow" to token("surface-low"),
        "surface" to token("surface"),
        "surfaceHigh" to token("surface-high"),
        "surfaceHighest" to token("surface-highest"),
        "surfaceVar" to token("surface-alt"),
        "surfaceRaised" to token("surface-raised"),
        "surfaceMuted" to token("surface-muted"),
        "outline" to token("outline"),
        "borderSoft" to token("border-soft"),
        "outlineStrong" to token("outline-strong"),
        "outlineVariant" to token("outline-variant"),
        "divider" to token("divider"),
        "text" to token("on-surface"),
        "textPrimary" to token("on-surface"),
        "textSub" to token("text-sub"),
        "textMuted" to token("text-muted"),
        "textTertiary" to alias("textMuted"),
        "iconPrimary" to token("icon-primary"),
        "iconSecondary" to token("icon-secondary"),
        "primary" to token("primary"),
        "primaryLabel" to token("primary-label"),
        "primaryPressed" to token("primary-pressed"),
        "onPrimary" to token("on-primary"),
        "primaryCont" to token("primary-container"),
        "onPrimaryCont" to token("on-primary-container"),
        "secondary" to token("secondary"),
        "onSecondary" to token("on-secondary"),
        "secondaryCont" to token("secondary-container"),
        "onSecondaryCont" to token("on-secondary-container"),
        "smart" to token("smart"),
        "smartCont" to token("smart-container"),
        "success" to token("success"),
        "onSuccess" to token("on-success"),
        "successCont" to token("success-container"),
        "onSuccessCont" to token("on-success-container"),
        "warning" to token("warning"),
        "warningCont" to token("warning-container"),
        "onWarningCont" to token("on-warning-container"),
        "error" to token("error"),
        "onError" to token("on-error"),
        "errorCont" to token("error-container"),
        "onErrorCont" to token("on-error-container"),
        "tertiary" to alias("secondary"),
        "onTertiary" to alias("onSecondary"),
        "tertiaryCont" to alias("secondaryCont"),
        "onTertiaryCont" to alias("onSecondaryCont"),
        "inverseSurface" to token("inverse-surface"),
        "inverseOnSurface" to token("inverse-on-surface"),
        "inversePrimary" to token("inverse-primary"),
        "scrim" to token("scrim"),
        "selectedSurface" to token("selected-container"),
        "pressedSurface" to alias("surfaceHigh"),
        "focusedBorder" to token("focused-border"),
        "fabContainer" to token("fab-container"),
        "fabContent" to token("fab-content"),
        "danger" to alias("error"),
        "dangerCont" to alias("errorCont"),
        "previewOverlay" to RedesignBSource.Kept,
        "onPreviewOverlay" to RedesignBSource.Kept,
        "actionDefaultContainer" to alias("surfaceMuted"),
        "actionEmphasizedContainer" to alias("primaryCont"),
        "actionDestructiveContainer" to alias("errorCont"),
        "documentPillContainer" to alias("surfaceLow"),
        "documentPillBorder" to alias("borderSoft"),
        "folderChipContainer" to RedesignBSource.Folder("bez-folderu", ink = false),
        "folderChipContent" to RedesignBSource.Folder("bez-folderu", ink = true),
        "documentThumbnailBorder" to RedesignBSource.Kept,
        "thumbnailBrightness" to RedesignBSource.Kept,
        "badgePendingContent" to alias("textSub"),
        "badgeDeadlineContent" to token("badge-deadline-content"),
        "overdueContent" to token("overdue-content"),
        "badgeSuccessContainer" to alias("successCont"),
        "badgeSuccessContent" to alias("onSuccessCont"),
        "badgeProcessingContainer" to alias("secondaryCont"),
        "badgeProcessingContent" to alias("onSecondaryCont"),
        "favoriteStarFill" to token("favorite-star-fill"),
        "favoriteStarOutline" to token("favorite-star-outline"),
        "badgeErrorContainer" to alias("errorCont"),
        "badgeErrorContent" to alias("onErrorCont"),
        "smartSuggestionBorder" to alias("outline"),
        "disabledContent" to token("text-disabled"),
        "bottomNavContainer" to token("bottom-nav-container"),
        "bottomNavBorder" to alias("divider"),
        "bottomNavContent" to token("bottom-nav-content"),
        "bottomNavSelectedContainer" to token("bottom-nav-selected-container"),
        "bottomNavSelectedContent" to token("bottom-nav-selected-content"),
        "bottomNavScanTop" to token("bottom-nav-scan-top"),
        "bottomNavScanBottom" to token("bottom-nav-scan-bottom"),
        "bottomNavScanContent" to token("bottom-nav-scan-content"),
        "bottomShellSurface" to token("bottom-shell-surface"),
        "selectionBarContent" to token("selection-bar-content"),
        "lastScanTileContainer" to token("last-scan-tile-container"),
        "lastScanTileContent" to token("last-scan-tile-content"),
        "privacyHeroContainer" to token("privacy-hero-container"),
        "privacyHeroTile" to token("privacy-hero-tile"),
        "privacyHeroTitle" to token("privacy-hero-title"),
        "privacyHeroBody" to token("privacy-hero-body"),
        "lockGateBackground" to token("lock-gate-background"),
        "lockGateTile" to token("lock-gate-tile"),
        "lockGateIcon" to token("lock-gate-icon"),
        "lockGateTitle" to token("lock-gate-title"),
        "lockGateBody" to token("lock-gate-body"),
        "lockGateButtonContainer" to token("lock-gate-button-container"),
        "lockGateButtonContent" to token("lock-gate-button-content"),
        "lockGateDisabledContent" to token("lock-gate-disabled-content")
    )
}

/** Role-to-source map of the Material 3 [ColorScheme]; the same for both modes. */
internal val RedesignBSchemeSources: Map<String, RedesignBSource> = linkedMapOf(
    "primary" to token("primary"),
    "onPrimary" to token("on-primary"),
    "primaryContainer" to token("primary-container"),
    "onPrimaryContainer" to token("on-primary-container"),
    "inversePrimary" to token("inverse-primary"),
    "secondary" to token("secondary"),
    "onSecondary" to token("on-secondary"),
    "secondaryContainer" to token("secondary-container"),
    "onSecondaryContainer" to token("on-secondary-container"),
    "tertiary" to alias("secondary"),
    "onTertiary" to alias("onSecondary"),
    "tertiaryContainer" to alias("secondaryContainer"),
    "onTertiaryContainer" to alias("onSecondaryContainer"),
    "background" to token("background"),
    "onBackground" to token("on-surface"),
    "surface" to token("surface"),
    "onSurface" to token("on-surface"),
    "surfaceVariant" to token("surface-raised"),
    "onSurfaceVariant" to token("on-surface-variant"),
    "surfaceTint" to RedesignBSource.Value(Color.Transparent),
    "inverseSurface" to token("inverse-surface"),
    "inverseOnSurface" to token("inverse-on-surface"),
    "error" to token("error"),
    "onError" to token("on-error"),
    "errorContainer" to token("error-container"),
    "onErrorContainer" to token("on-error-container"),
    "outline" to token("outline-strong"),
    "outlineVariant" to token("outline-variant"),
    "scrim" to token("scrim"),
    "surfaceBright" to token("surface-bright"),
    "surfaceDim" to token("surface-dim"),
    "surfaceContainer" to token("surface"),
    "surfaceContainerHigh" to token("surface-high"),
    "surfaceContainerHighest" to token("surface-highest"),
    "surfaceContainerLow" to token("surface-low"),
    "surfaceContainerLowest" to token("surface-lowest"),
    "primaryFixed" to alias("primaryContainer"),
    "primaryFixedDim" to alias("primary"),
    "onPrimaryFixed" to alias("onPrimaryContainer"),
    "onPrimaryFixedVariant" to alias("onPrimaryContainer"),
    "secondaryFixed" to alias("secondaryContainer"),
    "secondaryFixedDim" to alias("secondary"),
    "onSecondaryFixed" to alias("onSecondaryContainer"),
    "onSecondaryFixedVariant" to alias("onSecondaryContainer"),
    "tertiaryFixed" to alias("secondaryContainer"),
    "tertiaryFixedDim" to alias("secondary"),
    "onTertiaryFixed" to alias("onSecondaryContainer"),
    "onTertiaryFixedVariant" to alias("onSecondaryContainer")
)

private fun token(key: String): RedesignBSource = RedesignBSource.Token(key)

private fun alias(of: String): RedesignBSource = RedesignBSource.Alias(of)
