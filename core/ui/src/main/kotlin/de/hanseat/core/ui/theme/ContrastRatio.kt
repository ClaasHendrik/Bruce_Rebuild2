package de.hanseat.core.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.pow

/**
 * §2.17: "contrast: text at least 4.5:1, large text and icons at least 3:1, in both themes."
 * The standard WCAG relative-luminance contrast formula, so the Nordlicht token pairings can be
 * checked directly (see [ContrastRatioTest]) rather than eyeballed.
 */
object ContrastRatio {
    const val MIN_NORMAL_TEXT = 4.5
    const val MIN_LARGE_TEXT_OR_ICON = 3.0

    fun ratio(a: Color, b: Color): Double {
        val lighter = maxOf(relativeLuminance(a), relativeLuminance(b))
        val darker = minOf(relativeLuminance(a), relativeLuminance(b))
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun relativeLuminance(color: Color): Double =
        0.2126 * linearize(color.red) + 0.7152 * linearize(color.green) + 0.0722 * linearize(color.blue)

    private fun linearize(component: Float): Double {
        val c = component.toDouble()
        return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }
}
