package de.hanseat.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import de.hanseat.app.navigation.HanseatNavHost
import de.hanseat.core.ui.theme.HanseatTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as HanseatApplication).container
        setContent {
            CompositionLocalProvider(LocalAppContainer provides container) {
                HanseatTheme {
                    HanseatNavHost()
                }
            }
        }
    }
}
