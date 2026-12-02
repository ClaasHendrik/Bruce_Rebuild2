package de.hanseat.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import de.hanseat.core.model.ListPreference
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ListPreferenceRepositoryTest {
    private lateinit var db: HanseatDatabase
    private lateinit var repository: ListPreferenceRepository

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), HanseatDatabase::class.java).build()
        repository = ListPreferenceRepository(db.listPreferenceDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `a list with no saved preference returns null`() = runTest {
        assertNull(repository.get("customers"))
    }

    @Test
    fun `saving a preference persists it, keyed by listId`() = runTest {
        repository.save(ListPreference(listId = "customers", sortField = "name", sortAscending = true, filter = "Müller"))
        repository.save(ListPreference(listId = "invoices", sortField = "date", sortAscending = false, filter = null))

        val customers = repository.get("customers")!!
        assertEquals("name", customers.sortField)
        assertEquals(true, customers.sortAscending)
        assertEquals("Müller", customers.filter)

        val invoices = repository.get("invoices")!!
        assertEquals("date", invoices.sortField)
        assertEquals(false, invoices.sortAscending)
    }

    @Test
    fun `saving again for the same listId replaces the previous preference`() = runTest {
        repository.save(ListPreference(listId = "customers", sortField = "name", sortAscending = true, filter = null))
        repository.save(ListPreference(listId = "customers", sortField = "city", sortAscending = false, filter = "Hamburg"))

        val reloaded = repository.get("customers")!!
        assertEquals("city", reloaded.sortField)
        assertEquals(false, reloaded.sortAscending)
        assertEquals("Hamburg", reloaded.filter)
    }
}
