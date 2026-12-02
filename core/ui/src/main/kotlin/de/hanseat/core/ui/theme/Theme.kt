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
    onPrimary = NordlichtLight.OnGround,
    secondary = NordlichtLight.Accent,
    error = NordlichtLight.Danger,
)

private val DarkColors = darkColorScheme(
    background = NordlichtDark.Ground,
    onBackground = NordlichtDark.OnGround,
    surface = NordlichtDark.Ground,
    onSurface = NordlichtDark.OnGround,
    primary = NordlichtDark.PrimaryButton,
    onPrimary = NordlichtDark.OnGround,
    secondary = NordlichtDark.Accent,
    error = NordlichtDark.Danger,
)

@Composable
fun HanseatTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
