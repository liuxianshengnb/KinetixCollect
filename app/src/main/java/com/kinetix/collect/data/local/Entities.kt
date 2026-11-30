package com.kinetix.collect.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class TaskStatus {
    PENDING,      // 待开始
    COLLECTING,   // 采集中
    COMPLETED     // 已完成
}

enum class TaskSource {
    OFFICIAL,     // 官方/标准任务
    PERSONAL,     // 个人创建
    TENANT        // 团队/租户任务
}

enum class DataMode {
    FORMAL,       // 正式数据
    TEST          // 测试数据
}

enum class DeviceProtocol {
    BLE,          // 蓝牙低功耗
    NETWORK_TCP   // 局域网/IP端点
}

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: String,
    val hardwareModel: String,
    val targetCount: Int,
    val collectedCount: Int = 0,
    val difficultyStars: Int = 3,
    val deadlineMillis: Long? = null,
    val status: TaskStatus = TaskStatus.PENDING,
    val source: TaskSource = TaskSource.PERSONAL,
    val isClaimed: Boolean = true,
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "collection_records",
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("taskId"), Index("timestampMillis")]
)
data class CollectionRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long,
    val taskTitleSnapshot: String,
    val deviceName: String,
    val deviceAddress: String,
    val durationSeconds: Long,
    val mode: DataMode,
    val timestampMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "saved_devices")
data class SavedDeviceEntity(
    @PrimaryKey val address: String,
    val name: String,
    val modelTag: String,
    val protocol: DeviceProtocol,
    val lastRssi: Int = 0,
    val lastConnectedMillis: Long = System.currentTimeMillis()
)
