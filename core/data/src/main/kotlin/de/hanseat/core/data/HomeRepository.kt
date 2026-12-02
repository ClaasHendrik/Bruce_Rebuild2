package de.hanseat.core.data

import de.hanseat.core.model.InvoiceStatus
import de.hanseat.core.model.OfferStatus
import de.hanseat.core.model.OrderDisplayStatus
import de.hanseat.core.model.PaymentStatus
import de.hanseat.core.model.SeriesNumbering
import de.hanseat.core.model.computeInvoiceTotals
import de.hanseat.core.model.deriveOrderDisplayStatus
import de.hanseat.core.model.derivePaymentStatus
import de.hanseat.core.model.invoiceDueDate
import de.hanseat.core.model.isPracticeDataCustomerName
import de.hanseat.core.model.openAmount
import java.math.BigDecimal
import java.time.LocalDate

enum class HomeToDoKind {
    BACKUP_NOT_SET_UP,
    BACKUP_FAILED,
    OVERDUE_INVOICE,
    DRAFT_INVOICE,
    ORDER_UNDELIVERED,
    OFFER_EXPIRING_SOON,
}

data class HomeToDoItem(
    val kind: HomeToDoKind,
    val label: String,
    val invoiceId: Long? = null,
    val orderId: Long? = null,
    val offerId: Long? = null,
)

data class HomeReport(
    val businessName: String,
    val nextInvoiceNumberPreview: String,
    val toDoItems: List<HomeToDoItem>,
    val thisYearTurnoverGross: BigDecimal,
    val thisYearOpenAmount: BigDecimal,
    val isEmptyInstall: Boolean,
)

/**
 * §2.8: assembles the Home dashboard's "what is the state today" snapshot from six tables.
 * A one-shot suspend read, like [KleinunternehmerStatusRepository.report] — [HomeViewModel]
 * re-calls it whenever the screen re-enters composition, which is simpler than keeping six
 * tables' Flows combined live for a screen whose whole point is a quick glance, not a feed.
 * Backup-not-configured is reported first (§2.8's own ordering), ahead of every other to-do line.
 */
class HomeRepository(
    private val invoiceDao: InvoiceDao,
    private val lineItemDao: InvoiceLineItemDao,
    private val paymentDao: PaymentDao,
    private val customerDao: CustomerDao,
    private val offerDao: OfferDao,
    private val orderDao: OrderDao,
    private val reminderDao: ReminderDao,
    private val businessProfileDao: BusinessProfileDao,
    private val appSettingsDao: AppSettingsDao,
) {
    suspend fun report(today: LocalDate = LocalDate.now()): HomeReport {
        val invoices = invoiceDao.getAll()
        val customers = customerDao.getAll()
        val offers = offerDao.getAll()
        val orders = orderDao.getAll()
        val business = businessProfileDao.get()
        val settings = appSettingsDao.get()
        val customersById = customers.associateBy { it.id }

        fun isPracticeCustomer(customerId: Long?): Boolean {
            val customer = customerId?.let { customersById[it] } ?: return false
            return isPracticeDataCustomerName(customer.name)
        }

        val toDoItems = mutableListOf<HomeToDoItem>()
        if (settings == null || settings.backupDestinationUri == null) {
            toDoItems += HomeToDoItem(HomeToDoKind.BACKUP_NOT_SET_UP, "Sicherung ist noch nicht eingerichtet")
        } else if (settings.lastBackupFailedAtEpochSeconds != null &&
            (settings.lastSuccessfulBackupAtEpochSeconds == null ||
                settings.lastBackupFailedAtEpochSeconds > settings.lastSuccessfulBackupAtEpochSeconds)
        ) {
            toDoItems += HomeToDoItem(HomeToDoKind.BACKUP_FAILED, "Die letzte Sicherung ist fehlgeschlagen")
        }

        var thisYearTurnover = BigDecimal.ZERO
        var thisYearOpen = BigDecimal.ZERO

        for (entity in invoices) {
            if (isPracticeCustomer(entity.customerId)) continue

            if (entity.status == InvoiceStatus.DRAFT) {
                val name = entity.customerId?.let { customersById[it]?.name } ?: "Kein Kunde"
                toDoItems += HomeToDoItem(
                    kind = HomeToDoKind.DRAFT_INVOICE,
                    invoiceId = entity.id,
                    label = "Entwurf: $name",
                )
                continue
            }
            if (entity.status != InvoiceStatus.FINALIZED) continue

            val gross = if (entity.isRetroactiveImport) {
                entity.retroactiveGrossTotal ?: BigDecimal.ZERO
            } else {
                val lines = lineItemDao.getForInvoice(entity.id).map { it.toDomain() }
                computeInvoiceTotals(lines, entity.discountPercent).gross
            }
            val paidSoFar = paymentDao.getForInvoice(entity.id).sumOf { it.amount }

            if (entity.invoiceDate.year == today.year) {
                thisYearTurnover = thisYearTurnover.add(gross)
                thisYearOpen = thisYearOpen.add(openAmount(gross, paidSoFar))
            }

            val dueDate = invoiceDueDate(entity.toDomain())
            if (derivePaymentStatus(gross, paidSoFar, dueDate, today) == PaymentStatus.OVERDUE) {
                val name = entity.frozenCustomer?.name
                    ?: entity.customerId?.let { customersById[it]?.name }
                    ?: "Kein Kunde"
                val reminderCount = reminderDao.getForInvoice(entity.id).size
                val open = openAmount(gross, paidSoFar)
                toDoItems += HomeToDoItem(
                    kind = HomeToDoKind.OVERDUE_INVOICE,
                    invoiceId = entity.id,
                    label = "${entity.number ?: entity.retroactiveOriginalNumber ?: "Rechnung"} · $name · " +
                        "$open € offen · ${reminderStageLabel(reminderCount)}",
                )
            }
        }

        for (order in orders) {
            if (isPracticeCustomer(order.customerId)) continue
            val displayStatus = deriveOrderDisplayStatus(order.toDomain())
            if (displayStatus == OrderDisplayStatus.CONFIRMED || displayStatus == OrderDisplayStatus.ON_THE_WAY) {
                val name = customersById[order.customerId]?.name ?: "Kein Kunde"
                toDoItems += HomeToDoItem(
                    kind = HomeToDoKind.ORDER_UNDELIVERED,
                    orderId = order.id,
                    label = "Auftrag noch nicht geliefert: $name",
                )
            }
        }

        val expiryCutoff = today.plusDays(7)
        for (offer in offers) {
            if (isPracticeCustomer(offer.customerId)) continue
            val validUntil = offer.validUntil ?: continue
            if (offer.status == OfferStatus.FINISHED && !validUntil.isBefore(today) && !validUntil.isAfter(expiryCutoff)) {
                val name = customersById[offer.customerId]?.name ?: "Kein Kunde"
                toDoItems += HomeToDoItem(
                    kind = HomeToDoKind.OFFER_EXPIRING_SOON,
                    offerId = offer.id,
                    label = "Angebot läuft bald ab: $name",
                )
            }
        }

        val year = today.year
        val candidates = invoiceDao.numbersForYearSeries(SeriesNumbering.queryPrefix(null, year))
        val nextNumberPreview = SeriesNumbering.nextNumber(null, year, settings?.deviceSeriesLetter ?: 'A', candidates)

        return HomeReport(
            businessName = business?.companyName.orEmpty(),
            nextInvoiceNumberPreview = nextNumberPreview,
            toDoItems = toDoItems,
            thisYearTurnoverGross = thisYearTurnover,
            thisYearOpenAmount = thisYearOpen,
            isEmptyInstall = customers.isEmpty() && invoices.isEmpty() && offers.isEmpty() && orders.isEmpty(),
        )
    }

    private fun reminderStageLabel(remindersAlreadyCreated: Int): String = when (remindersAlreadyCreated) {
        0 -> "Zahlungserinnerung fällig"
        1 -> "1. Mahnung fällig"
        2 -> "2. Mahnung fällig"
        else -> "2. Mahnung läuft"
    }
}
