package com.kinetix.collect.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kinetix.collect.data.local.DeviceProtocol
import com.kinetix.collect.data.local.SavedDeviceEntity
import com.kinetix.collect.hardware.ActiveDeviceConnection
import com.kinetix.collect.hardware.ConnectionStatus
import com.kinetix.collect.hardware.ScannedBleDevice
import com.kinetix.collect.ui.components.MetaTag
import com.kinetix.collect.ui.components.SwissCard
import com.kinetix.collect.ui.theme.HairlineBorder
import com.kinetix.collect.ui.theme.InkMuted
import com.kinetix.collect.ui.theme.InkPrimary
import com.kinetix.collect.ui.theme.InkSecondary
import com.kinetix.collect.ui.theme.SignalBlue
import com.kinetix.collect.ui.theme.SignalBlueSoft
import com.kinetix.collect.ui.theme.SignalEmerald
import com.kinetix.collect.ui.theme.SignalEmeraldSoft
import com.kinetix.collect.ui.theme.SignalOrange
import com.kinetix.collect.ui.theme.SignalRed
import com.kinetix.collect.ui.theme.SurfaceSubtle
import com.kinetix.collect.ui.theme.SurfaceWhite

@Composable
fun DeviceScreen(
    isScanning: Boolean,
    scannedDevices: List<ScannedBleDevice>,
    savedDevices: List<SavedDeviceEntity>,
    activeConnection: ActiveDeviceConnection?,
    onStartBleScan: () -> Unit,
    onStopBleScan: () -> Unit,
    onConnectBleDevice: (ScannedBleDevice) -> Unit,
    onAddManualDevice: (name: String, address: String, modelTag: String) -> Unit,
    onReconnectSaved: (SavedDeviceEntity) -> Unit,
    onRemoveSaved: (SavedDeviceEntity) -> Unit,
    onDisconnect: () -> Unit
) {
    var showManualDialog by remember { mutableStateOf(false) }

    val requiredPermissions = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT
            )
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) {
            onStartBleScan()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column {
                Text(
                    text = "设备",
                    style = MaterialTheme.typography.headlineMedium,
                    color = InkPrimary
                )
                Text(
                    text = "通过真实 BLE 蓝牙扫描或局域网端点绑定采集终端",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            }
        }

        // Active Hardware Telemetry Card / Empty Hero
        item {
            SwissCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    HardwareGripperGlyph(
                        isConnected = activeConnection?.status == ConnectionStatus.CONNECTED
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    if (activeConnection != null) {
                        val connected = activeConnection.status == ConnectionStatus.CONNECTED
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (connected) SignalEmeraldSoft else SignalBlueSoft)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (connected) "已连接" else "连接中...",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (connected) SignalEmerald else SignalBlue,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = activeConnection.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary
                        )
                        Text(
                            text = "${activeConnection.modelTag} · ${activeConnection.address}",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        OutlinedButton(
                            onClick = onDisconnect,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LinkOff,
                                contentDescription = null,
                                tint = SignalRed,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("断开连接", color = SignalRed)
                        }
                    } else {
                        Text(
                            text = "尚未连接采集设备",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "扫描附近真实蓝牙 BLE 硬件，或手动添加局域网/串口端点",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                if (isScanning) onStopBleScan()
                                else permissionLauncher.launch(requiredPermissions)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isScanning) SignalOrange else InkPrimary
                            )
                        ) {
                            if (isScanning) {
                                Icon(Icons.Rounded.Stop, null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("停止扫描")
                            } else {
                                Icon(Icons.Rounded.BluetoothSearching, null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("扫描蓝牙", maxLines = 1)
                            }
                        }

                        OutlinedButton(
                            onClick = { showManualDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.AddLink, null, tint = InkPrimary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("手动端点", color = InkPrimary, maxLines = 1)
                        }
                    }
                }
            }
        }

        // Live BLE Scan Results
        if (isScanning || scannedDevices.isNotEmpty()) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "附近蓝牙设备 (${scannedDevices.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = InkPrimary
                    )
                    if (isScanning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = SignalBlue
                        )
                    }
                }
            }

            items(scannedDevices, key = { it.address }) { ble ->
                SwissCard(onClick = { onConnectBleDevice(ble) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ble.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = InkPrimary
                            )
                            Text(
                                text = ble.address,
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary
                            )
                        }
                        MetaTag("${ble.rssi} dBm")
                    }
                }
            }
        }

        // Saved Hardware History
        if (savedDevices.isNotEmpty()) {
            item {
                Text(
                    text = "已保存设备 (${savedDevices.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = InkPrimary
                )
            }

            items(savedDevices, key = { it.address }) { saved ->
                val isCurrent = activeConnection?.address == saved.address
                SwissCard(onClick = { onReconnectSaved(saved) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(if (isCurrent) SignalEmeraldSoft else SurfaceSubtle),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (saved.protocol == DeviceProtocol.BLE) {
                                        Icons.Rounded.BluetoothSearching
                                    } else {
                                        Icons.Rounded.Router
                                    },
                                    contentDescription = null,
                                    tint = if (isCurrent) SignalEmerald else InkSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = saved.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = InkPrimary
                                )
                                Text(
                                    text = "${saved.modelTag} · ${saved.address}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary
                                )
                            }
                        }

                        IconButton(onClick = { onRemoveSaved(saved) }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "移除设备",
                                tint = InkMuted
                            )
                        }
                    }
                }
            }
        }
    }

    if (showManualDialog) {
        var name by remember { mutableStateOf("") }
        var address by remember { mutableStateOf("") }
        var model by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showManualDialog = false },
            containerColor = SurfaceWhite,
            title = { Text("添加自定义设备端点", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("设备名称 *") },
                        placeholder = { Text("例如：桌面夹爪 #1") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("IP:端口 或 硬件地址 *") },
                        placeholder = { Text("例如：192.168.1.50:8080") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = model,
                        onValueChange = { model = it },
                        label = { Text("硬件型号标签") },
                        placeholder = { Text("例如：ZERO G0 / G1") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddManualDevice(name, address, model)
                        showManualDialog = false
                    },
                    enabled = name.isNotBlank() && address.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = InkPrimary)
                ) {
                    Text("绑定并连接")
                }
            },
            dismissButton = {
                TextButton(onClick = { showManualDialog = false }) {
                    Text("取消", color = InkSecondary)
                }
            }
        )
    }
}

/**
 * Minimalist technical CAD schematic glyph for robotic gripper / sensor head.
 */
@Composable
private fun HardwareGripperGlyph(isConnected: Boolean) {
    val accent = if (isConnected) SignalEmerald else SignalBlue
    Box(
        modifier = Modifier
            .size(92.dp)
            .clip(CircleShape)
            .background(SurfaceSubtle)
            .border(1.dp, HairlineBorder, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(56.dp)) {
            val w = size.width
            val h = size.height
            val stroke = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)

            // Left & right gripper fingers
            drawLine(InkPrimary, Offset(w * 0.34f, h * 0.14f), Offset(w * 0.34f, h * 0.44f), stroke.width, StrokeCap.Round)
            drawLine(InkPrimary, Offset(w * 0.66f, h * 0.14f), Offset(w * 0.66f, h * 0.44f), stroke.width, StrokeCap.Round)
            // Gripper body
            drawRoundRect(
                color = InkPrimary,
                topLeft = Offset(w * 0.24f, h * 0.44f),
                size = Size(w * 0.52f, h * 0.34f),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                style = stroke
            )
            // Status core LED
            drawCircle(
                color = accent,
                radius = 4.5.dp.toPx(),
                center = Offset(w * 0.5f, h * 0.61f)
            )
            // Base mount
            drawLine(
                color = InkMuted,
                start = Offset(w * 0.16f, h * 0.88f),
                end = Offset(w * 0.84f, h * 0.88f),
                strokeWidth = 2.2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}
