package de.hanseat.core.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/**
 * §2.17: "Android text size is followed fully, with ... exceptions so text does not break
 * mid-word." The system font-size setting (`Density.fontScale`) multiplies every `sp` value at
 * measure/draw time; capping it for one subtree — rather than touching every `fontSize` in it —
 * is the standard way to limit how far just that content scales while everything outside it
 * keeps following the system setting fully.
 */
@Composable
fun FontScaleCapped(maxScale: Float, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val capped = Density(density.density, fontScale = density.fontScale.coerceAtMost(maxScale))
    CompositionLocalProvider(LocalDensity provides capped, content = content)
}

/** §2.17: "title bars cap the scale at 1.2." */
const val TITLE_BAR_MAX_FONT_SCALE = 1.2f

/** §2.17: "navigation labels cap at 1.0." (Applies once this app has persistent nav-bar labels.) */
const val NAVIGATION_LABEL_MAX_FONT_SCALE = 1.0f
