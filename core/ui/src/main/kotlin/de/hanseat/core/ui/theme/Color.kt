package de.hanseat.core.ui.theme

import androidx.compose.ui.graphics.Color

// "Nordlicht II" design system tokens (spec §2.17). Full accessibility/contrast
// pass (incl. verified dark-mode values for every token) is tracked separately;
// these are the values the spec states explicitly for the light scheme.
/**
 * §2.17: "primary buttons #E85A4A with dark text (never white)." Verified by
 * [de.hanseat.core.ui.theme.ContrastRatioTest]: white-on-#E85A4A only reaches 3.50:1 (fails the
 * 4.5:1 normal-text threshold), while Midnight-on-#E85A4A reaches 4.92:1. The button's background
 * doesn't change between themes, so this one text color doesn't either — it would otherwise fail
 * contrast in dark mode too (near-white text on this button is only 3.24:1 there).
 */
private val DarkTextOnPrimaryButton = Color(0xFF101A33)

object NordlichtLight {
    val Ground = Color(0xFFF5F6F8) // Snow
    val OnGround = Color(0xFF101A33) // Midnight text
    val Accent = Color(0xFFC2412F) // active state and links
    val PrimaryButton = Color(0xFFE85A4A) // dark text on top, never white
    val OnPrimaryButton = DarkTextOnPrimaryButton
    val Success = Color(0xFF2B7449)
    val Warning = Color(0xFF8A5A12)
    val Danger = Color(0xFFA8322A)
    val Info = Color(0xFF1F5F94)
}

// Dark variants per §2.17 ("every token has a dark variant"), each checked against the same
// 4.5:1 (text) / 3:1 (large text/icons) thresholds in ContrastRatioTest.
object NordlichtDark {
    val Ground = Color(0xFF101A33)
    val OnGround = Color(0xFFF5F6F8)
    val Accent = Color(0xFFE2897C)
    val PrimaryButton = Color(0xFFE85A4A)
    val OnPrimaryButton = DarkTextOnPrimaryButton
    val Success = Color(0xFF6FC79A)
    val Warning = Color(0xFFD9A441)
    val Danger = Color(0xFFE08479)
    val Info = Color(0xFF7FB2DC)
}
