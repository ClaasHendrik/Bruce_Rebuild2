package de.hanseat.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.navigation.compose.rememberNavController
import de.hanseat.app.legal.LegalConsentScreen
import de.hanseat.app.navigation.HanseatNavHost
import de.hanseat.app.navigation.Routes
import de.hanseat.core.model.FontOption
import de.hanseat.core.model.LegalTexts
import de.hanseat.core.ui.theme.HanseatTheme

/** §2.14 / T8: "open with" hands an e-invoice file to [onCreate]/[onNewIntent] as an incoming Intent. */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as HanseatApplication).container
        var pendingImportUri by mutableStateOf(incomingEInvoiceUri(intent))

        setContent {
            CompositionLocalProvider(LocalAppContainer provides container) {
                val appSettings by container.settingsRepository.observeAppSettings().collectAsState(initial = null)
                HanseatTheme(useAccessibleFont = appSettings?.fontOption == FontOption.ATKINSON_HYPERLEGIBLE) {
                    val settings = appSettings
                    when {
                        settings == null -> Unit // still loading — avoid flashing the wrong screen
                        settings.legalTextsConsentedVersion != LegalTexts.CURRENT_VERSION -> {
                            // §2.19: first start, or the legal texts changed version — must confirm before using the app.
                            LegalConsentScreen(onConfirmed = {})
                        }
                        else -> {
                            val navController = rememberNavController()
                            HanseatNavHost(navController)
                            LaunchedEffect(pendingImportUri) {
                                pendingImportUri?.let { uri ->
                                    navController.navigate(Routes.receivedInvoices(uri.toString()))
                                    pendingImportUri = null
                                }
                            }
                        }
                    }
                }
            }
        }

        onNewIntentListener = { newIntent -> pendingImportUri = incomingEInvoiceUri(newIntent) }
    }

    private var onNewIntentListener: ((Intent) -> Unit)? = null

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        onNewIntentListener?.invoke(intent)
    }

    private fun incomingEInvoiceUri(intent: Intent?): Uri? = when (intent?.action) {
        Intent.ACTION_VIEW -> intent.data
        Intent.ACTION_SEND -> intent.getParcelableExtra(Intent.EXTRA_STREAM)
        else -> null
    }
}
