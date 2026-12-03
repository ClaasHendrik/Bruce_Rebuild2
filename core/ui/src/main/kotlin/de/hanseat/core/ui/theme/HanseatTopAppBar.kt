package de.hanseat.core.ui.theme

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable

/**
 * §2.17: "Android text size is followed fully, with ... exceptions so text does not break
 * mid-word: title bars cap the scale at 1.2." A drop-in replacement for Material3's `TopAppBar`
 * (same `title`/`navigationIcon`/`actions` shape) that caps just its title's font scale, so every
 * screen gets the rule by using this instead of the raw Material3 composable.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HanseatTopAppBar(
    title: @Composable () -> Unit,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    TopAppBar(
        title = { FontScaleCapped(TITLE_BAR_MAX_FONT_SCALE) { title() } },
        navigationIcon = navigationIcon,
        actions = actions,
    )
}
