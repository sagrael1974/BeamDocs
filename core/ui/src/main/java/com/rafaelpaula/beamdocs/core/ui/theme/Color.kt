package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.ui.graphics.Color

// --- Obsidian + Mint + Indigo Light Theme ---
// Neutral paper surfaces carry the app; Mint is reserved for actions and selection.
val PrimaryLight = Color(0xFF0D7F52)
val PrimaryPressedLight = Color(0xFF0A6E47)
val OnPrimaryLight = Color(0xFFFFFFFF)
val PrimaryContainerLight = Color(0xFFC9FBE3)
val OnPrimaryContainerLight = Color(0xFF063520)
val SecondaryLight = Color(0xFF4F5FD3)
val OnSecondaryLight = Color(0xFFFFFFFF)
val SecondaryContainerLight = Color(0xFFE0E4FF)
val OnSecondaryContainerLight = Color(0xFF181E55)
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
val SurfaceBrightLight = Color(0xFFFFFFFF)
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
val ErrorLight = Color(0xFFBA1A1A)
val OnErrorLight = Color(0xFFFFFFFF)
val ErrorContainerLight = Color(0xFFFFDAD6)
val OnErrorContainerLight = Color(0xFF410002)
val WarningLight = Color(0xFFA65A16)
val OnWarningLight = Color(0xFFFFFFFF)
val WarningContainerLight = Color(0xFFFFE5C4)
val OnWarningContainerLight = Color(0xFF3A1C02)
val TextSubLight = OnSurfaceVariantLight
val TextMutedLight = Color(0xFF647184)
val TextTertiaryLight = TextMutedLight
val TextDisabledLight = Color(0xFF8C96A3)
val PlaceholderTextLight = TextTertiaryLight
val IconPrimaryLight = Color(0xFF344050)
val IconSecondaryLight = Color(0xFF6F7C8D)
val PrimaryContainerTextLight = OnSelectedContainerLight
val SuccessLight = PrimaryLight
val SuccessContainerLight = PrimaryContainerLight
val OnSuccessLight = Color(0xFFFFFFFF)
val OnSuccessContainerLight = OnPrimaryContainerLight
val FavoriteLight = Color(0xFF457326)
val FavoriteContainerLight = Color(0xFFEEF6DF)
val InverseSurfaceLight = Color(0xFF20262D)
val InverseOnSurfaceLight = Color(0xFFF3F5F7)
val InversePrimaryLight = Color(0xFF55E6A5)
val ScrimLight = Color(0xFF000000)
val PreviewOverlayBase = Color(0xFF0F1A23)

// --- Obsidian + Mint + Indigo Dark Theme ---
// Final dark tokens: Obsidian surfaces with Mint action emphasis and Indigo intelligence.
val PrimaryDark = Color(0xFF55E6A5)
val PrimaryPressedDark = Color(0xFF34D58C)
val OnPrimaryDark = Color(0xFF052016)
val PrimaryContainerDark = Color(0xFF123A2B)
val OnPrimaryContainerDark = Color(0xFFA7F5D0)
val SecondaryDark = Color(0xFF7C8CFF)
val OnSecondaryDark = Color(0xFF0B1238)
val SecondaryContainerDark = Color(0xFF242B5A)
val OnSecondaryContainerDark = Color(0xFFDDE1FF)
val TertiaryDark = Color(0xFFA5B0BE)
val OnTertiaryDark = Color(0xFF111722)
val TertiaryContainerDark = Color(0xFF273140)
val OnTertiaryContainerDark = Color(0xFFCED6DF)
val BackgroundDark = Color(0xFF090D12)
val SurfaceLowestDark = Color(0xFF070A0E)
val SurfaceDark = Color(0xFF111722)
val SurfaceLowDark = Color(0xFF0D1219)
val SurfaceRaisedDark = Color(0xFF192131)
val SurfaceHighDark = SurfaceRaisedDark
val SurfaceHighestDark = Color(0xFF202A3B)
val SurfaceBrightDark = Color(0xFF263145)
val SurfaceMutedDark = SurfaceLowDark
val SurfaceAltDark = SurfaceRaisedDark
val OnSurfaceDark = Color(0xFFF3F6FA)
val OnSurfaceVariantDark = Color(0xFFB6C1D0)
val TextMutedDark = Color(0xFF8C99AA)
val BorderSoftDark = Color(0xFF3A4657)
val DividerDark = Color(0xFF273140)
val DocumentThumbnailBorderDark = Color.White.copy(alpha = 0.14f)
val FolderChipContainerDark = Color.Transparent
val FolderChipContentDark = TextMutedDark
val OutlineDark = BorderSoftDark
val OutlineVariantDark = DividerDark
val OutlineStrongDark = Color(0xFF596679)
val SelectedContainerDark = PrimaryContainerDark
val OnSelectedContainerDark = OnPrimaryContainerDark
val TextSubDark = OnSurfaceVariantDark
val TextTertiaryDark = TextMutedDark
val TextDisabledDark = Color(0xFF647080)
val PlaceholderTextDark = TextTertiaryDark
val IconPrimaryDark = Color(0xFFD7DEE7)
val IconSecondaryDark = TextMutedDark
val ErrorDark = Color(0xFFFF6B78)
val OnErrorDark = Color(0xFF320008)
val ErrorContainerDark = Color(0xFF4A1720)
val OnErrorContainerDark = Color(0xFFFFD9DE)
val WarningDark = Color(0xFFF2A65A)
val OnWarningDark = Color(0xFF2B1702)
val WarningContainerDark = Color(0xFF472B0F)
val OnWarningContainerDark = Color(0xFFFFDDB7)
val SuccessDark = PrimaryDark
val OnSuccessDark = OnPrimaryDark
val SuccessContainerDark = PrimaryContainerDark
val OnSuccessContainerDark = OnPrimaryContainerDark
val FavoriteDark = Color(0xFF9DD279)
val FavoriteContainerDark = Color(0xFF26331C)
val InverseSurfaceDark = Color(0xFFE9ECEF)
val InverseOnSurfaceDark = Color(0xFF111827)
val InversePrimaryDark = PrimaryLight
val ScrimDark = Color(0xFF000000)
val SelectedSurfaceLight = SelectedContainerLight
val PressedSurfaceLight = Color(0xFFE8F0EC)
val FocusedBorderLight = PrimaryLight
val SelectedSurfaceDark = SelectedContainerDark
val PressedSurfaceDark = Color(0xFF1D2635)
val FocusedBorderDark = PrimaryDark
val FabContainerLight = PrimaryLight
val FabContentLight = OnPrimaryLight
val FabContainerDark = PrimaryDark
val FabContentDark = OnPrimaryDark

// --- Bottom navigation shell ---
val BottomNavContainerLight = SurfaceLight
val BottomNavBorderLight = DividerLight
val BottomNavContentLight = OnSurfaceVariantLight
val BottomNavSelectedContainerLight = Color(0xFFDDF0E5)
val BottomNavSelectedContentLight = PrimaryLight
val BottomNavScanTopLight = PrimaryLight
val BottomNavScanBottomLight = PrimaryLight
val BottomNavScanContentLight = Color(0xFFFFFFFF)
val BottomNavScanHaloLight = Color(0xFFFFFFFF)

val BottomNavContainerDark = SurfaceRaisedDark
val BottomNavBorderDark = BorderSoftDark
val BottomNavContentDark = OnSurfaceVariantDark
val BottomNavSelectedContainerDark = Color(0xFF173D2D)
val BottomNavSelectedContentDark = OnSelectedContainerDark
val BottomNavScanTopDark = PrimaryDark
val BottomNavScanBottomDark = PrimaryPressedDark
val BottomNavScanContentDark = OnPrimaryDark
val BottomNavScanHaloDark = BackgroundDark

// --- Semantic & Status ---
val SuccessGreen = PrimaryDark
val ErrorRed = ErrorDark
val WarningAmber = WarningDark
val InfoBlue = SecondaryDark

val BadgePendingContainerLight = Color(0xFFFFF1C7)
val BadgePendingContentLight = Color(0xFF6B4A00)
val BadgePdfContainerLight = Color(0xFFDDEBFF)
val BadgePdfContentLight = Color(0xFF164B8F)
val BadgeDeadlineContainerLight = Color(0xFFE9ECF4)
val BadgeDeadlineContentLight = Color(0xFF3F4B66)
val OverdueContainerLight = Color(0xFFFFEDE5)
val OverdueContentLight = Color(0xFF8C2B12)
val OverdueBorderLight = Color(0xFFF2B39B)
val BadgeSuccessContainerLight = Color(0xFFDDF4E7)
val BadgeSuccessContentLight = Color(0xFF176C43)
val BadgeProcessingContainerLight = SecondaryContainerLight
val BadgeProcessingContentLight = SecondaryLight
val BadgeFavoriteContainerLight = FavoriteContainerLight
val BadgeFavoriteContentLight = FavoriteLight
val BadgeErrorContainerLight = Color(0xFFFCE8E6)
val BadgeErrorContentLight = ErrorLight

val BadgePendingContainerDark = SurfaceMutedDark
val BadgePendingContentDark = OnSurfaceVariantDark
val BadgePdfContainerDark = Color(0xFF17314F)
val BadgePdfContentDark = Color(0xFFA8CFFF)
val BadgeDeadlineContainerDark = Color(0xFF252A36)
val BadgeDeadlineContentDark = Color(0xFFB9C3DA)
val OverdueContainerDark = Color(0xFF3A2118)
val OverdueContentDark = Color(0xFFFFB89C)
val OverdueBorderDark = Color(0xFF7A3F2B)
val BadgeSuccessContainerDark = Color(0xFF143624)
val BadgeSuccessContentDark = Color(0xFF7DDCA8)
val BadgeProcessingContainerDark = SecondaryContainerDark
val BadgeProcessingContentDark = SecondaryDark
val BadgeFavoriteContainerDark = FavoriteContainerDark
val BadgeFavoriteContentDark = FavoriteDark
val BadgeErrorContainerDark = Color(0xFF4A1F1D)
val BadgeErrorContentDark = Color(0xFFFFB4AB)

// --- Migration aliases ---
// Keep these names until old call sites are deliberately migrated in a later
// screen-scoped cleanup. New UI should use Mint/primary, semantic status tokens
// or feature-local mappings instead of Teal* names.
val Teal400 = PrimaryDark
val Teal600 = PrimaryLight
val Teal900 = Color(0xFF002020)
val TealContainer = SelectedContainerLight
