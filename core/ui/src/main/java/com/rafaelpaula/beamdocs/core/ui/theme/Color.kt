package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.ui.graphics.Color

// --- Quiet Professional Light Theme ---
// Neutral paper surfaces carry the app; Sage is reserved for actions and selection.
val PrimaryLight = Color(0xFF2F6F5E)
val PrimaryPressedLight = Color(0xFF275C4F)
val OnPrimaryLight = Color(0xFFFFFFFF)
val PrimaryContainerLight = Color(0xFFDDEBE6)
val OnPrimaryContainerLight = Color(0xFF153B31)
val SecondaryLight = Color(0xFF53627F)
val OnSecondaryLight = Color(0xFFFFFFFF)
val SecondaryContainerLight = Color(0xFFE4E8F2)
val OnSecondaryContainerLight = Color(0xFF26324A)
// Iris: the Smart suggestion mark only (2026-10-09). Text on surface 6.8:1.
val SmartLight = Color(0xFF5B4CB0)
val SmartContainerLight = Color(0xFFECE9FB)
val TertiaryLight = Color(0xFF6F7C8D)
val OnTertiaryLight = Color(0xFFFFFFFF)
val TertiaryContainerLight = Color(0xFFD2D9E1)
val OnTertiaryContainerLight = Color(0xFF344050)
val BackgroundLight = Color(0xFFF5F7FA)
val SurfaceLowestLight = Color(0xFFFFFFFF)
val SurfaceLowLight = Color(0xFFF0F3F7)
val SurfaceLight = Color(0xFFFFFFFF)
val SurfaceRaisedLight = Color(0xFFE8EDF3)
val SurfaceHighLight = SurfaceRaisedLight
val SurfaceHighestLight = Color(0xFFDDE3EA)
val SurfaceAltLight = SurfaceLight
val SurfaceMutedLight = SurfaceLowLight
val OnSurfaceLight = Color(0xFF17202B)
val OnSurfaceVariantLight = Color(0xFF536172)
val DividerLight = Color(0xFFD2D9E1)
val BorderSoftLight = DividerLight
val DocumentThumbnailBorderLight = Color.Black.copy(alpha = 0.08f)
val DocumentPillContainerLight = SurfaceLowLight
val DocumentPillBorderLight = DividerLight
val FolderChipContainerLight = DocumentPillContainerLight
val FolderChipContentLight = OnSurfaceVariantLight
val OutlineLight = Color(0xFFAEB9C6)
val OutlineVariantLight = DividerLight
val OutlineStrongLight = Color(0xFF7F8B9A)
val SelectedContainerLight = PrimaryContainerLight
val OnSelectedContainerLight = OnPrimaryContainerLight
val ErrorLight = Color(0xFF9E3E3E)
val OnErrorLight = Color(0xFFFFFFFF)
val ErrorContainerLight = Color(0xFFF2DADA)
val OnErrorContainerLight = Color(0xFF410002)
val WarningLight = Color(0xFF8A5A1F)
val WarningContainerLight = Color(0xFFF3E4CF)
val OnWarningContainerLight = Color(0xFF3A1C02)
val TextSubLight = OnSurfaceVariantLight
val TextMutedLight = Color(0xFF647184)
val TextTertiaryLight = TextMutedLight
val TextDisabledLight = Color(0xFF8C96A3)
val IconPrimaryLight = Color(0xFF344050)
val IconSecondaryLight = Color(0xFF6F7C8D)
val SuccessLight = PrimaryLight
val SuccessContainerLight = PrimaryContainerLight
val OnSuccessLight = Color(0xFFFFFFFF)
val OnSuccessContainerLight = OnPrimaryContainerLight
val InverseSurfaceLight = Color(0xFF20262D)
val InverseOnSurfaceLight = Color(0xFFF3F5F7)
val InversePrimaryLight = Color(0xFF8FC7B8)
val ScrimLight = Color(0xFF000000)
val PreviewOverlayBase = Color(0xFF0F1A23)

// --- Quiet Professional Dark Theme ---
// Final dark tokens: Obsidian surfaces with Sage action emphasis and Steel intelligence.
val PrimaryDark = Color(0xFF8FC7B8)
val PrimaryPressedDark = Color(0xFF77B7A7)
val OnPrimaryDark = Color(0xFF052016)
val PrimaryContainerDark = Color(0xFF183C33)
val OnPrimaryContainerDark = Color(0xFFC7E5DC)
val SecondaryDark = Color(0xFFA8B4D6)
val OnSecondaryDark = Color(0xFF0B1238)
val SecondaryContainerDark = Color(0xFF2B344C)
val OnSecondaryContainerDark = Color(0xFFDCE2F5)
// Iris: the Smart suggestion mark only (2026-10-09). Text on surface 7.8:1.
val SmartDark = Color(0xFFB8ABF5)
val SmartContainerDark = Color(0xFF2F2A4F)
val TertiaryDark = Color(0xFFA5B0BE)
val OnTertiaryDark = Color(0xFF111722)
val TertiaryContainerDark = Color(0xFF273140)
val OnTertiaryContainerDark = Color(0xFFCED6DF)
// Surface ladder: each step keeps the same blue-neutral hue and only moves
// luminance, so adjacent levels stay perceptible (~1.2:1) without a border.
val BackgroundDark = Color(0xFF090D12)
val SurfaceLowestDark = Color(0xFF070A0E)
val SurfaceDark = Color(0xFF182130)
val SurfaceLowDark = Color(0xFF101720)
val SurfaceRaisedDark = Color(0xFF27334A)
val SurfaceHighDark = SurfaceRaisedDark
val SurfaceHighestDark = Color(0xFF33415C)
val SurfaceMutedDark = SurfaceLowDark
val SurfaceAltDark = SurfaceRaisedDark
val OnSurfaceDark = Color(0xFFF3F6FA)
val OnSurfaceVariantDark = Color(0xFFB6C1D0)
val TextMutedDark = Color(0xFF8C99AA)
val BorderSoftDark = Color(0xFF44526A)
val DividerDark = Color(0xFF35425A)
val DocumentThumbnailBorderDark = Color.White.copy(alpha = 0.14f)
val FolderChipContainerDark = Color.Transparent
val FolderChipContentDark = TextMutedDark
val OutlineDark = BorderSoftDark
val OutlineVariantDark = DividerDark
val OutlineStrongDark = Color(0xFF66748A)
val SelectedContainerDark = PrimaryContainerDark
val OnSelectedContainerDark = OnPrimaryContainerDark
val TextSubDark = OnSurfaceVariantDark
val TextTertiaryDark = TextMutedDark
val TextDisabledDark = Color(0xFF647080)
val IconPrimaryDark = Color(0xFFD7DEE7)
val IconSecondaryDark = TextMutedDark
val ErrorDark = Color(0xFFE08A8A)
val OnErrorDark = Color(0xFF320008)
val ErrorContainerDark = Color(0xFF462323)
val OnErrorContainerDark = Color(0xFFFFD9DE)
val WarningDark = Color(0xFFD2A66D)
val WarningContainerDark = Color(0xFF3B2B18)
val OnWarningContainerDark = Color(0xFFFFDDB7)
val SuccessDark = PrimaryDark
val OnSuccessDark = OnPrimaryDark
val SuccessContainerDark = PrimaryContainerDark
val OnSuccessContainerDark = OnPrimaryContainerDark
val InverseSurfaceDark = Color(0xFFE9ECEF)
val InverseOnSurfaceDark = Color(0xFF111827)
val InversePrimaryDark = PrimaryLight
val ScrimDark = Color(0xFF000000)
val SelectedSurfaceLight = SelectedContainerLight
val PressedSurfaceLight = Color(0xFFE8F0EC)
val FocusedBorderLight = PrimaryLight
val SelectedSurfaceDark = SelectedContainerDark
val PressedSurfaceDark = Color(0xFF212C3E)
val FocusedBorderDark = PrimaryDark
val FabContainerLight = PrimaryLight
val FabContentLight = OnPrimaryLight
val FabContainerDark = PrimaryDark
val FabContentDark = OnPrimaryDark

// --- Bottom navigation shell ---
val BottomNavContainerLight = SurfaceLight
val BottomNavBorderLight = DividerLight
val BottomNavContentLight = OnSurfaceVariantLight
val BottomNavSelectedContainerLight = PrimaryContainerLight
val BottomNavSelectedContentLight = PrimaryLight
val BottomNavScanTopLight = PrimaryLight
val BottomNavScanBottomLight = PrimaryLight
val BottomNavScanContentLight = Color(0xFFFFFFFF)

val BottomNavContainerDark = SurfaceRaisedDark
// The Fill and Sign editor's active tool on its Grafit bar (SurfaceRaisedDark); light uses SurfaceLight.
// Picked from the A065 Compose render of the bar (plan 2.4, 2026-10-24).
val EditorToolIndicatorDark = Color(0xFF3D4C6A)
// Just above the page (BackgroundDark #090D12): #181A1D and #121519 stood out as a heavy block (2026-09-30).
val BottomShellSurfaceDark = Color(0xFF0C0F13)
val BottomNavBorderDark = BorderSoftDark
val BottomNavContentDark = OnSurfaceVariantDark
val BottomNavSelectedContainerDark = PrimaryContainerDark
val BottomNavSelectedContentDark = OnSelectedContainerDark
val BottomNavScanTopDark = PrimaryDark
val BottomNavScanBottomDark = PrimaryPressedDark
val BottomNavScanContentDark = OnPrimaryDark

// --- Semantic & Status ---
val ErrorRed = ErrorDark
val WarningAmber = WarningDark
val InfoBlue = SecondaryDark

val BadgePendingContentLight = WarningLight
// Saved-document deadline mark: the muted amber of the shared warning family.
val BadgeDeadlineContentLight = WarningLight
val OverdueContentLight = Color(0xFF8C2B12)
val BadgeSuccessContainerLight = PrimaryContainerLight
val BadgeSuccessContentLight = PrimaryLight
val BadgeProcessingContainerLight = SecondaryContainerLight
val BadgeProcessingContentLight = SecondaryLight
// The favorite star sits bare on a PDF page, which is paper in both themes: a gold fill inside a
// gold-brown outline, the same pair in light and dark.
val FavoriteStarFill = WarningDark
val FavoriteStarOutline = WarningLight
val BadgeErrorContainerLight = Color(0xFFFCE8E6)
val BadgeErrorContentLight = ErrorLight

val BadgePendingContentDark = OnSurfaceVariantDark
val BadgeDeadlineContentDark = WarningDark
val OverdueContentDark = Color(0xFFFFB89C)
val BadgeSuccessContainerDark = PrimaryContainerDark
val BadgeSuccessContentDark = PrimaryDark
val BadgeProcessingContainerDark = SecondaryContainerDark
val BadgeProcessingContentDark = SecondaryDark
val BadgeErrorContainerDark = Color(0xFF4A1F1D)
val BadgeErrorContentDark = Color(0xFFFFB4AB)
