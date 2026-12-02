package de.hanseat.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import de.hanseat.core.model.FontOption
import de.hanseat.core.model.InvalidIbanException
import de.hanseat.core.model.InvalidPostalCodeException
import de.hanseat.core.model.InvalidVatIdException
import de.hanseat.core.model.StartPage
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SettingsRepositoryTest {
    private lateinit var db: HanseatDatabase
    private lateinit var repository: SettingsRepository

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), HanseatDatabase::class.java).build()
        repository = SettingsRepository(db.businessProfileDao(), db.appSettingsDao())
        runBlocking {
            db.businessProfileDao().ensureRowExists()
            db.appSettingsDao().ensureRowExists()
        }
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `updating the business profile with valid data persists`() = runTest {
        val profile = repository.getBusinessProfile()!!.copy(
            companyName = "Test GmbH", street = "Musterweg", houseNumber = "1",
            postalCode = "12345", city = "Berlin", taxNumber = "12/345/67890",
            iban = "DE89370400440532013000",
        )
        repository.updateBusinessProfile(profile)

        val reloaded = repository.getBusinessProfile()!!
        assertEquals("Test GmbH", reloaded.companyName)
        assertEquals("DE89370400440532013000", reloaded.iban)
    }

    @Test
    fun `an invalid IBAN is refused`() = runTest {
        val profile = repository.getBusinessProfile()!!.copy(iban = "DE00000000000000000000")
        assertThrows(InvalidIbanException::class.java) {
            runBlocking { repository.updateBusinessProfile(profile) }
        }
    }

    @Test
    fun `an invalid VAT ID format is refused`() = runTest {
        val profile = repository.getBusinessProfile()!!.copy(vatId = "DE123")
        assertThrows(InvalidVatIdException::class.java) {
            runBlocking { repository.updateBusinessProfile(profile) }
        }
    }

    @Test
    fun `a postal code that does not match the business's own country is refused`() = runTest {
        val profile = repository.getBusinessProfile()!!.copy(country = "DE", postalCode = "ABC")
        assertThrows(InvalidPostalCodeException::class.java) {
            runBlocking { repository.updateBusinessProfile(profile) }
        }
    }

    @Test
    fun `updating app settings persists the device series letter and start page`() = runTest {
        val settings = repository.getAppSettings()!!.copy(deviceSeriesLetter = 'B', startPage = StartPage.INVOICE_LIST)
        repository.updateAppSettings(settings)

        val reloaded = repository.getAppSettings()!!
        assertEquals('B', reloaded.deviceSeriesLetter)
        assertEquals(StartPage.INVOICE_LIST, reloaded.startPage)
        assertEquals(FontOption.STANDARD, reloaded.fontOption)
    }
}
