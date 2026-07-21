package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.ui.graphics.Color

// --- Soft Premium Paper Light Theme ---
// A quiet off-white canvas lets white document surfaces carry hierarchy.
// Green is reserved for actions and selected states, not large containers.
val PrimaryLight = Color(0xFF176B48)
val PrimaryPressedLight = Color(0xFF12593D)
val OnPrimaryLight = Color(0xFFFFFFFF)
val PrimaryContainerLight = Color(0xFFE7F4EC)
val OnPrimaryContainerLight = PrimaryLight
val SecondaryLight = Color(0xFF2E3B7C)
val OnSecondaryLight = Color(0xFFFFFFFF)
val SecondaryContainerLight = Color(0xFFE2E6F5)
val OnSecondaryContainerLight = Color(0xFF263165)
val TertiaryLight = Color(0xFF56625B)
val OnTertiaryLight = Color(0xFFFFFFFF)
val TertiaryContainerLight = Color(0xFFF2F6F3)
val OnTertiaryContainerLight = Color(0xFF374151)
val BackgroundLight = Color(0xFFF3F3F3)
val SurfaceLowestLight = BackgroundLight
val SurfaceLowLight = Color(0xFFF8FAF8)
val SurfaceLight = Color(0xFFFFFFFF)
val SurfaceRaisedLight = Color(0xFFFFFFFF)
val SurfaceHighLight = SurfaceRaisedLight
val SurfaceHighestLight = SurfaceLight
val SurfaceBrightLight = Color(0xFFFFFFFF)
val SurfaceAltLight = SurfaceLight
val SurfaceMutedLight = Color(0xFFF2F6F3)
val OnSurfaceLight = Color(0xFF111827)
val OnSurfaceVariantLight = Color(0xFF374151)
val BorderSoftLight = Color(0xFFE5E9E6)
val DividerLight = Color(0xFFE8ECE9)
val DocumentThumbnailBorderLight = Color.Black.copy(alpha = 0.08f)
val DocumentPillContainerLight = Color(0xFFF1F7F3)
val DocumentPillBorderLight = Color(0xFFDCEBE2)
val FolderChipContainerLight = Color(0xFFE3F7EC)
val FolderChipContentLight = Color(0xFF175E3C)
val OutlineLight = Color(0xFFEDF0EE)
val OutlineVariantLight = OutlineLight
val OutlineStrongLight = BorderSoftLight
val SelectedContainerLight = PrimaryContainerLight
val OnSelectedContainerLight = OnPrimaryContainerLight
val ErrorLight = Color(0xFFB3261E)
val OnErrorLight = Color(0xFFFFFFFF)
val ErrorContainerLight = Color(0xFFFBE5E2)
val OnErrorContainerLight = Color(0xFF8C1D18)
val WarningLight = Color(0xFFB7791F)
val OnWarningLight = Color(0xFFFFFFFF)
val WarningContainerLight = Color(0xFFFFE8B5)
val OnWarningContainerLight = Color(0xFF4A3000)
val TextSubLight = OnSurfaceVariantLight
val TextMutedLight = Color(0xFF56625B)
val TextTertiaryLight = TextMutedLight
val TextDisabledLight = OnSurfaceLight.copy(alpha = 0.38f)
val PlaceholderTextLight = TextTertiaryLight
val IconPrimaryLight = OnSurfaceLight
val IconSecondaryLight = TextMutedLight
val PrimaryContainerTextLight = OnSelectedContainerLight
val SuccessLight = Color(0xFF1F8A5B)
val SuccessContainerLight = Color(0xFFD5EBDD)
val OnSuccessLight = Color(0xFFFFFFFF)
val OnSuccessContainerLight = Color(0xFF0F4F32)
val ProcessingLight = SecondaryLight
val ProcessingContainerLight = SecondaryContainerLight
val FavoriteLight = Color(0xFF457326)
val FavoriteContainerLight = Color(0xFFEEF6DF)
val AccentLight = SecondaryLight
val AccentContainerLight = SecondaryContainerLight
val PremiumLight = SecondaryLight
val PremiumContainerLight = SecondaryContainerLight
val PremiumTextLight = OnSecondaryContainerLight
val InverseSurfaceLight = Color(0xFF20262D)
val InverseOnSurfaceLight = Color(0xFFF3F5F7)
val InversePrimaryLight = Color(0xFF49D792)
val ScrimLight = Color(0xFF000000)
val PreviewOverlayBase = Color(0xFF0F1A23)

// --- Premium Dark Theme ---
// Final dark tokens: ink surfaces with BeamDocs green reserved for interactive emphasis.
val PrimaryDark = Color(0xFF49D792)
val PrimaryPressedDark = Color(0xFF49D792)
val OnPrimaryDark = Color(0xFF06140E)
val PrimaryContainerDark = Color(0xFF123226)
val OnPrimaryContainerDark = PrimaryDark
val SecondaryDark = Color(0xFFAEBBFF)
val OnSecondaryDark = Color(0xFF101840)
val SecondaryContainerDark = Color(0xFF222A55)
val OnSecondaryContainerDark = Color(0xFFE2E6FF)
val TertiaryDark = Color(0xFF9EA8B3)
val OnTertiaryDark = Color(0xFF0B0D10)
val TertiaryContainerDark = Color(0xFF1A2026)
val OnTertiaryContainerDark = Color(0xFFBAC4CE)
val BackgroundDark = Color(0xFF0B0D10)
val SurfaceLowestDark = BackgroundDark
val SurfaceDark = Color(0xFF151A1F)
val SurfaceLowDark = SurfaceDark
val SurfaceRaisedDark = Color(0xFF20262D)
val SurfaceHighDark = SurfaceRaisedDark
val SurfaceHighestDark = Color(0xFF252C34)
val SurfaceBrightDark = Color(0xFF303842)
val SurfaceMutedDark = Color(0xFF1A2026)
val SurfaceAltDark = SurfaceRaisedDark
val OnSurfaceDark = Color(0xFFF3F5F7)
// Secondary text for dates, metadata and inactive labels.
val OnSurfaceVariantDark = Color(0xFFBAC4CE)
val TextMutedDark = Color(0xFFAEB8C2)
val BorderSoftDark = Color(0xFF303842)
val DividerDark = Color(0xFF26303A)
val DocumentThumbnailBorderDark = Color.White.copy(alpha = 0.14f)
val FolderChipContainerDark = Color(0xFF123226)
val FolderChipContentDark = PrimaryDark
val OutlineDark = Color(0xFF26303A)
val OutlineVariantDark = OutlineDark
val OutlineStrongDark = Color(0xFF3A4652)
val SelectedContainerDark = PrimaryContainerDark
val OnSelectedContainerDark = OnPrimaryContainerDark
val TextSubDark = OnSurfaceVariantDark
val TextTertiaryDark = Color(0xFF9EA8B3)
val TextDisabledDark = OnSurfaceDark.copy(alpha = 0.38f)
val PlaceholderTextDark = TextTertiaryDark
val IconPrimaryDark = OnSurfaceDark
val IconSecondaryDark = TextMutedDark
val ErrorDark = Color(0xFFFF6A6A)
val OnErrorDark = Color(0xFF230707)
val ErrorContainerDark = Color(0xFF3A1F22)
val OnErrorContainerDark = Color(0xFFFFD8D8)
val WarningDark = Color(0xFFFFB84D)
val OnWarningDark = Color(0xFF2A1800)
val WarningContainerDark = Color(0xFF3A2B18)
val OnWarningContainerDark = Color(0xFFFFD9A0)
val SuccessDark = PrimaryDark
val OnSuccessDark = OnPrimaryDark
val SuccessContainerDark = Color(0xFF143624)
val OnSuccessContainerDark = Color(0xFF7DDCA8)
val ProcessingDark = SecondaryDark
val ProcessingContainerDark = SecondaryContainerDark
val FavoriteDark = Color(0xFF9DD279)
val FavoriteContainerDark = Color(0xFF26331C)
val AccentDark = ProcessingDark
val AccentContainerDark = ProcessingContainerDark
val PremiumDark = SecondaryDark
val PremiumContainerDark = SecondaryContainerDark
val PremiumTextDark = OnSecondaryContainerDark
val InverseSurfaceDark = Color(0xFFE9ECEF)
val InverseOnSurfaceDark = Color(0xFF111827)
val InversePrimaryDark = PrimaryLight
val ScrimDark = Color(0xFF000000)
val SelectedSurfaceLight = SelectedContainerLight
val PressedSurfaceLight = Color(0xFFEEF3F0)
val FocusedBorderLight = PrimaryLight
val SelectedSurfaceDark = SelectedContainerDark
val PressedSurfaceDark = SurfaceRaisedDark
val FocusedBorderDark = PrimaryDark
val FabContainerLight = PrimaryLight
val FabContentLight = OnPrimaryLight
val FabContainerDark = PrimaryDark
val FabContentDark = OnPrimaryDark

// --- Bottom navigation shell ---
val BottomNavContainerLight = SurfaceLight
val BottomNavBorderLight = BorderSoftLight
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
val ErrorRed = Color(0xFFFF6A6A)
val WarningAmber = Color(0xFFFFB84D)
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
val BadgeProcessingContainerLight = ProcessingContainerLight
val BadgeProcessingContentLight = ProcessingLight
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
val BadgeProcessingContainerDark = ProcessingContainerDark
val BadgeProcessingContentDark = ProcessingDark
val BadgeFavoriteContainerDark = FavoriteContainerDark
val BadgeFavoriteContentDark = FavoriteDark
val BadgeErrorContainerDark = Color(0xFF4A1F1D)
val BadgeErrorContentDark = Color(0xFFFFB4AB)

// --- Legacy & Extras ---
val Teal400 = PrimaryDark
val Teal600 = PrimaryLight
val Teal900 = Color(0xFF002020)
val TealContainer = SelectedContainerLight
