package de.hanseat.app.invoices

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.hanseat.app.pdf.InvoicePdfRenderer
import de.hanseat.core.data.CustomerRepository
import de.hanseat.core.data.InvoiceRepository
import de.hanseat.core.data.InvoiceTemplateRepository
import de.hanseat.core.data.PaymentRepository
import de.hanseat.core.data.ReminderRepository
import de.hanseat.core.data.SettingsRepository
import de.hanseat.core.model.Customer
import de.hanseat.core.model.DomainException
import de.hanseat.core.model.Invoice
import de.hanseat.core.model.InvoiceLineItem
import de.hanseat.core.model.InvoiceStatus
import de.hanseat.core.model.InvoiceTotals
import de.hanseat.core.model.Payment
import de.hanseat.core.model.PaymentStatus
import de.hanseat.core.model.PaymentTermsMode
import de.hanseat.core.model.InvoicePdfLayout
import de.hanseat.core.model.PdfEmbeddedFileWriter
import de.hanseat.core.model.Reminder
import de.hanseat.core.model.TaxRate
import de.hanseat.core.model.XRechnungBuilder
import de.hanseat.core.model.computeInvoiceTotals
import de.hanseat.core.model.derivePaymentStatus
import de.hanseat.core.model.invoiceDueDate
import de.hanseat.core.model.openAmount
import de.hanseat.core.model.toFrozenSnapshot
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private fun String.toBigDecimalOrZero(): BigDecimal = trim().replace(',', '.').toBigDecimalOrNull() ?: BigDecimal.ZERO

data class InvoiceLineItemInput(
    val id: Long = 0,
    val description: String = "",
    val quantity: String = "1",
    val unitLabel: String = "Stück",
    val netUnitPrice: String = "0.00",
    val taxRate: TaxRate = TaxRate.STANDARD_19,
)

private fun InvoiceLineItemInput.toDomainOrNull(index: Int): InvoiceLineItem? {
    if (description.isBlank()) return null
    return InvoiceLineItem(
        id = id,
        invoiceId = 0,
        displayOrder = index,
        description = description,
        quantity = quantity.toBigDecimalOrZero(),
        unitLabel = unitLabel.ifBlank { "Stück" },
        netUnitPrice = netUnitPrice.toBigDecimalOrZero(),
        taxRate = taxRate,
    )
}

private fun InvoiceLineItem.toInput() = InvoiceLineItemInput(
    id = id,
    description = description,
    quantity = quantity.toPlainString(),
    unitLabel = unitLabel,
    netUnitPrice = netUnitPrice.toPlainString(),
    taxRate = taxRate,
)

data class InvoiceEditUiState(
    val invoiceId: Long = 0,
    val customerId: Long? = null,
    val availableCustomers: List<Customer> = emptyList(),
    val status: InvoiceStatus = InvoiceStatus.DRAFT,
    val number: String? = null,
    val invoiceDate: LocalDate = LocalDate.now(),
    val paymentTermsMode: PaymentTermsMode = PaymentTermsMode.DUE_IN_DAYS,
    val dueInDays: String = "14",
    val discountPercent: String = "0",
    val internalNotes: String = "",
    val isKleinbetragsrechnung: Boolean = false,
    val lineItems: List<InvoiceLineItemInput> = listOf(InvoiceLineItemInput()),
    val payments: List<Payment> = emptyList(),
    val paymentAmountInput: String = "",
    val paymentNoteInput: String = "",
    val reminders: List<Reminder> = emptyList(),
    val reminderFeeInput: String = "0.00",
    val reminderDeadlineDaysInput: String = "14",
    /** Set only right after [InvoiceEditViewModel.exportEInvoice], to trigger the share sheet once. */
    val exportedEInvoiceXml: String? = null,
    /** Set only right after [InvoiceEditViewModel.exportPdfForSharing], to trigger the share sheet once. */
    val exportedPdfForSharing: ByteArray? = null,
    /** Set only right after [InvoiceEditViewModel.exportPdfForPrinting], to trigger the print dialog once. */
    val exportedPdfForPrinting: ByteArray? = null,
    /** A.16 #10: set whenever embedding the e-invoice XML into the PDF failed and the plain, unembedded PDF was used instead. */
    val pdfEinvoiceEmbedWarning: String? = null,
    val isRetroactiveImport: Boolean = false,
    val retroactiveOriginalNumber: String? = null,
    val retroactiveGrossTotal: BigDecimal? = null,
    val retroactiveAttachmentPath: String? = null,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val isSaved: Boolean = false,
    val isDeleted: Boolean = false,
    val isCancelled: Boolean = false,
    val duplicatedDraftId: Long? = null,
) {
    val totals: InvoiceTotals
        get() = computeInvoiceTotals(
            lineItems.mapIndexedNotNull { index, input -> input.toDomainOrNull(index) },
            discountPercent.toBigDecimalOrZero(),
        )

    val selectedCustomerName: String
        get() = availableCustomers.find { it.id == customerId }?.name.orEmpty()

    val paymentStatus: PaymentStatus?
        get() {
            if (status != InvoiceStatus.FINALIZED) return null
            val due = invoiceDueDate(
                Invoice(customerId = customerId, invoiceDate = invoiceDate, paymentTermsMode = paymentTermsMode, dueInDays = dueInDays.toIntOrNull()),
            )
            return derivePaymentStatus(totals.gross, payments.sumOf { it.amount }, due, LocalDate.now())
        }

    val openAmountValue: BigDecimal
        get() = openAmount(totals.gross, payments.sumOf { it.amount })
}

/** §2.3/§2.3.4: edit a draft, finalize/cancel/duplicate it, and record or remove its payments. */
class InvoiceEditViewModel(
    private val invoiceRepository: InvoiceRepository,
    private val customerRepository: CustomerRepository,
    private val paymentRepository: PaymentRepository,
    private val reminderRepository: ReminderRepository,
    private val templateRepository: InvoiceTemplateRepository,
    private val settingsRepository: SettingsRepository,
    invoiceId: Long,
) : ViewModel() {

    private val _uiState = MutableStateFlow(InvoiceEditUiState(invoiceId = invoiceId))
    val uiState: StateFlow<InvoiceEditUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            customerRepository.observeAll().collect { customers ->
                _uiState.update { it.copy(availableCustomers = customers) }
            }
        }
        if (invoiceId == 0L) {
            _uiState.update { it.copy(isLoading = false) }
        } else {
            viewModelScope.launch {
                val loaded = invoiceRepository.getWithLineItems(invoiceId)
                val payments = paymentRepository.getForInvoice(invoiceId)
                val reminders = reminderRepository.getForInvoice(invoiceId)
                _uiState.update { state ->
                    if (loaded == null) {
                        state.copy(isLoading = false)
                    } else {
                        state.copy(
                            customerId = loaded.invoice.customerId,
                            status = loaded.invoice.status,
                            number = loaded.invoice.number,
                            invoiceDate = loaded.invoice.invoiceDate,
                            paymentTermsMode = loaded.invoice.paymentTermsMode,
                            dueInDays = loaded.invoice.dueInDays?.toString().orEmpty(),
                            discountPercent = loaded.invoice.discountPercent.toPlainString(),
                            internalNotes = loaded.invoice.internalNotes,
                            isKleinbetragsrechnung = loaded.invoice.isKleinbetragsrechnung,
                            lineItems = loaded.lineItems.sortedBy { it.displayOrder }.map { it.toInput() }
                                .ifEmpty { listOf(InvoiceLineItemInput()) },
                            payments = payments,
                            reminders = reminders,
                            isRetroactiveImport = loaded.invoice.isRetroactiveImport,
                            retroactiveOriginalNumber = loaded.invoice.retroactiveOriginalNumber,
                            retroactiveGrossTotal = loaded.invoice.retroactiveGrossTotal,
                            retroactiveAttachmentPath = loaded.invoice.retroactiveAttachmentPath,
                            isLoading = false,
                        )
                    }
                }
            }
        }
    }

    fun onCustomerSelected(id: Long) = _uiState.update { it.copy(customerId = id) }
    fun onPaymentTermsModeChange(mode: PaymentTermsMode) = _uiState.update { it.copy(paymentTermsMode = mode) }
    fun onDueInDaysChange(value: String) = _uiState.update { it.copy(dueInDays = value) }
    fun onDiscountPercentChange(value: String) = _uiState.update { it.copy(discountPercent = value) }
    fun onNotesChange(value: String) = _uiState.update { it.copy(internalNotes = value) }
    fun onIsKleinbetragsrechnungChange(value: Boolean) = _uiState.update { it.copy(isKleinbetragsrechnung = value) }
    fun onPaymentAmountInputChange(value: String) = _uiState.update { it.copy(paymentAmountInput = value) }
    fun onPaymentNoteInputChange(value: String) = _uiState.update { it.copy(paymentNoteInput = value) }
    fun onReminderFeeInputChange(value: String) = _uiState.update { it.copy(reminderFeeInput = value) }
    fun onReminderDeadlineDaysInputChange(value: String) = _uiState.update { it.copy(reminderDeadlineDaysInput = value) }

    fun addLineItem() = _uiState.update { it.copy(lineItems = it.lineItems + InvoiceLineItemInput()) }

    fun removeLineItem(index: Int) = _uiState.update { state ->
        val updated = state.lineItems.toMutableList().apply { removeAt(index) }
        state.copy(lineItems = updated.ifEmpty { listOf(InvoiceLineItemInput()) })
    }

    fun updateLineItem(index: Int, transform: (InvoiceLineItemInput) -> InvoiceLineItemInput) = _uiState.update { state ->
        val updated = state.lineItems.toMutableList()
        updated[index] = transform(updated[index])
        state.copy(lineItems = updated)
    }

    fun saveDraft() {
        viewModelScope.launch {
            val state = _uiState.value
            // T9 / § 33 UStDV: only a Kleinbetragsrechnung may be saved with no customer at all;
            // the repository's finalize() checklist is the real gatekeeper either way.
            if (state.customerId == null && !state.isKleinbetragsrechnung) {
                _uiState.update { it.copy(errorMessage = "Bitte zuerst einen Kunden auswählen.") }
                return@launch
            }
            val invoice = Invoice(
                id = state.invoiceId,
                customerId = state.customerId,
                status = InvoiceStatus.DRAFT,
                invoiceDate = state.invoiceDate,
                discountPercent = state.discountPercent.toBigDecimalOrZero(),
                paymentTermsMode = state.paymentTermsMode,
                dueInDays = if (state.paymentTermsMode == PaymentTermsMode.DUE_IN_DAYS) state.dueInDays.toIntOrNull() ?: 14 else null,
                internalNotes = state.internalNotes,
                isKleinbetragsrechnung = state.isKleinbetragsrechnung,
            )
            val lines = state.lineItems.mapIndexedNotNull { index, input -> input.toDomainOrNull(index) }
            try {
                val id = invoiceRepository.saveDraft(invoice, lines)
                _uiState.update { it.copy(invoiceId = id, isSaved = true, errorMessage = null) }
            } catch (e: DomainException) {
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }

    fun deleteDraft() {
        viewModelScope.launch {
            try {
                invoiceRepository.deleteDraft(_uiState.value.invoiceId)
                _uiState.update { it.copy(isDeleted = true, errorMessage = null) }
            } catch (e: DomainException) {
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }

    fun finalize() {
        viewModelScope.launch {
            try {
                val finalized = invoiceRepository.finalize(_uiState.value.invoiceId)
                _uiState.update {
                    it.copy(
                        status = finalized.status,
                        number = finalized.number,
                        invoiceDate = finalized.invoiceDate,
                        errorMessage = null,
                    )
                }
            } catch (e: DomainException) {
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }

    fun cancel() {
        viewModelScope.launch {
            try {
                invoiceRepository.cancel(_uiState.value.invoiceId)
                _uiState.update { it.copy(isCancelled = true, errorMessage = null) }
            } catch (e: DomainException) {
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }

    fun duplicateAsDraft() {
        viewModelScope.launch {
            val newId = invoiceRepository.duplicateAsDraft(_uiState.value.invoiceId)
            _uiState.update { it.copy(duplicatedDraftId = newId) }
        }
    }

    fun recordPayment() {
        viewModelScope.launch {
            val state = _uiState.value
            val amount = state.paymentAmountInput.toBigDecimalOrZero()
            if (amount <= BigDecimal.ZERO) return@launch
            paymentRepository.record(state.invoiceId, amount, LocalDate.now(), state.paymentNoteInput.trim().ifBlank { null })
            val payments = paymentRepository.getForInvoice(state.invoiceId)
            _uiState.update { it.copy(payments = payments, paymentAmountInput = "", paymentNoteInput = "") }
        }
    }

    fun removePayment(payment: Payment) {
        viewModelScope.launch {
            paymentRepository.remove(payment)
            val payments = paymentRepository.getForInvoice(_uiState.value.invoiceId)
            _uiState.update { it.copy(payments = payments) }
        }
    }

    fun deleteRetroactiveInvoice() {
        viewModelScope.launch {
            invoiceRepository.deleteRetroactive(_uiState.value.invoiceId)
            _uiState.update { it.copy(isDeleted = true) }
        }
    }

    /**
     * §2.13: re-fetches the authoritative stored invoice (never the UI's own form state) so the
     * exported XML always reflects exactly what was finalized, and builds the XRechnung XML for
     * the caller to hand to a share sheet.
     */
    fun exportEInvoice() {
        viewModelScope.launch {
            val loaded = invoiceRepository.getWithLineItems(_uiState.value.invoiceId) ?: return@launch
            try {
                val totals = computeInvoiceTotals(loaded.lineItems, loaded.invoice.discountPercent)
                val xml = XRechnungBuilder.build(loaded.invoice, loaded.lineItems, totals)
                _uiState.update { it.copy(exportedEInvoiceXml = xml, errorMessage = null) }
            } catch (e: IllegalStateException) {
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }

    fun eInvoiceExportHandled() = _uiState.update { it.copy(exportedEInvoiceXml = null) }

    /**
     * §2.4: re-fetches the authoritative stored invoice, same reasoning as [exportEInvoice].
     *
     * A.16: when e-invoicing is enabled for a finalized, non-imported invoice, embeds the
     * XRechnung XML into the rendered PDF as a named attachment (`xrechnung.xml` when the
     * customer has a Leitweg-ID/`BuyerReference`, else `factur-x.xml`) — this is what actually
     * makes the `eInvoiceEnabled` business-profile setting do something. Any failure building or
     * embedding that XML (including the as-yet-device-unverified PDF-structure assumptions in
     * [PdfEmbeddedFileWriter]) falls back to the plain, unembedded PDF rather than risk handing
     * out a corrupted file (A.16 #10) — [pdfEinvoiceEmbedWarning] surfaces that to the user.
     *
     * A.7 #26: a DRAFT invoice has no frozen snapshot of its own yet, so it's previewed with a
     * throwaway snapshot of the *live* customer/business profile, never persisted and never
     * e-invoice-embedded (that only ever happens once finalized).
     */
    private suspend fun generatePdf(): ByteArray? {
        val loaded = invoiceRepository.getWithLineItems(_uiState.value.invoiceId) ?: return null
        val totals = computeInvoiceTotals(loaded.lineItems, loaded.invoice.discountPercent)
        val template = templateRepository.getOrCreateDefault()
        val business = settingsRepository.getBusinessProfile()

        val invoiceForLayout = if (loaded.invoice.status == InvoiceStatus.DRAFT) {
            val previewCustomer = loaded.invoice.customerId?.let { customerRepository.getById(it) }
            loaded.invoice.copy(
                frozenCustomer = previewCustomer?.toFrozenSnapshot(),
                frozenBusiness = business?.toFrozenSnapshot(),
            )
        } else {
            loaded.invoice
        }
        val pages = InvoicePdfLayout.layOut(invoiceForLayout, loaded.lineItems, totals, template)
        val plainPdf = InvoicePdfRenderer.render(pages)

        val invoice = loaded.invoice
        if (business?.eInvoiceEnabled != true || invoice.status != InvoiceStatus.FINALIZED || invoice.isRetroactiveImport) {
            _uiState.update { it.copy(pdfEinvoiceEmbedWarning = null) }
            return plainPdf
        }
        return try {
            val xml = XRechnungBuilder.build(invoice, loaded.lineItems, totals)
            val attachmentName = if (invoice.frozenCustomer?.buyerReference?.isNotBlank() == true) "xrechnung.xml" else "factur-x.xml"
            val embedded = PdfEmbeddedFileWriter.embed(plainPdf, xml.toByteArray(Charsets.UTF_8), attachmentName)
            _uiState.update { it.copy(pdfEinvoiceEmbedWarning = null) }
            embedded
        } catch (e: Exception) {
            _uiState.update {
                it.copy(pdfEinvoiceEmbedWarning = "Die E-Rechnung konnte nicht in das PDF eingebettet werden. Es wurde die unveränderte PDF-Datei verwendet.")
            }
            plainPdf
        }
    }

    fun exportPdfForSharing() {
        viewModelScope.launch {
            try {
                val bytes = generatePdf() ?: return@launch
                _uiState.update { it.copy(exportedPdfForSharing = bytes, errorMessage = null) }
            } catch (e: IllegalStateException) {
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }

    fun pdfShareHandled() = _uiState.update { it.copy(exportedPdfForSharing = null) }

    fun exportPdfForPrinting() {
        viewModelScope.launch {
            try {
                val bytes = generatePdf() ?: return@launch
                _uiState.update { it.copy(exportedPdfForPrinting = bytes, errorMessage = null) }
            } catch (e: IllegalStateException) {
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }

    fun pdfPrintHandled() = _uiState.update { it.copy(exportedPdfForPrinting = null) }

    fun createReminder() {
        viewModelScope.launch {
            val state = _uiState.value
            val fee = state.reminderFeeInput.toBigDecimalOrZero()
            val deadline = LocalDate.now().plusDays(state.reminderDeadlineDaysInput.toLongOrNull() ?: 14L)
            try {
                reminderRepository.create(state.invoiceId, fee, deadline)
                val reminders = reminderRepository.getForInvoice(state.invoiceId)
                _uiState.update { it.copy(reminders = reminders, errorMessage = null) }
            } catch (e: DomainException) {
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }
}
