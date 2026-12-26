package nl.misterverhoef.lekkerweertje.core.data.local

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
import nl.misterverhoef.lekkerweertje.core.domain.SavedLocation

@Entity(tableName = "saved_locations")
data class SavedLocationEntity(
    @PrimaryKey val id: String,
    val name: String,
    val adminRegion: String,
    val countryName: String,
    val countryCode: String,
    val latitude: Double,
    val longitude: Double,
    val timezone: String,
    val isActive: Boolean,
    val isCurrentGps: Boolean,
    val isFavorite: Boolean = false,
    val sortOrder: Int
) {
    fun toDomain() = SavedLocation(
        id = id,
        name = name,
        adminRegion = adminRegion,
        countryName = countryName,
        countryCode = countryCode,
        latitude = latitude,
        longitude = longitude,
        timezone = timezone,
        isActive = isActive,
        isCurrentGps = isCurrentGps,
        isFavorite = isFavorite,
        sortOrder = sortOrder
    )

    companion object {
        fun fromDomain(loc: SavedLocation) = SavedLocationEntity(
            id = loc.id,
            name = loc.name,
            adminRegion = loc.adminRegion,
            countryName = loc.countryName,
            countryCode = loc.countryCode,
            latitude = loc.latitude,
            longitude = loc.longitude,
            timezone = loc.timezone,
            isActive = loc.isActive,
            isCurrentGps = loc.isCurrentGps,
            isFavorite = loc.isFavorite,
            sortOrder = loc.sortOrder
        )
    }
}

@Entity(tableName = "weather_cache")
data class WeatherCacheEntity(
    @PrimaryKey val locationId: String,
    val payloadJson: String,
    val fetchedAtEpochMs: Long
)

@Entity(tableName = "model_cache")
data class ModelCacheEntity(
    @PrimaryKey val locationId: String,
    val payloadJson: String,
    val fetchedAtEpochMs: Long
)

@Entity(tableName = "alert_cache")
data class AlertCacheEntity(
    @PrimaryKey val countryCode: String,
    val payloadJson: String,
    val fetchedAtEpochMs: Long
)

@Dao
interface LocationDao {
    @Query("SELECT * FROM saved_locations ORDER BY isFavorite DESC, isCurrentGps DESC, sortOrder ASC, name ASC")
    fun observeAll(): Flow<List<SavedLocationEntity>>

    @Query("SELECT COUNT(*) FROM saved_locations")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(location: SavedLocationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(locations: List<SavedLocationEntity>)

    @Query("UPDATE saved_locations SET isActive = 0")
    suspend fun clearActive()

    @Query("UPDATE saved_locations SET isActive = 1 WHERE id = :id")
    suspend fun markActive(id: String)

    @Query("UPDATE saved_locations SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun setFavorite(id: String, isFavorite: Boolean)

    @Query("DELETE FROM saved_locations WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT * FROM saved_locations ORDER BY isFavorite DESC, sortOrder ASC LIMIT 1")
    suspend fun getFirst(): SavedLocationEntity?
}

@Dao
interface CacheDao {
    @Query("SELECT * FROM weather_cache WHERE locationId = :locationId")
    fun observeWeather(locationId: String): Flow<WeatherCacheEntity?>

    @Query("SELECT * FROM weather_cache")
    fun observeAllWeather(): Flow<List<WeatherCacheEntity>>

    @Query("SELECT * FROM weather_cache WHERE locationId = :locationId")
    suspend fun getWeather(locationId: String): WeatherCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWeather(entity: WeatherCacheEntity)

    @Query("SELECT * FROM model_cache WHERE locationId = :locationId")
    fun observeModels(locationId: String): Flow<ModelCacheEntity?>

    @Query("SELECT * FROM model_cache WHERE locationId = :locationId")
    suspend fun getModels(locationId: String): ModelCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertModels(entity: ModelCacheEntity)

    @Query("SELECT * FROM alert_cache WHERE countryCode = :countryCode")
    fun observeAlerts(countryCode: String): Flow<AlertCacheEntity?>

    @Query("SELECT * FROM alert_cache WHERE countryCode = :countryCode")
    suspend fun getAlerts(countryCode: String): AlertCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAlerts(entity: AlertCacheEntity)

    @Query("SELECT COUNT(*) FROM weather_cache")
    fun observeWeatherCacheCount(): Flow<Int>

    @Query("DELETE FROM weather_cache")
    suspend fun clearWeatherCache()

    @Query("DELETE FROM model_cache")
    suspend fun clearModelCache()

    @Query("DELETE FROM alert_cache")
    suspend fun clearAlertCache()
}

@Database(
    entities = [
        SavedLocationEntity::class,
        WeatherCacheEntity::class,
        ModelCacheEntity::class,
        AlertCacheEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun locationDao(): LocationDao
    abstract fun cacheDao(): CacheDao

    companion object {
        private val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE saved_locations ADD COLUMN isFavorite INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE saved_locations SET isFavorite = 1 WHERE id IN ('default_utrecht', 'default_amsterdam')")
            }
        }

        fun create(context: Context): AppDatabase = Room.databaseBuilder(
            context.applicationContext,
            AppDatabase::class.java,
            "lekker_weertje.db"
        ).addMigrations(MIGRATION_1_2)
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()
    }
}
