package de.hanseat.core.data

import de.hanseat.core.model.ListPreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** §2.9: the remembered sort/filter choice for one list screen, keyed by its own listId. */
class ListPreferenceRepository(private val dao: ListPreferenceDao) {
    fun observe(listId: String): Flow<ListPreference?> = dao.observe(listId).map { it?.toDomain() }

    suspend fun get(listId: String): ListPreference? = dao.get(listId)?.toDomain()

    suspend fun save(preference: ListPreference) = dao.upsert(preference.toEntity())
}
