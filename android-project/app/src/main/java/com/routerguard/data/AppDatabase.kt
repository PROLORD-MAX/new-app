package com.routerguard.data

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
import com.routerguard.model.ScheduleType
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "device_nicknames")
data class DeviceNicknameEntity(
    @PrimaryKey
    val mac: String, // Stored uppercase e.g. AA:BB:CC:DD:EE:FF
    val nickname: String,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "known_devices")
data class KnownDeviceEntity(
    @PrimaryKey
    val mac: String,
    val firstSeenAt: Long = System.currentTimeMillis(),
    val lastHostname: String = "",
)

@Entity(tableName = "block_schedules")
data class BlockScheduleEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val type: String = ScheduleType.BLOCK_DEVICE.name, // BLOCK_DEVICE or DAILY_REBOOT
    val mac: String,
    val deviceLabel: String,
    val startHour: Int,   // 0..23
    val startMinute: Int, // 0..59
    val endHour: Int,     // 0..23
    val endMinute: Int,   // 0..59
    val enabled: Boolean = true,
)

@Dao
interface DeviceNicknameDao {
    @Query("SELECT * FROM device_nicknames")
    fun observeAll(): Flow<List<DeviceNicknameEntity>>

    @Query("SELECT * FROM device_nicknames")
    suspend fun getAllOnce(): List<DeviceNicknameEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DeviceNicknameEntity)

    @Query("DELETE FROM device_nicknames WHERE mac = :mac")
    suspend fun deleteByMac(mac: String)
}

@Dao
interface KnownDeviceDao {
    @Query("SELECT mac FROM known_devices")
    suspend fun getAllKnownMacs(): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(devices: List<KnownDeviceEntity>)
}

@Dao
interface BlockScheduleDao {
    @Query("SELECT * FROM block_schedules ORDER BY id DESC")
    fun observeAll(): Flow<List<BlockScheduleEntity>>

    @Query("SELECT * FROM block_schedules")
    suspend fun getAllOnce(): List<BlockScheduleEntity>

    @Query("SELECT * FROM block_schedules WHERE enabled = 1")
    suspend fun getEnabledSchedules(): List<BlockScheduleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(schedule: BlockScheduleEntity): Long

    @Query("UPDATE block_schedules SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Query("DELETE FROM block_schedules WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Database(
    entities = [DeviceNicknameEntity::class, KnownDeviceEntity::class, BlockScheduleEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun nicknameDao(): DeviceNicknameDao
    abstract fun knownDeviceDao(): KnownDeviceDao
    abstract fun scheduleDao(): BlockScheduleDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "router_guard.db",
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
        }
    }
}
