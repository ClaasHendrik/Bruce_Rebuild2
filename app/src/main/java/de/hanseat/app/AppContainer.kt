package de.hanseat.app

import android.content.Context
import androidx.room.Room
import de.hanseat.core.data.CustomerRepository
import de.hanseat.core.data.HanseatDatabase

/**
 * Hand-rolled dependency container (no Hilt yet — kept out while the AGP/Kotlin toolchain was
 * already in flux during initial scaffolding; revisit if manual wiring becomes painful).
 */
class AppContainer(context: Context) {
    private val database: HanseatDatabase = Room.databaseBuilder(
        context.applicationContext,
        HanseatDatabase::class.java,
        HanseatDatabase.DATABASE_NAME,
    ).build()

    val customerRepository: CustomerRepository by lazy { CustomerRepository(database.customerDao()) }
}
