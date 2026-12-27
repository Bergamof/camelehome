package fr.camelehome.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "launches")
data class LaunchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val app: String,
    val time: Long,
    val minuteOfDay: Int,
    val dayOfWeek: Int,
    val placeId: Long?,
    val headset: Boolean,
    val charging: Boolean,
    val posture: String,
    val previousApp: String?,
)

@Entity(tableName = "places")
data class PlaceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val latitude: Double,
    val longitude: Double,
    val samples: Int,
    val nightSamples: Int,
    val officeSamples: Int,
    val name: String?,
)

@Entity(tableName = "groups")
data class GroupEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String)

/** La clé sur [app] garantit qu'une application n'a qu'un groupe. */
@Entity(tableName = "members")
data class MemberEntity(@PrimaryKey val app: String, val groupId: Long)

@Entity(tableName = "preferences")
data class PreferenceEntity(
    @PrimaryKey val app: String,
    val pinned: Boolean = false,
    val hidden: Boolean = false,
    val neverSuggest: Boolean = false,
    /** Identifiants de lieux séparés par des virgules. */
    val blockedPlaces: String = "",
    /** Dernier groupe choisi à la main, repris par le groupement automatique. */
    val preferredGroup: String? = null,
)

@Entity(tableName = "widgets")
data class WidgetEntity(
    @PrimaryKey val widgetId: Int,
    val packageName: String,
    /** Hauteurs choisies pour les écrans étroits et larges. */
    val heightCompact: Int,
    val heightWide: Int,
)

@Dao
interface LaunchDao {
    @Insert
    suspend fun insert(vararg launches: LaunchEntity)

    @Query("SELECT * FROM launches WHERE time >= :since ORDER BY time")
    suspend fun since(since: Long): List<LaunchEntity>

    @Query("SELECT * FROM launches ORDER BY time")
    fun observe(): Flow<List<LaunchEntity>>

    @Query("DELETE FROM launches WHERE time < :before")
    suspend fun prune(before: Long)

    @Query("DELETE FROM launches")
    suspend fun clear()

    @Query("SELECT COUNT(*) FROM launches")
    suspend fun count(): Int
}

@Dao
interface PlaceDao {
    @Upsert
    suspend fun upsert(place: PlaceEntity): Long

    @Query("SELECT * FROM places")
    suspend fun all(): List<PlaceEntity>

    @Query("SELECT * FROM places")
    fun observe(): Flow<List<PlaceEntity>>

    @Query("UPDATE places SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String?)

    @Query("DELETE FROM places")
    suspend fun clear()
}

@Dao
interface GroupDao {
    @Insert
    suspend fun insert(group: GroupEntity): Long

    @Query("SELECT * FROM groups")
    suspend fun groups(): List<GroupEntity>

    @Query("SELECT * FROM groups")
    fun observeGroups(): Flow<List<GroupEntity>>

    @Query("SELECT * FROM members")
    fun observeMembers(): Flow<List<MemberEntity>>

    @Upsert
    suspend fun upsert(members: List<MemberEntity>)

    @Query("UPDATE groups SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("DELETE FROM members WHERE app IN (:apps)")
    suspend fun removeMembers(apps: List<String>)

    @Query("DELETE FROM members WHERE groupId = :id")
    suspend fun removeMembersOf(id: Long)

    @Query("DELETE FROM groups WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM groups WHERE id NOT IN (SELECT groupId FROM members)")
    suspend fun deleteEmpty()
}

@Dao
interface PreferenceDao {
    @Query("SELECT * FROM preferences")
    fun observe(): Flow<List<PreferenceEntity>>

    @Query("SELECT * FROM preferences WHERE app = :app")
    suspend fun find(app: String): PreferenceEntity?

    @Upsert
    suspend fun upsert(preference: PreferenceEntity)
}

@Dao
interface WidgetDao {
    @Query("SELECT * FROM widgets")
    fun observe(): Flow<List<WidgetEntity>>

    @Upsert
    suspend fun upsert(widget: WidgetEntity)

    @Query("DELETE FROM widgets WHERE widgetId = :widgetId")
    suspend fun delete(widgetId: Int)
}

@Database(
    entities = [
        LaunchEntity::class, PlaceEntity::class, GroupEntity::class, MemberEntity::class,
        PreferenceEntity::class, WidgetEntity::class,
    ],
    version = 1,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun launches(): LaunchDao
    abstract fun places(): PlaceDao
    abstract fun groups(): GroupDao
    abstract fun preferences(): PreferenceDao
    abstract fun widgets(): WidgetDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "camelehome.db").build()
    }
}
