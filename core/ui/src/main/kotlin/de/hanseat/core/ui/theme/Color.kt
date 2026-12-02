package de.hanseat.core.ui.theme

import androidx.compose.ui.graphics.Color

// "Nordlicht II" design system tokens (spec §2.17). Full accessibility/contrast
// pass (incl. verified dark-mode values for every token) is tracked separately;
// these are the values the spec states explicitly for the light scheme.
object NordlichtLight {
    val Ground = Color(0xFFF5F6F8) // Snow
    val OnGround = Color(0xFF101A33) // Midnight text
    val Accent = Color(0xFFC2412F) // active state and links
    val PrimaryButton = Color(0xFFE85A4A) // dark text on top, never white
    val Success = Color(0xFF2B7449)
    val Warning = Color(0xFF8A5A12)
    val Danger = Color(0xFFA8322A)
    val Info = Color(0xFF1F5F94)
}

// Placeholder dark variants pending the spec's own dark-mode token pass (§2.17: "every
// token has a dark variant"); revisit when the real values are defined.
object NordlichtDark {
    val Ground = Color(0xFF101A33)
    val OnGround = Color(0xFFF5F6F8)
    val Accent = Color(0xFFE2897C)
    val PrimaryButton = Color(0xFFE85A4A)
    val Success = Color(0xFF6FC79A)
    val Warning = Color(0xFFD9A441)
    val Danger = Color(0xFFE08479)
    val Info = Color(0xFF7FB2DC)
}
