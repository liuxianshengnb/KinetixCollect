package com.kinetix.collect.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kinetix.collect.BuildConfig
import com.kinetix.collect.data.local.OperatorProfile
import com.kinetix.collect.ui.components.SwissCard
import com.kinetix.collect.ui.theme.HairlineBorder
import com.kinetix.collect.ui.theme.InkMuted
import com.kinetix.collect.ui.theme.InkPrimary
import com.kinetix.collect.ui.theme.InkSecondary
import com.kinetix.collect.ui.theme.SignalRed
import com.kinetix.collect.ui.theme.SurfaceSubtle
import com.kinetix.collect.ui.theme.SurfaceWhite

@Composable
fun ProfileScreen(
    profile: OperatorProfile,
    taskCount: Int,
    recordCount: Int,
    deviceCount: Int,
    onSaveProfile: (name: String, operatorId: String, endpointUrl: String) -> Unit,
    onExportLogs: () -> Unit,
    onSignOut: () -> Unit,
    onWipeAllData: () -> Unit
) {
    var showEditDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showWipeConfirm by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "我的",
                style = MaterialTheme.typography.headlineMedium,
                color = InkPrimary
            )
        }

        // Operator Identity Card
        item {
            SwissCard(onClick = { showEditDialog = true }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(InkPrimary),
                        contentAlignment = Alignment.Center
                    ) {
                        if (profile.isConfigured) {
                            Text(
                                text = profile.displayName.first().uppercase(),
                                style = MaterialTheme.typography.headlineMedium,
                                color = SurfaceWhite
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.PersonOutline,
                                contentDescription = null,
                                tint = SurfaceWhite,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (profile.isConfigured) profile.displayName else "未配置操作员",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = if (profile.operatorId.isNotBlank()) {
                                "ID: ${profile.operatorId}"
                            } else {
                                "点击设置操作员名称与同步端点"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                    }

                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "编辑",
                        tint = InkMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Real Local DB Stats Strip
        item {
            SwissCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    StatCell(label = "本地任务", value = "$taskCount")
                    StatCell(label = "采集记录", value = "$recordCount")
                    StatCell(label = "已存设备", value = "$deviceCount")
                }
            }
        }

        // Functional Actions
        item {
            SwissCard {
                Column {
                    ProfileActionRow(
                        icon = Icons.Rounded.Description,
                        title = "导出采集日志 (JSON)",
                        subtitle = "打包本地任务、采集记录与设备档案并分享",
                        onClick = onExportLogs
                    )
                    HorizontalDivider(color = HairlineBorder, modifier = Modifier.padding(horizontal = 16.dp))
                    ProfileActionRow(
                        icon = Icons.Rounded.Info,
                        title = "关于与版本信息",
                        subtitle = "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                        onClick = { showAboutDialog = true }
                    )
                }
            }
        }

        // Session / Wipe buttons
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("清除当前操作员会话", color = InkPrimary, fontWeight = FontWeight.Medium)
                }

                OutlinedButton(
                    onClick = { showWipeConfirm = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("清空全部本地数据库", color = SignalRed, fontWeight = FontWeight.Medium)
                }
            }
        }
    }

    if (showEditDialog) {
        var name by remember { mutableStateOf(profile.displayName) }
        var opId by remember { mutableStateOf(profile.operatorId) }
        var endpoint by remember { mutableStateOf(profile.endpointUrl) }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            containerColor = SurfaceWhite,
            title = { Text("配置操作员档案", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("操作员名称 *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = opId,
                        onValueChange = { opId = it },
                        label = { Text("操作员 ID（留空自动生成）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = endpoint,
                        onValueChange = { endpoint = it },
                        label = { Text("数据同步服务地址（可选）") },
                        placeholder = { Text("https://api.example.com") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveProfile(name, opId, endpoint)
                        showEditDialog = false
                    },
                    enabled = name.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = InkPrimary)
                ) {
                    Text("保存")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text("取消", color = InkSecondary)
                }
            }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            containerColor = SurfaceWhite,
            title = { Text("关于 KinetixCollect", style = MaterialTheme.typography.titleMedium) },
            text = {
                Text(
                    text = "版本：${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})\n" +
                        "架构：Kotlin + Jetpack Compose + Room + DataStore + Android BLE\n" +
                        "特性：零假数据本地持久化、真实蓝牙扫描与端点管理、AGSL 晶体液态玻璃底部导航栏。",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) {
                    Text("知道了", color = InkPrimary)
                }
            }
        )
    }

    if (showWipeConfirm) {
        AlertDialog(
            onDismissRequest = { showWipeConfirm = false },
            containerColor = SurfaceWhite,
            title = { Text("确认清空全部本地数据？", style = MaterialTheme.typography.titleMedium) },
            text = {
                Text(
                    text = "此操作将永久删除本地所有任务、采集记录、已存设备与操作员配置，建议先导出 JSON 日志备份。",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onWipeAllData()
                        showWipeConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SignalRed)
                ) {
                    Text("确认清空")
                }
            },
            dismissButton = {
                TextButton(onClick = { showWipeConfirm = false }) {
                    Text("取消", color = InkSecondary)
                }
            }
        )
    }
}

@Composable
private fun StatCell(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = InkPrimary
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = InkSecondary
        )
    }
}

@Composable
private fun ProfileActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(SurfaceSubtle),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = InkPrimary, modifier = Modifier.size(18.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = InkPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = InkMuted)
    }
}
