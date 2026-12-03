package de.hanseat.app.legal

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import de.hanseat.core.ui.theme.HanseatTopAppBar
import de.hanseat.core.model.LegalTexts

private fun appVersionName(context: Context): String = try {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "unbekannt"
} catch (e: PackageManager.NameNotFoundException) {
    "unbekannt"
}

/** §2.19: "Optionen → App → 'Rechtliches & Über die App'": terms, privacy notice, licences, shortcuts, version, support. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LegalInfoScreen(onBack: () -> Unit) {
    val context = LocalContext.current

    Scaffold(
        topBar = {
            HanseatTopAppBar(
                title = { Text("Rechtliches & Über die App") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Text(
                    LegalTexts.LEGAL_DRAFT_DISCLAIMER,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            item { Text("Nutzungsbedingungen", style = MaterialTheme.typography.titleMedium) }
            item { Text(LegalTexts.TERMS_OF_USE, style = MaterialTheme.typography.bodySmall) }
            item { HorizontalDivider() }
            item { Text("Datenschutzhinweis", style = MaterialTheme.typography.titleMedium) }
            item { Text(LegalTexts.PRIVACY_NOTICE, style = MaterialTheme.typography.bodySmall) }
            item { HorizontalDivider() }
            item { Text("Open-Source-Lizenzen", style = MaterialTheme.typography.titleMedium) }
            item { Text("Schriften:", style = MaterialTheme.typography.bodyMedium) }
            LegalTexts.FONT_LICENSES.forEach { license ->
                item { Text("· $license", style = MaterialTheme.typography.bodySmall) }
            }
            item { Text(LegalTexts.OPEN_SOURCE_NOTICE, style = MaterialTheme.typography.bodySmall) }
            item { HorizontalDivider() }
            item { Text("Tastenkombinationen", style = MaterialTheme.typography.titleMedium) }
            item { Text(LegalTexts.KEYBOARD_SHORTCUTS_NOTE, style = MaterialTheme.typography.bodySmall) }
            item { HorizontalDivider() }
            item { Text("Version", style = MaterialTheme.typography.titleMedium) }
            item { Text(appVersionName(context)) }
            item { HorizontalDivider() }
            item { Text("Support-Kontakt", style = MaterialTheme.typography.titleMedium) }
            item { Text(LegalTexts.SUPPORT_CONTACT_PLACEHOLDER, style = MaterialTheme.typography.bodySmall) }
        }
    }
}
