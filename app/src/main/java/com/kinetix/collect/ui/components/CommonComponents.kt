package com.kinetix.collect.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kinetix.collect.data.local.TaskEntity
import com.kinetix.collect.data.local.TaskSource
import com.kinetix.collect.data.local.TaskStatus
import com.kinetix.collect.ui.theme.HairlineBorder
import com.kinetix.collect.ui.theme.InkMuted
import com.kinetix.collect.ui.theme.InkPrimary
import com.kinetix.collect.ui.theme.InkSecondary
import com.kinetix.collect.ui.theme.SignalAmber
import com.kinetix.collect.ui.theme.SignalBlue
import com.kinetix.collect.ui.theme.SignalBlueSoft
import com.kinetix.collect.ui.theme.SignalEmerald
import com.kinetix.collect.ui.theme.SignalEmeraldSoft
import com.kinetix.collect.ui.theme.SignalOrange
import com.kinetix.collect.ui.theme.SignalOrangeSoft
import com.kinetix.collect.ui.theme.SurfaceSubtle
import com.kinetix.collect.ui.theme.SurfaceWhite
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SwissCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(18.dp),
        color = SurfaceWhite,
        border = BorderStroke(1.dp, HairlineBorder)
    ) {
        content()
    }
}

@Composable
fun EmptyStatePanel(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    SwissCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(SurfaceSubtle),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = InkSecondary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = InkPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = InkPrimary,
                        contentColor = SurfaceWhite
                    )
                ) {
                    Text(text = actionLabel, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
fun StatusPill(status: TaskStatus) {
    val (label, bg, fg) = when (status) {
        TaskStatus.PENDING -> Triple("待开始", SurfaceSubtle, InkSecondary)
        TaskStatus.COLLECTING -> Triple("采集中", SignalOrangeSoft, SignalOrange)
        TaskStatus.COMPLETED -> Triple("已完成", SignalEmeraldSoft, SignalEmerald)
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun MetaTag(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(SurfaceSubtle)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = InkSecondary
        )
    }
}

@Composable
fun DifficultyStars(count: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        for (i in 1..5) {
            Icon(
                imageVector = if (i <= count) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                contentDescription = null,
                tint = if (i <= count) SignalAmber else InkMuted.copy(alpha = 0.45f),
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
fun TaskProgressCard(
    task: TaskEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = (task.collectedCount.toFloat() / task.targetCount.coerceAtLeast(1)).coerceIn(0f, 1f)
    val barColor = when (task.status) {
        TaskStatus.COMPLETED -> SignalEmerald
        TaskStatus.COLLECTING -> SignalOrange
        TaskStatus.PENDING -> SignalBlue
    }
    val deadlineText = task.deadlineMillis?.let {
        "截止 " + SimpleDateFormat("yyyy/MM/dd", Locale.getDefault()).format(Date(it))
    } ?: "无截止时间"

    SwissCard(modifier = modifier, onClick = onClick) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp)
                )
                StatusPill(status = task.status)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DifficultyStars(count = task.difficultyStars)
                Text("·", color = InkMuted)
                Text(
                    text = deadlineText,
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
                Text("·", color = InkMuted)
                Text(
                    text = task.hardwareModel,
                    style = MaterialTheme.typography.labelSmall,
                    color = SignalBlue,
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(SignalBlueSoft)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "已采集 ${task.collectedCount} / ${task.targetCount} 条",
                    style = MaterialTheme.typography.labelMedium,
                    color = InkPrimary
                )
                Text(
                    text = "${(progress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = InkSecondary
                )
            }

            Spacer(modifier = Modifier.height(7.dp))

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = barColor,
                trackColor = SurfaceSubtle,
                strokeCap = StrokeCap.Round
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateTaskDialog(
    onDismiss: () -> Unit,
    onConfirm: (
        title: String,
        category: String,
        hardwareModel: String,
        targetCount: Int,
        difficultyStars: Int,
        source: TaskSource,
        claimImmediately: Boolean,
        notes: String
    ) -> Unit
) {
    val categories = listOf("工业装配", "实验室", "餐饮服务", "商超零售", "家庭场景", "办公场景")
    var title by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(categories.first()) }
    var hardwareModel by remember { mutableStateOf("") }
    var targetCountText by remember { mutableStateOf("50") }
    var difficulty by remember { mutableIntStateOf(3) }
    var source by remember { mutableStateOf(TaskSource.PERSONAL) }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceWhite,
        title = {
            Text(
                text = "新建数据采集任务",
                style = MaterialTheme.typography.titleMedium,
                color = InkPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("任务名称 *") },
                    placeholder = { Text("例如：装配区_主板安装操作采集") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = hardwareModel,
                    onValueChange = { hardwareModel = it },
                    label = { Text("适配硬件型号") },
                    placeholder = { Text("例如：ZERO G0 / 夹爪 V2") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = targetCountText,
                    onValueChange = { targetCountText = it.filter(Char::isDigit) },
                    label = { Text("目标采集条数") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("场景分类", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat, fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = InkPrimary,
                                selectedLabelColor = SurfaceWhite
                            )
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("任务难度", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                    Row {
                        for (star in 1..5) {
                            Icon(
                                imageVector = if (star <= difficulty) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                contentDescription = "$star 星",
                                tint = if (star <= difficulty) SignalAmber else InkMuted,
                                modifier = Modifier
                                    .size(26.dp)
                                    .clickable { difficulty = star }
                                    .padding(2.dp)
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        TaskSource.PERSONAL to "个人创建",
                        TaskSource.OFFICIAL to "标准任务",
                        TaskSource.TENANT to "团队任务"
                    ).forEach { (src, label) ->
                        val active = source == src
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) InkPrimary else SurfaceSubtle)
                                .clickable { source = src }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = label,
                                color = if (active) SurfaceWhite else InkSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("采集规范备注（可选）") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onConfirm(
                            title,
                            selectedCategory,
                            hardwareModel.ifBlank { "通用设备" },
                            targetCountText.toIntOrNull()?.coerceAtLeast(1) ?: 50,
                            difficulty,
                            source,
                            true,
                            notes
                        )
                    }
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = InkPrimary)
            ) {
                Text("创建并领取")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = InkSecondary)
            }
        }
    )
}
