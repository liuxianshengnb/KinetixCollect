package com.kinetix.collect.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import com.kinetix.collect.data.local.DataMode
import com.kinetix.collect.data.local.TaskEntity
import com.kinetix.collect.hardware.ActiveDeviceConnection
import com.kinetix.collect.ui.theme.HairlineBorder
import com.kinetix.collect.ui.theme.InkPrimary
import com.kinetix.collect.ui.theme.InkSecondary
import com.kinetix.collect.ui.theme.MonoMetricStyle
import com.kinetix.collect.ui.theme.SignalBlue
import com.kinetix.collect.ui.theme.SignalBlueSoft
import com.kinetix.collect.ui.theme.SignalOrange
import com.kinetix.collect.ui.theme.SurfaceSubtle
import com.kinetix.collect.ui.theme.SurfaceWhite
import kotlinx.coroutines.delay
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollectionSessionSheet(
    task: TaskEntity,
    activeConnection: ActiveDeviceConnection?,
    initialMode: DataMode,
    onDismiss: () -> Unit,
    onSaveEpisode: (durationSeconds: Long, mode: DataMode) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var isRecording by remember { mutableStateOf(false) }
    var elapsedMillis by remember { mutableLongStateOf(0L) }
    var mode by remember { mutableStateOf(initialMode) }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            val start = System.currentTimeMillis() - elapsedMillis
            while (isRecording) {
                elapsedMillis = System.currentTimeMillis() - start
                delay(50L)
            }
        }
    }

    val totalSeconds = elapsedMillis / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    val tenths = (elapsedMillis % 1000L) / 100L
    val formattedTime = String.format(Locale.US, "%02d:%02d.%d", minutes, seconds, tenths)

    ModalBottomSheet(
        onDismissRequest = {
            if (!isRecording) onDismiss()
        },
        sheetState = sheetState,
        containerColor = SurfaceWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
        ) {
            Text(
                text = "实时采集会话",
                style = MaterialTheme.typography.labelMedium,
                color = InkSecondary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = task.title,
                style = MaterialTheme.typography.titleMedium,
                color = InkPrimary
            )
            Spacer(modifier = Modifier.height(12.dp))

            // Hardware link status banner
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (activeConnection != null) SignalBlueSoft else SurfaceSubtle)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Sensors,
                    contentDescription = null,
                    tint = if (activeConnection != null) SignalBlue else InkSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (activeConnection != null) {
                        "已接入硬件：${activeConnection.name} (${activeConnection.address})"
                    } else {
                        "未连接外部硬件（将记录为本机传感器采集）"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (activeConnection != null) SignalBlue else InkSecondary
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Formal vs Test mode switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceSubtle)
                    .padding(4.dp)
            ) {
                listOf(DataMode.FORMAL to "正式数据", DataMode.TEST to "测试数据").forEach { (m, label) ->
                    val selected = mode == m
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (selected) SurfaceWhite else Color.Transparent)
                            .clickable(enabled = !isRecording) { mode = m }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) InkPrimary else InkSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Timer readout
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.dp, HairlineBorder, RoundedCornerShape(20.dp))
                    .padding(vertical = 28.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = formattedTime,
                        style = MonoMetricStyle.copy(fontSize = 42.sp, lineHeight = 48.sp),
                        color = if (isRecording) SignalOrange else InkPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "当前任务进度：${task.collectedCount} / ${task.targetCount} 条",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = { isRecording = !isRecording },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRecording) InkPrimary else SignalOrange,
                        contentColor = SurfaceWhite
                    )
                ) {
                    Icon(
                        imageVector = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.FiberManualRecord,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isRecording) "停止计时" else "开始采集",
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Button(
                    onClick = {
                        isRecording = false
                        val sec = totalSeconds.coerceAtLeast(1L)
                        onSaveEpisode(sec, mode)
                        elapsedMillis = 0L
                        onDismiss()
                    },
                    enabled = !isRecording && elapsedMillis > 0L,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = InkPrimary,
                        contentColor = SurfaceWhite
                    )
                ) {
                    Text("保存本条记录", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
