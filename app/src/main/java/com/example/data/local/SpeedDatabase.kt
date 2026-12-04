package com.example.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "daily_usage")
data class DailyUsageEntity(
    @PrimaryKey val dateKey: String, // Format: yyyy-MM-dd
    val wifiBytes: Long = 0L,
    val mobileBytes: Long = 0L,
    val updatedAtMs: Long = System.currentTimeMillis(),
) {
    val totalBytes: Long get() = wifiBytes + mobileBytes
}

@Entity(tableName = "speed_tests")
data class SpeedTestEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long,
    val networkType: String,
    val pingMs: Int,
    val jitterMs: Int,
    val downloadBytesPerSec: Long,
    val uploadBytesPerSec: Long,
)

@Dao
interface DailyUsageDao {
    @Query("SELECT * FROM daily_usage ORDER BY dateKey DESC")
    fun observeAllUsage(): Flow<List<DailyUsageEntity>>

    @Query("SELECT * FROM daily_usage WHERE dateKey = :dateKey LIMIT 1")
    suspend fun getUsageForDate(dateKey: String): DailyUsageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DailyUsageEntity)

    @Transaction
    suspend fun addTraffic(dateKey: String, wifiDelta: Long, mobileDelta: Long) {
        if (wifiDelta <= 0L && mobileDelta <= 0L) return
        val existing = getUsageForDate(dateKey)
        val updated = if (existing == null) {
            DailyUsageEntity(
                dateKey = dateKey,
                wifiBytes = wifiDelta.coerceAtLeast(0L),
                mobileBytes = mobileDelta.coerceAtLeast(0L),
                updatedAtMs = System.currentTimeMillis(),
            )
        } else {
            existing.copy(
                wifiBytes = existing.wifiBytes + wifiDelta.coerceAtLeast(0L),
                mobileBytes = existing.mobileBytes + mobileDelta.coerceAtLeast(0L),
                updatedAtMs = System.currentTimeMillis(),
            )
        }
        upsert(updated)
    }

    @Query("DELETE FROM daily_usage")
    suspend fun clearAll()
}

@Dao
interface SpeedTestDao {
    @Query("SELECT * FROM speed_tests ORDER BY timestampMs DESC LIMIT 20")
    fun observeRecentTests(): Flow<List<SpeedTestEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTest(test: SpeedTestEntity)

    @Query("DELETE FROM speed_tests")
    suspend fun clearAll()
}

@Database(
    entities = [DailyUsageEntity::class, SpeedTestEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class SpeedDatabase : RoomDatabase() {
    abstract fun dailyUsageDao(): DailyUsageDao
    abstract fun speedTestDao(): SpeedTestDao
}
