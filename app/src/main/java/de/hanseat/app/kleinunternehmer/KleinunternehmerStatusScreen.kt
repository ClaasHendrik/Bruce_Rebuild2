package de.hanseat.app.kleinunternehmer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import de.hanseat.core.ui.theme.HanseatTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import de.hanseat.app.LocalAppContainer
import de.hanseat.core.model.KleinunternehmerLimits
import java.math.BigDecimal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KleinunternehmerStatusScreen(onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val viewModel: KleinunternehmerStatusViewModel = viewModel(
        factory = viewModelFactory { initializer { KleinunternehmerStatusViewModel(container.kleinunternehmerStatusRepository) } },
    )
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            HanseatTopAppBar(
                title = { Text("Kleinunternehmer-Grenzen") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
            )
        },
    ) { innerPadding ->
        val report = uiState.report
        if (uiState.isLoading || report == null) return@Scaffold

        Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Vorjahr (${report.priorYear})", style = MaterialTheme.typography.labelLarge)
            Text("Nettoumsatz: ${report.priorYearNetTurnover} € (Grenze: ${KleinunternehmerLimits.PRIOR_YEAR_LIMIT} €)")
            if (!report.isPriorYearEligible) {
                Text(
                    "Die Vorjahresgrenze wurde überschritten — für dieses Jahr ist die Kleinunternehmerregelung nicht mehr anwendbar.",
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Text("Laufendes Jahr (${report.currentYear})", style = MaterialTheme.typography.labelLarge)
            Text("Nettoumsatz: ${report.currentYearNetTurnover} € (Grenze: ${KleinunternehmerLimits.CURRENT_YEAR_LIMIT} €)")
            Text("Verbleibend bis zur Grenze: ${report.remainingUntilCurrentYearCap} €")

            if (report.hasCrossedCurrentYearCap) {
                Text(
                    "Die Grenze von ${KleinunternehmerLimits.CURRENT_YEAR_LIMIT} € wurde im laufenden Jahr überschritten. " +
                        "Ab der Rechnung, die diese Grenze überschritten hat, muss Umsatzsteuer berechnet werden. " +
                        "Bitte die Kleinunternehmer-Einstellung unter Einstellungen prüfen.",
                    color = MaterialTheme.colorScheme.error,
                )
            } else if (report.remainingUntilCurrentYearCap < KleinunternehmerLimits.CURRENT_YEAR_LIMIT.multiply(BigDecimal("0.2"))) {
                Text(
                    "Die Grenze von ${KleinunternehmerLimits.CURRENT_YEAR_LIMIT} € rückt näher.",
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
