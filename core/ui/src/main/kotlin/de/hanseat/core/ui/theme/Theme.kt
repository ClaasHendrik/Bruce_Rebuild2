package de.hanseat.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    background = NordlichtLight.Ground,
    onBackground = NordlichtLight.OnGround,
    surface = Color.White,
    onSurface = NordlichtLight.OnGround,
    primary = NordlichtLight.PrimaryButton,
    onPrimary = NordlichtLight.OnPrimaryButton,
    secondary = NordlichtLight.Accent,
    error = NordlichtLight.Danger,
)

private val DarkColors = darkColorScheme(
    background = NordlichtDark.Ground,
    onBackground = NordlichtDark.OnGround,
    surface = NordlichtDark.Ground,
    onSurface = NordlichtDark.OnGround,
    primary = NordlichtDark.PrimaryButton,
    onPrimary = NordlichtDark.OnPrimaryButton,
    secondary = NordlichtDark.Accent,
    error = NordlichtDark.Danger,
)

/**
 * @param useAccessibleFont §2.17's "Besonders gut lesbar" font option — Atkinson Hyperlegible for
 * the whole app instead of DM Sans. Never affects PDFs (§2.17: "Documents stay neutral").
 */
@Composable
fun HanseatTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    useAccessibleFont: Boolean = false,
    content: @Composable () -> Unit,
) {
    val baseFontFamily = if (useAccessibleFont) AtkinsonHyperlegibleFontFamily else DmSansFontFamily
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = hanseatTypography(baseFontFamily),
        content = content,
    )
}
