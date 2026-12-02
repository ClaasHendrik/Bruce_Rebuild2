package de.hanseat.core.data

import de.hanseat.core.model.InvoicePdfLayout
import de.hanseat.core.model.InvoiceTemplate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** §2.4: template CRUD, seeding a default FULL_LAYOUT template so PDF generation works before any calibration. */
class InvoiceTemplateRepository(private val dao: InvoiceTemplateDao) {

    fun observeAll(): Flow<List<InvoiceTemplate>> = dao.observeAll().map { it.map { e -> e.toDomain() } }

    suspend fun getById(id: Long): InvoiceTemplate? = dao.getById(id)?.toDomain()

    suspend fun insert(template: InvoiceTemplate): Long = dao.insert(template.toEntity())

    suspend fun update(template: InvoiceTemplate) = dao.update(template.toEntity())

    suspend fun delete(template: InvoiceTemplate) = dao.delete(template.toEntity())

    /** Returns the business's first template, creating the seeded default on first use. */
    suspend fun getOrCreateDefault(): InvoiceTemplate {
        val existing = dao.getFirst()
        if (existing != null) return existing.toDomain()
        val id = dao.insert(InvoicePdfLayout.defaultFullLayoutTemplate().toEntity())
        return dao.getById(id)!!.toDomain()
    }
}
