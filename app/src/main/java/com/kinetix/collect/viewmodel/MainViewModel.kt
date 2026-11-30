package com.kinetix.collect.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.kinetix.collect.data.local.CollectionRecordEntity
import com.kinetix.collect.data.local.DataMode
import com.kinetix.collect.data.local.DeviceProtocol
import com.kinetix.collect.data.local.OperatorPreferences
import com.kinetix.collect.data.local.OperatorProfile
import com.kinetix.collect.data.local.SavedDeviceEntity
import com.kinetix.collect.data.local.TaskEntity
import com.kinetix.collect.data.local.TaskSource
import com.kinetix.collect.data.local.TaskStatus
import com.kinetix.collect.data.repository.CollectRepository
import com.kinetix.collect.hardware.ActiveDeviceConnection
import com.kinetix.collect.hardware.BleDeviceManager
import com.kinetix.collect.hardware.ScannedBleDevice
import com.kinetix.collect.util.LogExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class TodayMetrics(
    val durationMinutes: Long = 0L,
    val durationRemainderSeconds: Long = 0L,
    val episodeCount: Int = 0
)

class MainViewModel(
    private val repository: CollectRepository,
    private val operatorPreferences: OperatorPreferences,
    val bleDeviceManager: BleDeviceManager
) : ViewModel() {

    val allTasks: StateFlow<List<TaskEntity>> = repository.observeAllTasks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val claimedTasks: StateFlow<List<TaskEntity>> = repository.observeClaimedTasks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allRecords: StateFlow<List<CollectionRecordEntity>> = repository.observeAllRecords()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val savedDevices: StateFlow<List<SavedDeviceEntity>> = repository.observeSavedDevices()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val operatorProfile: StateFlow<OperatorProfile> = operatorPreferences.profileFlow
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            OperatorProfile("", "", "")
        )

    private val _selectedDataMode = MutableStateFlow(DataMode.FORMAL)
    val selectedDataMode: StateFlow<DataMode> = _selectedDataMode.asStateFlow()

    val todayMetrics: StateFlow<TodayMetrics> = combine(
        repository.observeTodayRecords(),
        _selectedDataMode
    ) { records, mode ->
        val filtered = records.filter { it.mode == mode }
        val totalSec = filtered.sumOf { it.durationSeconds }
        TodayMetrics(
            durationMinutes = totalSec / 60L,
            durationRemainderSeconds = totalSec % 60L,
            episodeCount = filtered.size
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayMetrics())

    val isBleScanning: StateFlow<Boolean> = bleDeviceManager.isScanning
    val scannedBleDevices: StateFlow<List<ScannedBleDevice>> = bleDeviceManager.scannedDevices
    val activeConnection: StateFlow<ActiveDeviceConnection?> = bleDeviceManager.activeConnection
    val hardwareMessage: StateFlow<String?> = bleDeviceManager.statusMessage

    private val _uiToast = MutableStateFlow<String?>(null)
    val uiToast: StateFlow<String?> = _uiToast.asStateFlow()

    fun setDataMode(mode: DataMode) {
        _selectedDataMode.value = mode
    }

    fun createTask(
        title: String,
        category: String,
        hardwareModel: String,
        targetCount: Int,
        difficultyStars: Int,
        deadlineMillis: Long?,
        source: TaskSource,
        isClaimed: Boolean,
        notes: String
    ) {
        viewModelScope.launch {
            repository.createTask(
                TaskEntity(
                    title = title.trim(),
                    category = category.trim().ifBlank { "通用" },
                    hardwareModel = hardwareModel.trim().ifBlank { "未指定" },
                    targetCount = targetCount.coerceAtLeast(1),
                    difficultyStars = difficultyStars.coerceIn(1, 5),
                    deadlineMillis = deadlineMillis,
                    status = TaskStatus.PENDING,
                    source = source,
                    isClaimed = isClaimed,
                    notes = notes.trim()
                )
            )
            _uiToast.value = "已创建任务「${title.trim()}」"
        }
    }

    fun toggleClaimTask(task: TaskEntity) {
        viewModelScope.launch {
            repository.toggleClaimTask(task)
            _uiToast.value = if (!task.isClaimed) "已领取到我的任务" else "已移出我的任务"
        }
    }

    fun deleteTask(task: TaskEntity) {
        viewModelScope.launch {
            repository.deleteTask(task)
            _uiToast.value = "已删除任务"
        }
    }

    fun recordEpisode(task: TaskEntity, durationSeconds: Long, mode: DataMode) {
        val conn = activeConnection.value
        viewModelScope.launch {
            repository.recordCollectionEpisode(
                taskId = task.id,
                deviceName = conn?.name ?: "本机传感器",
                deviceAddress = conn?.address ?: "LOCAL",
                durationSeconds = durationSeconds,
                mode = mode
            )
            _uiToast.value = "已保存 1 条${if (mode == DataMode.FORMAL) "正式" else "测试"}采集记录 (${durationSeconds}s)"
        }
    }

    fun connectAndSaveBleDevice(device: ScannedBleDevice, modelTag: String = "BLE") {
        bleDeviceManager.connectBleDevice(device.address, device.name, modelTag)
        viewModelScope.launch {
            repository.saveDevice(
                SavedDeviceEntity(
                    address = device.address,
                    name = device.name,
                    modelTag = modelTag,
                    protocol = DeviceProtocol.BLE,
                    lastRssi = device.rssi
                )
            )
        }
    }

    fun addManualNetworkDevice(name: String, address: String, modelTag: String) {
        val cleanName = name.trim()
        val cleanAddress = address.trim()
        val cleanModel = modelTag.trim().ifBlank { "TCP" }
        if (cleanName.isBlank() || cleanAddress.isBlank()) return
        viewModelScope.launch {
            repository.saveDevice(
                SavedDeviceEntity(
                    address = cleanAddress,
                    name = cleanName,
                    modelTag = cleanModel,
                    protocol = DeviceProtocol.NETWORK_TCP,
                    lastRssi = 0
                )
            )
            bleDeviceManager.attachNetworkDevice(cleanAddress, cleanName, cleanModel)
            _uiToast.value = "已添加并连接设备 $cleanName"
        }
    }

    fun reconnectSavedDevice(device: SavedDeviceEntity) {
        if (device.protocol == DeviceProtocol.BLE) {
            bleDeviceManager.connectBleDevice(device.address, device.name, device.modelTag)
        } else {
            bleDeviceManager.attachNetworkDevice(device.address, device.name, device.modelTag)
        }
    }

    fun removeSavedDevice(device: SavedDeviceEntity) {
        if (activeConnection.value?.address == device.address) {
            bleDeviceManager.disconnect()
        }
        viewModelScope.launch {
            repository.removeDevice(device)
            _uiToast.value = "已移除设备 ${device.name}"
        }
    }

    fun saveOperatorProfile(name: String, operatorId: String, endpointUrl: String) {
        viewModelScope.launch {
            operatorPreferences.saveProfile(name, operatorId, endpointUrl)
            _uiToast.value = "操作员信息已保存"
        }
    }

    fun importTasksFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val importedCount = withContext(Dispatchers.IO) {
                runCatching {
                    val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: return@runCatching 0
                    val parsed = LogExporter.parseTasksFromJson(text)
                    if (parsed.isNotEmpty()) {
                        repository.importTasks(parsed)
                    }
                    parsed.size
                }.getOrElse { -1 }
            }
            _uiToast.value = when {
                importedCount > 0 -> "成功导入 $importedCount 条任务"
                importedCount == 0 -> "文件中未检测到有效任务条目"
                else -> "JSON 解析失败，请检查文件格式"
            }
        }
    }

    fun exportLogs(context: Context) {
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                LogExporter.exportToJsonFile(
                    context = context,
                    profile = operatorProfile.value,
                    tasks = repository.snapshotTasks(),
                    records = repository.snapshotRecords(),
                    devices = repository.snapshotDevices()
                )
            }
            LogExporter.shareLogFile(context, file)
        }
    }

    fun signOutOperator() {
        viewModelScope.launch {
            operatorPreferences.clearProfile()
            _uiToast.value = "已清除当前操作员会话"
        }
    }

    fun wipeAllLocalData() {
        viewModelScope.launch {
            bleDeviceManager.disconnect()
            repository.wipeAllData()
            operatorPreferences.clearProfile()
            _uiToast.value = "本地数据库与配置已清空"
        }
    }

    fun consumeToast() {
        _uiToast.value = null
        bleDeviceManager.clearMessage()
    }

    class Factory(
        private val repository: CollectRepository,
        private val operatorPreferences: OperatorPreferences,
        private val bleDeviceManager: BleDeviceManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository, operatorPreferences, bleDeviceManager) as T
        }
    }
}
