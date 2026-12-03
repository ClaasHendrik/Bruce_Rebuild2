package de.hanseat.app.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import de.hanseat.core.ui.theme.HanseatTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** §2.2: entry point for the catalogue's four manageable concepts. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogHomeScreen(
    onOpenUnits: () -> Unit,
    onOpenCategories: () -> Unit,
    onOpenProducts: () -> Unit,
    onOpenPriceTables: () -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = {
            HanseatTopAppBar(
                title = { Text("Katalog") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Button(onClick = onOpenProducts) { Text("Artikel & Leistungen") }
            Button(onClick = onOpenCategories) { Text("Merkmale") }
            Button(onClick = onOpenPriceTables) { Text("Preistabellen") }
            Button(onClick = onOpenUnits) { Text("Einheiten") }
        }
    }
}
