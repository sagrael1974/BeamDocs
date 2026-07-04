package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.ui.graphics.Color

// --- Premium Light Theme ---
val PrimaryLight = Color(0xFF1D4ED8)
val PrimaryPressedLight = Color(0xFF1E40AF)
val OnPrimaryLight = Color(0xFFFFFFFF)
val BackgroundLight = Color(0xFFFCFCFD)
val SurfaceLight = Color(0xFFFFFFFF)
val SurfaceRaisedLight = Color(0xFFF6F8FB)
val SurfaceAltLight = Color(0xFFF1F5F9)
val SurfaceMutedLight = Color(0xFFF6F8FB)
val OnSurfaceLight = Color(0xFF141923)
val OnSurfaceVariantLight = Color(0xFF5B6472)
val BorderSoftLight = Color(0xFFE1E7EF)
val OutlineLight = Color(0xFFE1E7EF)
val OutlineStrongLight = Color(0xFF7B8797)
val SelectedContainerLight = Color(0xFFDBEAFE)
val OnSelectedContainerLight = Color(0xFF1E3A8A)
val ErrorLight = Color(0xFFB3261E)
val WarningLight = Color(0xFFB7791F)
val TextSubLight = Color(0xFF48534F)
val TextTertiaryLight = OnSurfaceVariantLight
val PrimaryContainerTextLight = OnSelectedContainerLight
val SuccessLight = Color(0xFF1F8A5B)
val SuccessContainerLight = Color(0xFFD5EBDD)
val ErrorContainerLight = Color(0xFFFBE5E2)
val PremiumLight = Color(0xFFB7791F)
val PremiumContainerLight = Color(0xFFFFE8B5)
val PremiumTextLight = Color(0xFF4A3000)
val PreviewOverlayBase = Color(0xFF0F1A23)

// --- Premium Dark Theme ---
// Final dark tokens: neutral app surfaces with emerald reserved for interactive emphasis.
val PrimaryDark = Color(0xFF2E9E6B)
val PrimaryPressedDark = Color(0xFF247F56)
val OnPrimaryDark = Color(0xFF061A12)
val BackgroundDark = Color(0xFF131313)
val SurfaceDark = Color(0xFF1E1E1E)
val SurfaceRaisedDark = Color(0xFF242424)
val SurfaceMutedDark = Color(0xFF1A1A1A)
val SurfaceAltDark = Color(0xFF1E1E1E)
val OnSurfaceDark = Color(0xFFF0EDE8)
// Secondary text (dates, metadata, inactive labels) — spec's "outline" token, #9a9a9a.
val OnSurfaceVariantDark = Color(0xFF9A9A9A)
val BorderSoftDark = Color(0xFF3A3A3A)
val OutlineDark = BorderSoftDark
val OutlineStrongDark = Color(0xFF95908B)
val SelectedContainerDark = Color(0xFF123A29)
val OnSelectedContainerDark = Color(0xFFC8F5DD)
val TextSubDark = OnSurfaceVariantDark
val TextTertiaryDark = OnSurfaceVariantDark
val ErrorDark = Color(0xFFE05252)
val OnErrorDark = Color(0xFF4D1605)
val ErrorContainerDark = Color(0xFF6D2D1A)
val OnErrorContainerDark = Color(0xFFFFDAD2)
val SuccessDark = Color(0xFF4DB6AC)
val PremiumDark = Color(0xFF4DB6AC)
val SelectedSurfaceLight = SelectedContainerLight
val PressedSurfaceLight = Color(0xFFE5F1EE)
val FocusedBorderLight = PrimaryLight
val SelectedSurfaceDark = SelectedContainerDark
val PressedSurfaceDark = Color(0xFF303030)
val FocusedBorderDark = PrimaryDark
val FabContainerLight = PrimaryLight
val FabContentLight = OnPrimaryLight
val FabContainerDark = PrimaryDark
val FabContentDark = OnPrimaryDark

// --- Bottom navigation shell ---
val BottomNavContainerLight = SurfaceRaisedLight
val BottomNavBorderLight = BorderSoftLight
val BottomNavContentLight = OnSurfaceVariantLight
val BottomNavSelectedContainerLight = Color(0xFFEAF1FF)
val BottomNavSelectedContentLight = Color(0xFF365A8C)
val BottomNavScanTopLight = Color(0xFF2563EB)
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
val BadgeSuccessContainerDark = Color(0xFF143624)
val BadgeSuccessContentDark = Color(0xFF7DDCA8)
val BadgeErrorContainerDark = Color(0xFF4A1F1D)
val BadgeErrorContentDark = Color(0xFFFFB4AB)

// --- Legacy & Extras ---
val Teal400 = PrimaryDark
val Teal600 = PrimaryLight
val Teal900 = Color(0xFF002020)
val TealContainer = SelectedContainerLight
