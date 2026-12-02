package de.hanseat.app.offers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.hanseat.core.data.CustomerRepository
import de.hanseat.core.data.OfferRepository
import de.hanseat.core.model.OfferStatus
import java.time.LocalDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class OfferListRow(
    val id: Long,
    val number: String?,
    val status: OfferStatus,
    val offerDate: LocalDate,
    val validUntil: LocalDate?,
    val customerName: String,
)

data class OfferListUiState(
    val offers: List<OfferListRow> = emptyList(),
)

/** §2.10 / §2.9: all offers, newest first, with the customer name resolved. */
class OfferListViewModel(
    offerRepository: OfferRepository,
    customerRepository: CustomerRepository,
) : ViewModel() {

    val uiState: StateFlow<OfferListUiState> = combine(
        offerRepository.observeAll(),
        customerRepository.observeAll(),
    ) { offers, customers ->
        val customersById = customers.associateBy { it.id }
        val rows = offers.map { offer ->
            OfferListRow(
                id = offer.id,
                number = offer.number,
                status = offer.status,
                offerDate = offer.offerDate,
                validUntil = offer.validUntil,
                customerName = customersById[offer.customerId]?.name ?: "Unbekannt",
            )
        }
        OfferListUiState(offers = rows)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), OfferListUiState())
}
