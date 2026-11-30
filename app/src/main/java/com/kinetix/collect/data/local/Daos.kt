package com.kinetix.collect.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY createdAtMillis DESC")
    fun observeAllTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE isClaimed = 1 ORDER BY createdAtMillis DESC")
    fun observeClaimedTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun getTaskById(id: Long): TaskEntity?

    @Query("SELECT * FROM tasks ORDER BY createdAtMillis DESC")
    suspend fun getAllTasksSnapshot(): List<TaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(tasks: List<TaskEntity>)

    @Update
    suspend fun updateTask(task: TaskEntity)

    @Delete
    suspend fun deleteTask(task: TaskEntity)

    @Query("DELETE FROM tasks")
    suspend fun clearAll()
}

@Dao
interface RecordDao {
    @Query("SELECT * FROM collection_records ORDER BY timestampMillis DESC")
    fun observeAllRecords(): Flow<List<CollectionRecordEntity>>

    @Query("SELECT * FROM collection_records WHERE timestampMillis >= :startOfDayMillis ORDER BY timestampMillis DESC")
    fun observeRecordsSince(startOfDayMillis: Long): Flow<List<CollectionRecordEntity>>

    @Query("SELECT * FROM collection_records ORDER BY timestampMillis DESC")
    suspend fun getAllRecordsSnapshot(): List<CollectionRecordEntity>

    @Insert
    suspend fun insertRecord(record: CollectionRecordEntity): Long

    @Query("DELETE FROM collection_records")
    suspend fun clearAll()
}

@Dao
interface DeviceDao {
    @Query("SELECT * FROM saved_devices ORDER BY lastConnectedMillis DESC")
    fun observeSavedDevices(): Flow<List<SavedDeviceEntity>>

    @Query("SELECT * FROM saved_devices ORDER BY lastConnectedMillis DESC")
    suspend fun getAllDevicesSnapshot(): List<SavedDeviceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDevice(device: SavedDeviceEntity)

    @Delete
    suspend fun deleteDevice(device: SavedDeviceEntity)

    @Query("DELETE FROM saved_devices")
    suspend fun clearAll()
}
