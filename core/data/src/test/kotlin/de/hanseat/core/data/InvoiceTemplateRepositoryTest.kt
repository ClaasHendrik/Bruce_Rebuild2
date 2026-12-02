package de.hanseat.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import de.hanseat.core.model.TemplateLayoutMode
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class InvoiceTemplateRepositoryTest {
    private lateinit var db: HanseatDatabase
    private lateinit var repository: InvoiceTemplateRepository

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), HanseatDatabase::class.java).build()
        repository = InvoiceTemplateRepository(db.invoiceTemplateDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `getOrCreateDefault seeds a full-layout template on first use`() = runTest {
        val template = repository.getOrCreateDefault()
        assertEquals(TemplateLayoutMode.FULL_LAYOUT, template.layoutMode)
        assertEquals("Standard", db.invoiceTemplateDao().getFirst()?.name)
    }

    @Test
    fun `getOrCreateDefault never creates a second template once one exists`() = runTest {
        val first = repository.getOrCreateDefault()
        val second = repository.getOrCreateDefault()
        assertEquals(first.id, second.id)
    }
}
