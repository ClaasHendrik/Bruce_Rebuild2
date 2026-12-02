package de.hanseat.core.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import de.hanseat.core.model.ListPreference
import kotlinx.coroutines.flow.Flow

/** §2.9: one row per list screen, keyed by that screen's own [listId]. */
@Entity(tableName = "list_preferences")
data class ListPreferenceEntity(
    @PrimaryKey val listId: String,
    val sortField: String,
    val sortAscending: Boolean,
    val filter: String?,
)

fun ListPreferenceEntity.toDomain() = ListPreference(listId, sortField, sortAscending, filter)
fun ListPreference.toEntity() = ListPreferenceEntity(listId, sortField, sortAscending, filter)

@Dao
interface ListPreferenceDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ListPreferenceEntity)

    @Query("SELECT * FROM list_preferences WHERE listId = :listId")
    suspend fun get(listId: String): ListPreferenceEntity?

    @Query("SELECT * FROM list_preferences WHERE listId = :listId")
    fun observe(listId: String): Flow<ListPreferenceEntity?>
}
