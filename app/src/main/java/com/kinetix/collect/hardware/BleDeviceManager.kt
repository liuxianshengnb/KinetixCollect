package com.kinetix.collect.hardware

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class ScannedBleDevice(
    val address: String,
    val name: String,
    val rssi: Int
)

enum class ConnectionStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED
}

data class ActiveDeviceConnection(
    val address: String,
    val name: String,
    val modelTag: String,
    val isBle: Boolean,
    val status: ConnectionStatus
)

class BleDeviceManager(private val context: Context) {

    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter?
        get() = bluetoothManager?.adapter

    private var activeGatt: BluetoothGatt? = null

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _scannedDevices = MutableStateFlow<List<ScannedBleDevice>>(emptyList())
    val scannedDevices: StateFlow<List<ScannedBleDevice>> = _scannedDevices.asStateFlow()

    private val _activeConnection = MutableStateFlow<ActiveDeviceConnection?>(null)
    val activeConnection: StateFlow<ActiveDeviceConnection?> = _activeConnection.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun isBluetoothEnabled(): Boolean = bluetoothAdapter?.isEnabled == true

    private val scanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val address = device.address ?: return
            val name = result.scanRecord?.deviceName
                ?: device.name
                ?: "未命名 BLE 设备"
            val item = ScannedBleDevice(address = address, name = name, rssi = result.rssi)

            _scannedDevices.update { current ->
                val map = current.associateBy { it.address }.toMutableMap()
                map[address] = item
                map.values.sortedByDescending { it.rssi }
            }
        }

        override fun onScanFailed(errorCode: Int) {
            _isScanning.value = false
            _statusMessage.value = "蓝牙扫描失败 (错误码: $errorCode)"
        }
    }

    @SuppressLint("MissingPermission")
    fun startScan() {
        val adapter = bluetoothAdapter
        if (adapter == null) {
            _statusMessage.value = "当前设备不支持蓝牙硬件"
            return
        }
        if (!adapter.isEnabled) {
            _statusMessage.value = "请先在系统设置中开启蓝牙"
            return
        }
        val scanner = adapter.bluetoothLeScanner
        if (scanner == null) {
            _statusMessage.value = "无法获取 BLE 扫描器"
            return
        }
        _scannedDevices.value = emptyList()
        _statusMessage.value = null
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        scanner.startScan(null, settings, scanCallback)
        _isScanning.value = true
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        if (!_isScanning.value) return
        try {
            bluetoothAdapter?.bluetoothLeScanner?.stopScan(scanCallback)
        } catch (_: Exception) {
        } finally {
            _isScanning.value = false
        }
    }

    @SuppressLint("MissingPermission")
    fun connectBleDevice(address: String, name: String, modelTag: String = "BLE") {
        stopScan()
        disconnect()
        val adapter = bluetoothAdapter ?: run {
            _statusMessage.value = "蓝牙不可用"
            return
        }
        val device: BluetoothDevice = try {
            adapter.getRemoteDevice(address)
        } catch (e: IllegalArgumentException) {
            _statusMessage.value = "无效的蓝牙 MAC 地址: $address"
            return
        }

        _activeConnection.value = ActiveDeviceConnection(
            address = address,
            name = name,
            modelTag = modelTag,
            isBle = true,
            status = ConnectionStatus.CONNECTING
        )

        activeGatt = device.connectGatt(
            context,
            false,
            object : BluetoothGattCallback() {
                override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                    when (newState) {
                        BluetoothProfile.STATE_CONNECTED -> {
                            _activeConnection.value = ActiveDeviceConnection(
                                address = address,
                                name = name,
                                modelTag = modelTag,
                                isBle = true,
                                status = ConnectionStatus.CONNECTED
                            )
                            _statusMessage.value = "已连接 $name"
                            gatt.discoverServices()
                        }
                        BluetoothProfile.STATE_DISCONNECTED -> {
                            gatt.close()
                            if (activeGatt == gatt) activeGatt = null
                            _activeConnection.value = null
                            _statusMessage.value = "设备已断开连接"
                        }
                    }
                }
            },
            BluetoothDevice.TRANSPORT_LE
        )
    }

    fun attachNetworkDevice(address: String, name: String, modelTag: String) {
        disconnect()
        _activeConnection.value = ActiveDeviceConnection(
            address = address,
            name = name,
            modelTag = modelTag,
            isBle = false,
            status = ConnectionStatus.CONNECTED
        )
        _statusMessage.value = "已绑定端点 $name ($address)"
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        try {
            activeGatt?.disconnect()
            activeGatt?.close()
        } catch (_: Exception) {
        } finally {
            activeGatt = null
            _activeConnection.value = null
        }
    }

    fun clearMessage() {
        _statusMessage.value = null
    }
}
