package de.hanseat.core.model

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class OrderTest {
    private val base = Order(id = 1, customerId = 1, orderDate = LocalDate.of(2026, 1, 1))

    @Test
    fun `no stage dates is open`() {
        assertEquals(OrderDisplayStatus.OPEN, deriveOrderDisplayStatus(base))
    }

    @Test
    fun `confirmed date gives confirmed status`() {
        val order = base.copy(confirmedAt = LocalDate.of(2026, 1, 2))
        assertEquals(OrderDisplayStatus.CONFIRMED, deriveOrderDisplayStatus(order))
    }

    @Test
    fun `all stage dates set gives delivered status`() {
        val order = base.copy(
            confirmedAt = LocalDate.of(2026, 1, 2),
            onTheWayAt = LocalDate.of(2026, 1, 3),
            deliveredAt = LocalDate.of(2026, 1, 4),
        )
        assertEquals(OrderDisplayStatus.DELIVERED, deriveOrderDisplayStatus(order))
    }

    @Test
    fun `cancelled takes priority over any stage dates`() {
        val order = base.copy(
            confirmedAt = LocalDate.of(2026, 1, 2),
            deliveredAt = LocalDate.of(2026, 1, 4),
            cancelledAt = LocalDate.of(2026, 1, 5),
        )
        assertEquals(OrderDisplayStatus.CANCELLED, deriveOrderDisplayStatus(order))
    }
}
