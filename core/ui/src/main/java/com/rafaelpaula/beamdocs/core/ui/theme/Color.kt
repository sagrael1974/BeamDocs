package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.ui.graphics.Color

// --- Soft Premium Paper Light Theme ---
// A quiet off-white canvas lets white document surfaces carry hierarchy.
// Green is reserved for actions and selected states, not large containers.
val PrimaryLight = Color(0xFF176B48)
val PrimaryPressedLight = Color(0xFF12593D)
val OnPrimaryLight = Color(0xFFFFFFFF)
val BackgroundLight = Color(0xFFF3F3F3)
val SurfaceLight = Color(0xFFFFFFFF)
val SurfaceRaisedLight = Color(0xFFFFFFFF)
val SurfaceAltLight = SurfaceLight
val SurfaceMutedLight = Color(0xFFF2F6F3)
val OnSurfaceLight = Color(0xFF111827)
val OnSurfaceVariantLight = Color(0xFF374151)
val BorderSoftLight = Color(0xFFE5E9E6)
val DocumentThumbnailBorderLight = Color.Black.copy(alpha = 0.08f)
val DocumentPillContainerLight = Color(0xFFF1F7F3)
val DocumentPillBorderLight = Color(0xFFDCEBE2)
val FolderChipContainerLight = Color(0xFFE3F7EC)
val FolderChipContentLight = Color(0xFF175E3C)
val OutlineLight = Color(0xFFEDF0EE)
val OutlineStrongLight = BorderSoftLight
val SelectedContainerLight = Color(0xFFE7F4EC)
val OnSelectedContainerLight = PrimaryLight
val ErrorLight = Color(0xFFB3261E)
val WarningLight = Color(0xFFB7791F)
val TextSubLight = OnSurfaceVariantLight
val TextMutedLight = Color(0xFF56625B)
val TextTertiaryLight = TextMutedLight
val PrimaryContainerTextLight = OnSelectedContainerLight
val SuccessLight = Color(0xFF1F8A5B)
val SuccessContainerLight = Color(0xFFD5EBDD)
val ProcessingLight = Color(0xFF2563EB)
val ProcessingContainerLight = Color(0xFFDDEBFF)
val FavoriteLight = Color(0xFF457326)
val FavoriteContainerLight = Color(0xFFEEF6DF)
val AccentLight = Color(0xFF2E3B7C)
val AccentContainerLight = Color(0xFFE2E6F5)
val ErrorContainerLight = Color(0xFFFBE5E2)
val PremiumLight = Color(0xFFB7791F)
val PremiumContainerLight = Color(0xFFFFE8B5)
val PremiumTextLight = Color(0xFF4A3000)
val PreviewOverlayBase = Color(0xFF0F1A23)

// --- Premium Dark Theme ---
// Final dark tokens: ink surfaces with BeamDocs green reserved for interactive emphasis.
val PrimaryDark = Color(0xFF49D792)
val PrimaryPressedDark = Color(0xFF49D792)
val OnPrimaryDark = Color(0xFF06140E)
val BackgroundDark = Color(0xFF0B0D10)
val SurfaceDark = Color(0xFF151A1F)
val SurfaceRaisedDark = Color(0xFF20262D)
val SurfaceMutedDark = Color(0xFF1A2026)
val SurfaceAltDark = SurfaceRaisedDark
val OnSurfaceDark = Color(0xFFF3F5F7)
// Secondary text for dates, metadata and inactive labels.
val OnSurfaceVariantDark = Color(0xFFBAC4CE)
val TextMutedDark = Color(0xFFAEB8C2)
val BorderSoftDark = Color(0xFF303842)
val DocumentThumbnailBorderDark = Color.White.copy(alpha = 0.14f)
val FolderChipContainerDark = Color(0xFF123226)
val FolderChipContentDark = PrimaryDark
val OutlineDark = Color(0xFF26303A)
val OutlineStrongDark = Color(0xFF3A4652)
val SelectedContainerDark = Color(0xFF123226)
val OnSelectedContainerDark = PrimaryDark
val TextSubDark = OnSurfaceVariantDark
val TextTertiaryDark = Color(0xFF9EA8B3)
val ErrorDark = Color(0xFFFF6A6A)
val OnErrorDark = Color(0xFF230707)
val ErrorContainerDark = Color(0xFF3A1F22)
val OnErrorContainerDark = Color(0xFFFFD8D8)
val SuccessDark = PrimaryDark
val ProcessingDark = Color(0xFF6EA8FF)
val ProcessingContainerDark = Color(0xFF14263E)
val FavoriteDark = Color(0xFF9DD279)
val FavoriteContainerDark = Color(0xFF26331C)
val AccentDark = ProcessingDark
val AccentContainerDark = ProcessingContainerDark
val PremiumDark = Color(0xFFFFB84D)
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
val InfoBlue = Color(0xFF6EA8FF)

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
