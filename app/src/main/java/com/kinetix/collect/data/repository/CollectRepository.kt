package com.kinetix.collect.data.repository

import com.kinetix.collect.data.local.CollectionRecordEntity
import com.kinetix.collect.data.local.DataMode
import com.kinetix.collect.data.local.DeviceDao
import com.kinetix.collect.data.local.RecordDao
import com.kinetix.collect.data.local.SavedDeviceEntity
import com.kinetix.collect.data.local.TaskDao
import com.kinetix.collect.data.local.TaskEntity
import com.kinetix.collect.data.local.TaskStatus
import kotlinx.coroutines.flow.Flow
import java.util.Calendar

class CollectRepository(
    private val taskDao: TaskDao,
    private val recordDao: RecordDao,
    private val deviceDao: DeviceDao
) {
    fun observeAllTasks(): Flow<List<TaskEntity>> = taskDao.observeAllTasks()
    fun observeClaimedTasks(): Flow<List<TaskEntity>> = taskDao.observeClaimedTasks()
    fun observeAllRecords(): Flow<List<CollectionRecordEntity>> = recordDao.observeAllRecords()
    fun observeSavedDevices(): Flow<List<SavedDeviceEntity>> = deviceDao.observeSavedDevices()

    fun observeTodayRecords(): Flow<List<CollectionRecordEntity>> {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return recordDao.observeRecordsSince(cal.timeInMillis)
    }

    suspend fun createTask(task: TaskEntity): Long = taskDao.insertTask(task)

    suspend fun importTasks(tasks: List<TaskEntity>) = taskDao.insertTasks(tasks)

    suspend fun toggleClaimTask(task: TaskEntity) {
        taskDao.updateTask(task.copy(isClaimed = !task.isClaimed))
    }

    suspend fun deleteTask(task: TaskEntity) = taskDao.deleteTask(task)

    suspend fun recordCollectionEpisode(
        taskId: Long,
        deviceName: String,
        deviceAddress: String,
        durationSeconds: Long,
        mode: DataMode
    ) {
        val task = taskDao.getTaskById(taskId) ?: return
        recordDao.insertRecord(
            CollectionRecordEntity(
                taskId = task.id,
                taskTitleSnapshot = task.title,
                deviceName = deviceName,
                deviceAddress = deviceAddress,
                durationSeconds = durationSeconds.coerceAtLeast(1L),
                mode = mode
            )
        )
        val newCount = task.collectedCount + 1
        val newStatus = when {
            newCount >= task.targetCount -> TaskStatus.COMPLETED
            newCount > 0 -> TaskStatus.COLLECTING
            else -> TaskStatus.PENDING
        }
        taskDao.updateTask(
            task.copy(
                collectedCount = newCount,
                status = newStatus,
                isClaimed = true
            )
        )
    }

    suspend fun saveDevice(device: SavedDeviceEntity) = deviceDao.upsertDevice(device)

    suspend fun removeDevice(device: SavedDeviceEntity) = deviceDao.deleteDevice(device)

    suspend fun snapshotTasks(): List<TaskEntity> = taskDao.getAllTasksSnapshot()
    suspend fun snapshotRecords(): List<CollectionRecordEntity> = recordDao.getAllRecordsSnapshot()
    suspend fun snapshotDevices(): List<SavedDeviceEntity> = deviceDao.getAllDevicesSnapshot()

    suspend fun wipeAllData() {
        recordDao.clearAll()
        taskDao.clearAll()
        deviceDao.clearAll()
    }
}
