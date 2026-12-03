package de.hanseat.core.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontFamily

/**
 * Material3's default type scale (sizes, weights, line heights) is kept as-is — only the font
 * face changes, so this never interferes with §2.17's Android-text-size-scaling rules, which
 * operate on the same sizes regardless of which font renders them.
 */
fun hanseatTypography(baseFontFamily: FontFamily): Typography {
    val defaults = Typography()
    return Typography(
        displayLarge = defaults.displayLarge.copy(fontFamily = baseFontFamily),
        displayMedium = defaults.displayMedium.copy(fontFamily = baseFontFamily),
        displaySmall = defaults.displaySmall.copy(fontFamily = baseFontFamily),
        headlineLarge = defaults.headlineLarge.copy(fontFamily = baseFontFamily),
        headlineMedium = defaults.headlineMedium.copy(fontFamily = baseFontFamily),
        headlineSmall = defaults.headlineSmall.copy(fontFamily = baseFontFamily),
        titleLarge = defaults.titleLarge.copy(fontFamily = baseFontFamily),
        titleMedium = defaults.titleMedium.copy(fontFamily = baseFontFamily),
        titleSmall = defaults.titleSmall.copy(fontFamily = baseFontFamily),
        bodyLarge = defaults.bodyLarge.copy(fontFamily = baseFontFamily),
        bodyMedium = defaults.bodyMedium.copy(fontFamily = baseFontFamily),
        bodySmall = defaults.bodySmall.copy(fontFamily = baseFontFamily),
        labelLarge = defaults.labelLarge.copy(fontFamily = baseFontFamily),
        labelMedium = defaults.labelMedium.copy(fontFamily = baseFontFamily),
        labelSmall = defaults.labelSmall.copy(fontFamily = baseFontFamily),
    )
}
