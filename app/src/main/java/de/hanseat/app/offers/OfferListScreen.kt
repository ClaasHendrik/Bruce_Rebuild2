package de.hanseat.app.offers

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import de.hanseat.core.ui.theme.HanseatTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import de.hanseat.app.LocalAppContainer
import de.hanseat.core.model.OfferStatus
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val dateFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")

private fun statusLabel(status: OfferStatus, validUntil: LocalDate?): String {
    val expired = status == OfferStatus.FINISHED && validUntil?.isBefore(LocalDate.now()) == true
    return when {
        expired -> "Abgelaufen"
        status == OfferStatus.DRAFT -> "Entwurf"
        status == OfferStatus.FINISHED -> "Offen"
        status == OfferStatus.ACCEPTED -> "Angenommen"
        status == OfferStatus.REJECTED -> "Abgelehnt"
        else -> status.name
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfferListScreen(
    onAddOffer: () -> Unit,
    onOpenOffer: (Long) -> Unit,
    onBack: () -> Unit,
) {
    val container = LocalAppContainer.current
    val viewModel: OfferListViewModel = viewModel(
        factory = viewModelFactory {
            initializer { OfferListViewModel(container.offerRepository, container.customerRepository) }
        },
    )
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            HanseatTopAppBar(
                title = { Text("Angebote") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddOffer) {
                Icon(Icons.Default.Add, contentDescription = "Neues Angebot")
            }
        },
    ) { innerPadding ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            items(uiState.offers, key = { it.id }) { row ->
                ListItem(
                    headlineContent = { Text(row.number ?: "Entwurf") },
                    supportingContent = {
                        Text("${row.customerName} · ${statusLabel(row.status, row.validUntil)} · ${row.offerDate.format(dateFormatter)}")
                    },
                    modifier = Modifier.fillMaxWidth().clickable { onOpenOffer(row.id) },
                )
            }
        }
    }
}
