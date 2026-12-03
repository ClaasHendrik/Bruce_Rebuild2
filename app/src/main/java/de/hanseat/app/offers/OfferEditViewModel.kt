package de.hanseat.app.offers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.hanseat.app.pdf.InvoicePdfRenderer
import de.hanseat.core.data.CustomerRepository
import de.hanseat.core.data.OfferRepository
import de.hanseat.core.data.SettingsRepository
import de.hanseat.core.model.Customer
import de.hanseat.core.model.DomainException
import de.hanseat.core.model.InvoiceLineItem
import de.hanseat.core.model.Offer
import de.hanseat.core.model.OfferLineItem
import de.hanseat.core.model.OfferPdfLayout
import de.hanseat.core.model.OfferStatus
import de.hanseat.core.model.InvoiceTotals
import de.hanseat.core.model.TaxRate
import de.hanseat.core.model.computeInvoiceTotals
import java.math.BigDecimal
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private fun String.toBigDecimalOrZero(): BigDecimal = trim().replace(',', '.').toBigDecimalOrNull() ?: BigDecimal.ZERO

data class OfferLineItemInput(
    val id: Long = 0,
    val description: String = "",
    val quantity: String = "1",
    val unitLabel: String = "Stück",
    val netUnitPrice: String = "0.00",
    val taxRate: TaxRate = TaxRate.STANDARD_19,
)

private fun OfferLineItemInput.toDomainOrNull(index: Int): OfferLineItem? {
    if (description.isBlank()) return null
    return OfferLineItem(
        id = id,
        offerId = 0,
        displayOrder = index,
        description = description,
        quantity = quantity.toBigDecimalOrZero(),
        unitLabel = unitLabel.ifBlank { "Stück" },
        netUnitPrice = netUnitPrice.toBigDecimalOrZero(),
        taxRate = taxRate,
    )
}

/** Only used to reuse [computeInvoiceTotals] for display — never persisted as an invoice line. */
private fun OfferLineItemInput.toInvoiceLineItemOrNull(index: Int): InvoiceLineItem? {
    if (description.isBlank()) return null
    return InvoiceLineItem(
        invoiceId = 0, displayOrder = index, description = description,
        quantity = quantity.toBigDecimalOrZero(), unitLabel = unitLabel.ifBlank { "Stück" },
        netUnitPrice = netUnitPrice.toBigDecimalOrZero(), taxRate = taxRate,
    )
}

private fun OfferLineItem.toInput() = OfferLineItemInput(
    id = id,
    description = description,
    quantity = quantity.toPlainString(),
    unitLabel = unitLabel,
    netUnitPrice = netUnitPrice.toPlainString(),
    taxRate = taxRate,
)

data class OfferEditUiState(
    val offerId: Long = 0,
    val customerId: Long? = null,
    val availableCustomers: List<Customer> = emptyList(),
    val status: OfferStatus = OfferStatus.DRAFT,
    val number: String? = null,
    val offerDate: LocalDate = LocalDate.now(),
    val validUntil: LocalDate? = null,
    val introText: String = "",
    val closingText: String = "",
    val internalNotes: String = "",
    /** A.14 #61: the draft's own intended validity span (days from [offerDate]); preserved by [OfferRepository.finish] onto the finish date instead of always applying the business default. */
    val validityDaysInput: String = "",
    val lineItems: List<OfferLineItemInput> = listOf(OfferLineItemInput()),
    val convertedToInvoiceId: Long? = null,
    /** Set only right after [OfferEditViewModel.convertToInvoice] runs, to trigger navigation once. */
    val navigateToInvoiceId: Long? = null,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val isSaved: Boolean = false,
    val isDeleted: Boolean = false,
    val exportedPdfForSharing: ByteArray? = null,
    val exportedPdfForPrinting: ByteArray? = null,
) {
    val totals: InvoiceTotals
        get() = computeInvoiceTotals(
            lineItems.mapIndexedNotNull { index, input -> input.toInvoiceLineItemOrNull(index) },
            BigDecimal.ZERO,
        )

    val selectedCustomerName: String
        get() = availableCustomers.find { it.id == customerId }?.name.orEmpty()

    val isExpired: Boolean
        get() = validUntil?.isBefore(LocalDate.now()) == true
}

/** §2.10: edit a draft offer, finish/accept/reject it, and convert an accepted one to an invoice. */
class OfferEditViewModel(
    private val offerRepository: OfferRepository,
    private val customerRepository: CustomerRepository,
    private val settingsRepository: SettingsRepository,
    offerId: Long,
) : ViewModel() {

    private val _uiState = MutableStateFlow(OfferEditUiState(offerId = offerId))
    val uiState: StateFlow<OfferEditUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            customerRepository.observeAll().collect { customers ->
                _uiState.update { it.copy(availableCustomers = customers) }
            }
        }
        if (offerId == 0L) {
            viewModelScope.launch {
                val defaultDays = settingsRepository.getBusinessProfile()?.offerDefaultValidityDays ?: 30
                _uiState.update { it.copy(isLoading = false, validityDaysInput = defaultDays.toString()) }
            }
        } else {
            viewModelScope.launch {
                val loaded = offerRepository.getWithLineItems(offerId)
                val defaultDays = settingsRepository.getBusinessProfile()?.offerDefaultValidityDays ?: 30
                _uiState.update { state ->
                    if (loaded == null) {
                        state.copy(isLoading = false)
                    } else {
                        val validityDays = loaded.offer.validUntil?.let {
                            ChronoUnit.DAYS.between(loaded.offer.offerDate, it)
                        } ?: defaultDays.toLong()
                        state.copy(
                            customerId = loaded.offer.customerId,
                            status = loaded.offer.status,
                            number = loaded.offer.number,
                            offerDate = loaded.offer.offerDate,
                            validUntil = loaded.offer.validUntil,
                            introText = loaded.offer.introText,
                            closingText = loaded.offer.closingText,
                            internalNotes = loaded.offer.internalNotes,
                            validityDaysInput = validityDays.toString(),
                            lineItems = loaded.lineItems.sortedBy { it.displayOrder }.map { it.toInput() }
                                .ifEmpty { listOf(OfferLineItemInput()) },
                            convertedToInvoiceId = loaded.offer.convertedToInvoiceId,
                            isLoading = false,
                        )
                    }
                }
            }
        }
    }

    fun onCustomerSelected(id: Long) = _uiState.update { it.copy(customerId = id) }
    fun onIntroTextChange(value: String) = _uiState.update { it.copy(introText = value) }
    fun onClosingTextChange(value: String) = _uiState.update { it.copy(closingText = value) }
    fun onNotesChange(value: String) = _uiState.update { it.copy(internalNotes = value) }
    fun onValidityDaysInputChange(value: String) = _uiState.update { it.copy(validityDaysInput = value) }

    fun addLineItem() = _uiState.update { it.copy(lineItems = it.lineItems + OfferLineItemInput()) }

    fun removeLineItem(index: Int) = _uiState.update { state ->
        val updated = state.lineItems.toMutableList().apply { removeAt(index) }
        state.copy(lineItems = updated.ifEmpty { listOf(OfferLineItemInput()) })
    }

    fun updateLineItem(index: Int, transform: (OfferLineItemInput) -> OfferLineItemInput) = _uiState.update { state ->
        val updated = state.lineItems.toMutableList()
        updated[index] = transform(updated[index])
        state.copy(lineItems = updated)
    }

    fun saveDraft() {
        viewModelScope.launch {
            val state = _uiState.value
            val customerId = state.customerId
            if (customerId == null) {
                _uiState.update { it.copy(errorMessage = "Bitte zuerst einen Kunden auswählen.") }
                return@launch
            }
            val offer = Offer(
                id = state.offerId,
                customerId = customerId,
                status = OfferStatus.DRAFT,
                offerDate = state.offerDate,
                validUntil = state.offerDate.plusDays(state.validityDaysInput.toLongOrNull() ?: 30L),
                introText = state.introText,
                closingText = state.closingText,
                internalNotes = state.internalNotes,
            )
            val lines = state.lineItems.mapIndexedNotNull { index, input -> input.toDomainOrNull(index) }
            try {
                val id = offerRepository.saveDraft(offer, lines)
                _uiState.update { it.copy(offerId = id, isSaved = true, errorMessage = null) }
            } catch (e: DomainException) {
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }

    fun deleteDraft() {
        viewModelScope.launch {
            try {
                offerRepository.deleteDraft(_uiState.value.offerId)
                _uiState.update { it.copy(isDeleted = true, errorMessage = null) }
            } catch (e: DomainException) {
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }

    fun finish() {
        viewModelScope.launch {
            try {
                val finished = offerRepository.finish(_uiState.value.offerId)
                _uiState.update {
                    it.copy(status = finished.status, number = finished.number, validUntil = finished.validUntil, errorMessage = null)
                }
            } catch (e: DomainException) {
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }

    fun accept() {
        viewModelScope.launch {
            try {
                val accepted = offerRepository.accept(_uiState.value.offerId)
                _uiState.update { it.copy(status = accepted.status, errorMessage = null) }
            } catch (e: DomainException) {
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }

    fun reject() {
        viewModelScope.launch {
            try {
                val rejected = offerRepository.reject(_uiState.value.offerId)
                _uiState.update { it.copy(status = rejected.status, errorMessage = null) }
            } catch (e: DomainException) {
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }

    fun convertToInvoice() {
        viewModelScope.launch {
            try {
                val invoiceId = offerRepository.convertToInvoice(_uiState.value.offerId)
                _uiState.update { it.copy(convertedToInvoiceId = invoiceId, navigateToInvoiceId = invoiceId, errorMessage = null) }
            } catch (e: DomainException) {
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }

    /**
     * T11: re-fetches the authoritative stored offer, same reasoning as the invoice/e-invoice
     * exports. A.14 #64: also renders a watermarked preview for a still-unfinished draft, via
     * [OfferPdfLayout]'s own draft branch, rather than refusing outright.
     */
    private suspend fun generatePdf(): ByteArray? {
        val loaded = offerRepository.getWithLineItems(_uiState.value.offerId) ?: return null
        val customer = customerRepository.getById(loaded.offer.customerId) ?: return null
        val business = settingsRepository.getBusinessProfile() ?: return null
        val totals = computeInvoiceTotals(
            loaded.lineItems.map { InvoiceLineItem(invoiceId = 0, displayOrder = it.displayOrder, description = it.description, quantity = it.quantity, unitLabel = it.unitLabel, netUnitPrice = it.netUnitPrice, taxRate = it.taxRate) },
            BigDecimal.ZERO,
        )
        val pages = OfferPdfLayout.layOut(loaded.offer, loaded.lineItems, customer, business, totals)
        return InvoicePdfRenderer.render(pages)
    }

    fun exportPdfForSharing() {
        viewModelScope.launch {
            val bytes = generatePdf() ?: return@launch
            _uiState.update { it.copy(exportedPdfForSharing = bytes, errorMessage = null) }
        }
    }

    fun pdfShareHandled() = _uiState.update { it.copy(exportedPdfForSharing = null) }

    fun exportPdfForPrinting() {
        viewModelScope.launch {
            val bytes = generatePdf() ?: return@launch
            _uiState.update { it.copy(exportedPdfForPrinting = bytes, errorMessage = null) }
        }
    }

    fun pdfPrintHandled() = _uiState.update { it.copy(exportedPdfForPrinting = null) }
}
