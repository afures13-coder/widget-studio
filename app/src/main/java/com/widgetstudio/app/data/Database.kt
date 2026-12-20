package com.widgetstudio.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/** Ana ekrandaki her widget örneği: bağımsız tasarım + ayarlar. */
@Entity(tableName = "widget_instances")
data class WidgetInstanceEntity(
    @PrimaryKey val appWidgetId: Int,
    val designId: String,
    val kind: String,
    val optionsJson: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "favorites")
data class FavoriteEntity(@PrimaryKey val designId: String, val addedAt: Long = System.currentTimeMillis())

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val body: String,
    /** note | todo | shopping */
    val type: String = "note",
    val color: String = "#FFE28A",
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "studio_designs")
data class StudioDesignEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val json: String,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "installed_packs")
data class InstalledPackEntity(
    @PrimaryKey val packId: String,
    val version: Int,
    val source: String = "local",
    val installedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "special_days")
data class SpecialDayEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val month: Int,
    val day: Int,
    val year: Int? = null,
    /** birthday | anniversary | other */
    val type: String = "other",
)

@Dao
interface WidgetDao {
    @Query("SELECT * FROM widget_instances") suspend fun instances(): List<WidgetInstanceEntity>
    @Query("SELECT * FROM widget_instances") fun instancesFlow(): Flow<List<WidgetInstanceEntity>>
    @Query("SELECT * FROM widget_instances WHERE appWidgetId = :id") suspend fun instance(id: Int): WidgetInstanceEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertInstance(e: WidgetInstanceEntity)
    @Query("DELETE FROM widget_instances WHERE appWidgetId = :id") suspend fun deleteInstance(id: Int)

    @Query("SELECT * FROM favorites ORDER BY addedAt DESC") fun favoritesFlow(): Flow<List<FavoriteEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun addFavorite(f: FavoriteEntity)
    @Query("DELETE FROM favorites WHERE designId = :id") suspend fun removeFavorite(id: String)

    @Query("SELECT * FROM notes ORDER BY updatedAt DESC") fun notesFlow(): Flow<List<NoteEntity>>
    @Query("SELECT * FROM notes ORDER BY updatedAt DESC") suspend fun notes(): List<NoteEntity>
    @Query("SELECT * FROM notes WHERE id = :id") suspend fun note(id: Long): NoteEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertNote(n: NoteEntity): Long
    @Query("DELETE FROM notes WHERE id = :id") suspend fun deleteNote(id: Long)

    @Query("SELECT * FROM studio_designs ORDER BY updatedAt DESC") fun studioFlow(): Flow<List<StudioDesignEntity>>
    @Query("SELECT * FROM studio_designs ORDER BY updatedAt DESC") suspend fun studioDesigns(): List<StudioDesignEntity>
    @Query("SELECT * FROM studio_designs WHERE id = :id") suspend fun studio(id: Long): StudioDesignEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertStudio(s: StudioDesignEntity): Long
    @Query("DELETE FROM studio_designs WHERE id = :id") suspend fun deleteStudio(id: Long)

    @Query("SELECT * FROM installed_packs") fun packsFlow(): Flow<List<InstalledPackEntity>>
    @Query("SELECT * FROM installed_packs") suspend fun packs(): List<InstalledPackEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun installPack(p: InstalledPackEntity)
    @Query("DELETE FROM installed_packs WHERE packId = :id") suspend fun uninstallPack(id: String)

    @Query("SELECT * FROM special_days ORDER BY month, day") fun specialDaysFlow(): Flow<List<SpecialDayEntity>>
    @Query("SELECT * FROM special_days") suspend fun specialDays(): List<SpecialDayEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertSpecialDay(d: SpecialDayEntity): Long
    @Query("DELETE FROM special_days WHERE id = :id") suspend fun deleteSpecialDay(id: Long)
}

@Database(
    entities = [WidgetInstanceEntity::class, FavoriteEntity::class, NoteEntity::class, StudioDesignEntity::class,
        InstalledPackEntity::class, SpecialDayEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): WidgetDao

    companion object {
        @Volatile private var instance: AppDatabase? = null
        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "widget_studio.db")
                .build().also { instance = it }
        }
    }
}
