package com.kinetix.collect.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Workspaces
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kinetix.collect.data.local.TaskEntity
import com.kinetix.collect.data.local.TaskSource
import com.kinetix.collect.ui.components.DifficultyStars
import com.kinetix.collect.ui.components.EmptyStatePanel
import com.kinetix.collect.ui.components.MetaTag
import com.kinetix.collect.ui.components.SwissCard
import com.kinetix.collect.ui.theme.HairlineBorder
import com.kinetix.collect.ui.theme.InkMuted
import com.kinetix.collect.ui.theme.InkPrimary
import com.kinetix.collect.ui.theme.InkSecondary
import com.kinetix.collect.ui.theme.SignalEmerald
import com.kinetix.collect.ui.theme.SignalEmeraldSoft
import com.kinetix.collect.ui.theme.SurfaceSubtle
import com.kinetix.collect.ui.theme.SurfaceWhite

@Composable
fun TaskHubScreen(
    allTasks: List<TaskEntity>,
    onCreateTaskClick: () -> Unit,
    onToggleClaim: (TaskEntity) -> Unit,
    onDeleteTask: (TaskEntity) -> Unit,
    onImportJsonUri: (android.net.Uri) -> Unit
) {
    var selectedSource by remember { mutableStateOf<TaskSource?>(null) }
    var selectedCategory by remember { mutableStateOf("全部") }
    var searchQuery by remember { mutableStateOf("") }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportJsonUri(uri)
    }

    val categories = remember(allTasks) {
        val dynamic = allTasks.map { it.category }.distinct()
        listOf("全部") + (listOf("工业装配", "实验室", "餐饮服务", "商超零售", "家庭场景", "办公场景") + dynamic).distinct()
    }

    val filtered = remember(allTasks, selectedSource, selectedCategory, searchQuery) {
        allTasks.filter { task ->
            val matchSource = selectedSource == null || task.source == selectedSource
            val matchCat = selectedCategory == "全部" || task.category == selectedCategory
            val q = searchQuery.trim()
            val matchSearch = q.isEmpty() ||
                task.title.contains(q, ignoreCase = true) ||
                task.hardwareModel.contains(q, ignoreCase = true) ||
                task.category.contains(q, ignoreCase = true)
            matchSource && matchCat && matchSearch
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header + JSON import + New Task button
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "任务广场",
                    style = MaterialTheme.typography.headlineMedium,
                    color = InkPrimary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(SurfaceWhite)
                            .border(1.dp, HairlineBorder, CircleShape)
                            .clickable { importLauncher.launch(arrayOf("application/json", "text/plain")) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FileUpload,
                            contentDescription = "导入 JSON 任务",
                            tint = InkPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(InkPrimary)
                            .clickable { onCreateTaskClick() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "新建任务",
                            tint = SurfaceWhite,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        // Source Tabs
        item {
            val sourceTabs = listOf(
                null to "全部来源",
                TaskSource.OFFICIAL to "标准任务",
                TaskSource.PERSONAL to "个人创建",
                TaskSource.TENANT to "团队任务"
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                items(sourceTabs) { (src, label) ->
                    val active = selectedSource == src
                    Column(
                        modifier = Modifier.clickable { selectedSource = src },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (active) InkPrimary else InkMuted,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(5.dp))
                        Box(
                            modifier = Modifier
                                .width(24.dp)
                                .height(2.5.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(if (active) InkPrimary else androidx.compose.ui.graphics.Color.Transparent)
                        )
                    }
                }
            }
        }

        // Search input
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("搜索任务名称、硬件型号或分类", fontSize = 13.sp) },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = InkMuted)
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = SurfaceWhite,
                    unfocusedContainerColor = SurfaceWhite,
                    unfocusedBorderColor = HairlineBorder,
                    focusedBorderColor = InkPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Category filter chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categories) { cat ->
                    val active = selectedCategory == cat
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) InkPrimary else SurfaceWhite)
                            .border(1.dp, if (active) InkPrimary else HairlineBorder, RoundedCornerShape(12.dp))
                            .clickable { selectedCategory = cat }
                            .padding(horizontal = 13.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = cat,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) SurfaceWhite else InkSecondary
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.Workspaces,
                    title = "任务广场暂无数据",
                    subtitle = "本应用不预置任何假数据。点击右上角「+」创建真实任务，或点击上传图标导入 JSON 任务清单。",
                    actionLabel = "创建第一条任务",
                    onAction = onCreateTaskClick
                )
            }
        } else {
            items(filtered, key = { it.id }) { task ->
                SwissCard {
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
                                    .padding(end = 10.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (task.isClaimed) SurfaceSubtle else SignalEmeraldSoft)
                                    .clickable { onToggleClaim(task) }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = if (task.isClaimed) "已领取" else "领取",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (task.isClaimed) InkSecondary else SignalEmerald
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            MetaTag(task.category)
                            MetaTag(task.hardwareModel)
                            MetaTag("${task.targetCount}条")
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DifficultyStars(count = task.difficultyStars)
                            IconButton(
                                onClick = { onDeleteTask(task) },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "删除任务",
                                    tint = InkMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
