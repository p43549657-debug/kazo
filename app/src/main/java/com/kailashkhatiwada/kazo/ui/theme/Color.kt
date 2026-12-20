package com.kailashkhatiwada.kazo.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush

// Kazo template palette: deep navy/indigo + violet (names kept for compatibility)
val Zinc950 = Color(0xFF0A0A1C) // Main Background
val Zinc900 = Color(0xFF12122B) // Surface / Cards
val Zinc800 = Color(0xFF1C1C3A) // Borders / Accents
val Zinc700 = Color(0xFF2A2A52) // Secondary Elements
val Zinc600 = Color(0xFF6B6B8F) // Muted Text
val Zinc500 = Color(0xFF8E8EB3) // Disabled / Hints
val Zinc400 = Color(0xFFA5A5C4) // Secondary Text
val Zinc300 = Color(0xFFC9C9E0)
val Zinc200 = Color(0xFFDDDDF0)
val Zinc100 = Color(0xFFECECF7)
val Zinc50 = Color(0xFFF5F5FC)  // Primary Text

val Emerald500 = Color(0xFF8B5CF6) // Primary Accent
val Emerald400 = Color(0xFFA78BFA) // Lighter Accent
val Emerald600 = Color(0xFF7C3AED)

val ErrorRed = Color(0xFFEF4444)
val OverlayBlack = Color(0xCC000000)

// Backward Compatibility Aliases for existing code that hasn't been refactored yet
val PureBlack = Zinc950
val DeepestCharcoal = Zinc800
val SurfaceDark = Zinc900
val ElectricViolet = Emerald500 // Primary accent: violet
val ElectricVioletDark = Emerald600
val NeonPink = Color(0xFFFF2E63)
val NeonCyan = Color(0xFFA78BFA)
val TextPrimary = Zinc50
val TextSecondary = Zinc400
val TextMuted = Zinc600

// Gradients
val PlayerGradientStart = Color(0xFF2E1065) // Deep Emerald for player background

val MainGradient = Brush.verticalGradient(
    colors = listOf(Zinc950, Zinc900)
)