package com.kinetix.collect.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kinetix.collect.data.local.CollectionRecordEntity
import com.kinetix.collect.data.local.DataMode
import com.kinetix.collect.data.local.TaskEntity
import com.kinetix.collect.data.local.TaskStatus
import com.kinetix.collect.hardware.ActiveDeviceConnection
import com.kinetix.collect.ui.components.EmptyStatePanel
import com.kinetix.collect.ui.components.SwissCard
import com.kinetix.collect.ui.components.TaskProgressCard
import com.kinetix.collect.ui.theme.HairlineBorder
import com.kinetix.collect.ui.theme.InkMuted
import com.kinetix.collect.ui.theme.InkPrimary
import com.kinetix.collect.ui.theme.InkSecondary
import com.kinetix.collect.ui.theme.MonoMetricStyle
import com.kinetix.collect.ui.theme.SignalBlue
import com.kinetix.collect.ui.theme.SignalEmerald
import com.kinetix.collect.ui.theme.SignalOrange
import com.kinetix.collect.ui.theme.SurfaceSubtle
import com.kinetix.collect.ui.theme.SurfaceWhite
import com.kinetix.collect.viewmodel.TodayMetrics
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    todayMetrics: TodayMetrics,
    selectedMode: DataMode,
    claimedTasks: List<TaskEntity>,
    allRecords: List<CollectionRecordEntity>,
    activeConnection: ActiveDeviceConnection?,
    onSelectMode: (DataMode) -> Unit,
    onOpenTaskSession: (TaskEntity) -> Unit,
    onCreateTaskClick: () -> Unit,
    onJumpToDeviceTab: () -> Unit
) {
    var statusFilter by remember { mutableStateOf<TaskStatus?>(null) }
    var showHistoryDialog by remember { mutableStateOf(false) }

    val filteredTasks = remember(claimedTasks, statusFilter) {
        if (statusFilter == null) claimedTasks
        else claimedTasks.filter { it.status == statusFilter }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header with live hardware status dot
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "概览",
                        style = MaterialTheme.typography.headlineMedium,
                        color = InkPrimary
                    )
                    Text(
                        text = SimpleDateFormat("yyyy年MM月dd日 EEEE", Locale.CHINA).format(Date()),
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }

                // Live hardware status pill
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(SurfaceWhite)
                        .border(1.dp, HairlineBorder, RoundedCornerShape(20.dp))
                        .clickable { onJumpToDeviceTab() }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (activeConnection != null) SignalEmerald else InkMuted)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = activeConnection?.name ?: "未连设备",
                        style = MaterialTheme.typography.labelMedium,
                        color = InkPrimary
                    )
                }
            }
        }

        // Original Industrial Telemetry Panel (Dark Obsidian Precision Card)
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(InkPrimary)
                    .padding(20.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Segmented mode toggle
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF1E222B))
                                .padding(3.dp)
                        ) {
                            listOf(
                                DataMode.FORMAL to "今日正式",
                                DataMode.TEST to "测试数据"
                            ).forEach { (mode, label) ->
                                val active = selectedMode == mode
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (active) SurfaceWhite else Color.Transparent)
                                        .clickable { onSelectMode(mode) }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (active) InkPrimary else Color(0xFF9CA3AF)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showHistoryDialog = true }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = Color(0xFF9CA3AF),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "记录",
                                fontSize = 12.sp,
                                color = Color(0xFFD1D5DB)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = "${todayMetrics.durationMinutes}",
                                    style = MonoMetricStyle,
                                    color = SurfaceWhite
                                )
                                Text(
                                    text = " 分 ${todayMetrics.durationRemainderSeconds} 秒",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF9CA3AF),
                                    modifier = Modifier.padding(bottom = 5.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "今日有效采集时长",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF9CA3AF)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(46.dp)
                                .background(Color(0xFF282D38))
                        )

                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = "${todayMetrics.episodeCount}",
                                    style = MonoMetricStyle,
                                    color = if (selectedMode == DataMode.FORMAL) SignalOrange else SignalBlue
                                )
                                Text(
                                    text = " 条",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF9CA3AF),
                                    modifier = Modifier.padding(bottom = 5.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "今日入库条数",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF9CA3AF)
                            )
                        }
                    }
                }
            }
        }

        // Section title & quick add
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "我的任务 (${claimedTasks.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(SurfaceWhite)
                        .border(1.dp, HairlineBorder, RoundedCornerShape(10.dp))
                        .clickable { onCreateTaskClick() }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = InkPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "新建",
                        style = MaterialTheme.typography.labelMedium,
                        color = InkPrimary
                    )
                }
            }
        }

        // Filter chips
        item {
            val filters = listOf(
                null to "全部",
                TaskStatus.COLLECTING to "采集中",
                TaskStatus.PENDING to "待开始",
                TaskStatus.COMPLETED to "已完成"
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filters) { (status, label) ->
                    val selected = statusFilter == status
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) InkPrimary else SurfaceWhite)
                            .border(
                                1.dp,
                                if (selected) InkPrimary else HairlineBorder,
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { statusFilter = status }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) SurfaceWhite else InkSecondary
                        )
                    }
                }
            }
        }

        // Real tasks or clean empty state
        if (filteredTasks.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.Inbox,
                    title = if (claimedTasks.isEmpty()) "暂无已领取的采集任务" else "当前筛选下暂无任务",
                    subtitle = if (claimedTasks.isEmpty()) {
                        "可点击下方新建个人采集任务，或前往「任务」页导入 JSON 任务清单。"
                    } else {
                        "切换上方状态标签查看其他任务。"
                    },
                    actionLabel = if (claimedTasks.isEmpty()) "新建采集任务" else null,
                    onAction = if (claimedTasks.isEmpty()) onCreateTaskClick else null
                )
            }
        } else {
            items(filteredTasks, key = { it.id }) { task ->
                TaskProgressCard(
                    task = task,
                    onClick = { onOpenTaskSession(task) }
                )
            }
        }
    }

    if (showHistoryDialog) {
        val fmt = remember { SimpleDateFormat("MM/dd HH:mm:ss", Locale.getDefault()) }
        AlertDialog(
            onDismissRequest = { showHistoryDialog = false },
            containerColor = SurfaceWhite,
            title = { Text("本地采集历史 (${allRecords.size})", style = MaterialTheme.typography.titleMedium) },
            text = {
                if (allRecords.isEmpty()) {
                    Text(
                        text = "尚未产生任何采集记录。点击任意任务即可开启实时计时采集。",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.height(300.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(allRecords, key = { it.id }) { rec ->
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = rec.taskTitleSnapshot,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = InkPrimary
                                )
                                Text(
                                    text = "${if (rec.mode == DataMode.FORMAL) "正式" else "测试"} · ${rec.durationSeconds}秒 · ${rec.deviceName} · ${fmt.format(Date(rec.timestampMillis))}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                HorizontalDivider(color = HairlineBorder)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHistoryDialog = false }) {
                    Text("关闭", color = InkPrimary)
                }
            }
        )
    }
}
