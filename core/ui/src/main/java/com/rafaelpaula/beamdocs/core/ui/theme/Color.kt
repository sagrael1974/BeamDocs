package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.ui.graphics.Color

// --- Premium Light Theme ---
val PrimaryLight = Color(0xFF20794F)
val PrimaryPressedLight = Color(0xFF175E3C)
val OnPrimaryLight = Color(0xFFFFFFFF)
val BackgroundLight = Color(0xFFFAFAFA)
val SurfaceLight = Color(0xFFFFFFFF)
val SurfaceRaisedLight = SurfaceLight
val SurfaceAltLight = SurfaceLight
val SurfaceMutedLight = Color(0xFFF5F5F5)
val OnSurfaceLight = Color(0xFF1A1A1A)
val OnSurfaceVariantLight = Color(0xFF5C5C5C)
val BorderSoftLight = Color(0xFFE3E3E3)
val OutlineLight = BorderSoftLight
val OutlineStrongLight = BorderSoftLight
val SelectedContainerLight = Color(0xFFE3F7EC)
val OnSelectedContainerLight = PrimaryLight
val ErrorLight = Color(0xFFB3261E)
val WarningLight = Color(0xFFB7791F)
val TextSubLight = OnSurfaceVariantLight
val TextMutedLight = Color(0xFF8C8C8C)
val TextTertiaryLight = TextMutedLight
val PrimaryContainerTextLight = OnSelectedContainerLight
val SuccessLight = Color(0xFF1F8A5B)
val SuccessContainerLight = Color(0xFFD5EBDD)
val ErrorContainerLight = Color(0xFFFBE5E2)
val PremiumLight = Color(0xFFB7791F)
val PremiumContainerLight = Color(0xFFFFE8B5)
val PremiumTextLight = Color(0xFF4A3000)
val PreviewOverlayBase = Color(0xFF0F1A23)

// --- Premium Dark Theme ---
// Final dark tokens: neutral app surfaces with mint reserved for interactive emphasis.
val PrimaryDark = Color(0xFF76E4B1)
val PrimaryPressedDark = Color(0xFF4BCF91)
val OnPrimaryDark = Color(0xFF0F2A1D)
val BackgroundDark = Color(0xFF121212)
val SurfaceDark = Color(0xFF1C1C1C)
val SurfaceRaisedDark = Color(0xFF242424)
val SurfaceMutedDark = Color(0xFF1C1C1C)
val SurfaceAltDark = SurfaceRaisedDark
val OnSurfaceDark = Color(0xFFF2F2F2)
// Secondary text for dates, metadata and inactive labels.
val OnSurfaceVariantDark = Color(0xFFA8A8A8)
val TextMutedDark = Color(0xFF6E6E6E)
val BorderSoftDark = Color(0xFF2E2E2E)
val OutlineDark = BorderSoftDark
val OutlineStrongDark = BorderSoftDark
val SelectedContainerDark = Color(0xFF16332A)
val OnSelectedContainerDark = PrimaryDark
val TextSubDark = OnSurfaceVariantDark
val TextTertiaryDark = TextMutedDark
val ErrorDark = Color(0xFFE05252)
val OnErrorDark = Color(0xFF4D1605)
val ErrorContainerDark = Color(0xFF6D2D1A)
val OnErrorContainerDark = Color(0xFFFFDAD2)
val SuccessDark = Color(0xFF4DB6AC)
val PremiumDark = Color(0xFF4DB6AC)
val SelectedSurfaceLight = SelectedContainerLight
val PressedSurfaceLight = SelectedContainerLight
val FocusedBorderLight = PrimaryLight
val SelectedSurfaceDark = SelectedContainerDark
val PressedSurfaceDark = SurfaceRaisedDark
val FocusedBorderDark = PrimaryDark
val FabContainerLight = PrimaryLight
val FabContentLight = OnPrimaryLight
val FabContainerDark = PrimaryDark
val FabContentDark = OnPrimaryDark

// --- Bottom navigation shell ---
val BottomNavContainerLight = SurfaceRaisedLight
val BottomNavBorderLight = BorderSoftLight
val BottomNavContentLight = OnSurfaceVariantLight
val BottomNavSelectedContainerLight = SelectedContainerLight
val BottomNavSelectedContentLight = PrimaryLight
val BottomNavScanTopLight = PrimaryLight
val BottomNavScanBottomLight = PrimaryLight
val BottomNavScanContentLight = Color(0xFFFFFFFF)
val BottomNavScanHaloLight = Color(0xFFFFFFFF)

val BottomNavContainerDark = SurfaceRaisedDark
val BottomNavBorderDark = BorderSoftDark
val BottomNavContentDark = OnSurfaceVariantDark
val BottomNavSelectedContainerDark = SelectedSurfaceDark
val BottomNavSelectedContentDark = OnSelectedContainerDark
val BottomNavScanTopDark = PrimaryDark
val BottomNavScanBottomDark = PrimaryPressedDark
val BottomNavScanContentDark = OnPrimaryDark
val BottomNavScanHaloDark = BackgroundDark

// --- Semantic & Status ---
val SuccessGreen = SuccessLight
val ErrorRed = ErrorLight
val WarningAmber = Color(0xFFB7791F)

val BadgePendingContainerLight = Color(0xFFFFF1C7)
val BadgePendingContentLight = Color(0xFF6B4A00)
val BadgePdfContainerLight = Color(0xFFDDEBFF)
val BadgePdfContentLight = Color(0xFF164B8F)
val BadgeDeadlineContainerLight = Color(0xFFF3E8FF)
val BadgeDeadlineContentLight = Color(0xFF5B2A86)
val OverdueContainerLight = Color(0xFFFFEDE5)
val OverdueContentLight = Color(0xFF8C2B12)
val OverdueBorderLight = Color(0xFFF2B39B)
val BadgeSuccessContainerLight = Color(0xFFDDF4E7)
val BadgeSuccessContentLight = Color(0xFF176C43)
val BadgeErrorContainerLight = Color(0xFFFCE8E6)
val BadgeErrorContentLight = ErrorLight

val BadgePendingContainerDark = SurfaceAltDark
val BadgePendingContentDark = OnSurfaceVariantDark
val BadgePdfContainerDark = Color(0xFF17314F)
val BadgePdfContentDark = Color(0xFFA8CFFF)
val BadgeDeadlineContainerDark = Color(0xFF33264A)
val BadgeDeadlineContentDark = Color(0xFFD8B8FF)
val OverdueContainerDark = Color(0xFF3A2118)
val OverdueContentDark = Color(0xFFFFB89C)
val OverdueBorderDark = Color(0xFF7A3F2B)
val BadgeSuccessContainerDark = Color(0xFF143624)
val BadgeSuccessContentDark = Color(0xFF7DDCA8)
val BadgeErrorContainerDark = Color(0xFF4A1F1D)
val BadgeErrorContentDark = Color(0xFFFFB4AB)

// --- Legacy & Extras ---
val Teal400 = PrimaryDark
val Teal600 = PrimaryLight
val Teal900 = Color(0xFF002020)
val TealContainer = SelectedContainerLight
