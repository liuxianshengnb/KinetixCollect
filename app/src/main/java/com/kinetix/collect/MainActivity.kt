package com.kinetix.collect

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kinetix.collect.data.local.TaskEntity
import com.kinetix.collect.ui.components.CreateTaskDialog
import com.kinetix.collect.ui.components.GlassNavItem
import com.kinetix.collect.ui.components.LiquidGlassBottomBar
import com.kinetix.collect.ui.screens.CollectionSessionSheet
import com.kinetix.collect.ui.screens.DeviceScreen
import com.kinetix.collect.ui.screens.HomeScreen
import com.kinetix.collect.ui.screens.ProfileScreen
import com.kinetix.collect.ui.screens.TaskHubScreen
import com.kinetix.collect.ui.theme.CanvasAlabaster
import com.kinetix.collect.ui.theme.KinetixCollectTheme
import com.kinetix.collect.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestHighestRefreshRate()

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )

        val app = application as KinetixApplication
        setContent {
            KinetixCollectTheme {
                val vm: MainViewModel = viewModel(
                    factory = MainViewModel.Factory(
                        repository = app.repository,
                        operatorPreferences = app.operatorPreferences,
                        bleDeviceManager = app.bleDeviceManager
                    )
                )
                KinetixRootApp(vm)
            }
        }
    }

    private fun requestHighestRefreshRate() {
        runCatching {
            val currentDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            } ?: return

            val currentMode = currentDisplay.mode
            val bestMode = currentDisplay.supportedModes
                .filter {
                    it.physicalWidth == currentMode.physicalWidth &&
                        it.physicalHeight == currentMode.physicalHeight
                }
                .maxByOrNull { it.refreshRate }

            if (bestMode != null) {
                window.attributes = window.attributes.apply {
                    preferredDisplayModeId = bestMode.modeId
                }
            }
        }
    }
}

@Composable
private fun TabLayer(
    visible: Boolean,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(if (visible) 2f else 0f)
            .background(CanvasAlabaster)
            .graphicsLayer {
                alpha = if (visible) 1f else 0f
            }
    ) {
        content()
    }
}

@Composable
private fun KinetixRootApp(viewModel: MainViewModel) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val backdropLayer = rememberGraphicsLayer()

    val navItems = remember {
        listOf(
            GlassNavItem("home", "概览", Icons.Rounded.Dashboard),
            GlassNavItem("device", "设备", Icons.Rounded.Memory),
            GlassNavItem("hub", "任务", Icons.Rounded.Explore),
            GlassNavItem("profile", "我的", Icons.Rounded.Person)
        )
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showCreateTaskDialog by remember { mutableStateOf(false) }
    var activeSessionTask by remember { mutableStateOf<TaskEntity?>(null) }

    val todayMetrics by viewModel.todayMetrics.collectAsStateWithLifecycle()
    val selectedMode by viewModel.selectedDataMode.collectAsStateWithLifecycle()
    val claimedTasks by viewModel.claimedTasks.collectAsStateWithLifecycle()
    val allTasks by viewModel.allTasks.collectAsStateWithLifecycle()
    val allRecords by viewModel.allRecords.collectAsStateWithLifecycle()
    val savedDevices by viewModel.savedDevices.collectAsStateWithLifecycle()
    val operatorProfile by viewModel.operatorProfile.collectAsStateWithLifecycle()
    val isScanning by viewModel.isBleScanning.collectAsStateWithLifecycle()
    val scannedDevices by viewModel.scannedBleDevices.collectAsStateWithLifecycle()
    val activeConnection by viewModel.activeConnection.collectAsStateWithLifecycle()
    val uiToast by viewModel.uiToast.collectAsStateWithLifecycle()
    val hardwareMessage by viewModel.hardwareMessage.collectAsStateWithLifecycle()

    LaunchedEffect(uiToast, hardwareMessage) {
        val msg = uiToast ?: hardwareMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeToast()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasAlabaster)
    ) {
        // 将主页面内容实时录制进 GPU backdropLayer，供底部液态玻璃实时折射滚动卡片与文字
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    if (size.width > 0f && size.height > 0f) {
                        backdropLayer.record {
                            this@drawWithContent.drawContent()
                        }
                        drawLayer(backdropLayer)
                    } else {
                        drawContent()
                    }
                }
        ) {
            TabLayer(visible = selectedTab == 0) {
                HomeScreen(
                    todayMetrics = todayMetrics,
                    selectedMode = selectedMode,
                    claimedTasks = claimedTasks,
                    allRecords = allRecords,
                    activeConnection = activeConnection,
                    onSelectMode = viewModel::setDataMode,
                    onOpenTaskSession = { activeSessionTask = it },
                    onCreateTaskClick = { showCreateTaskDialog = true },
                    onJumpToDeviceTab = { selectedTab = 1 }
                )
            }

            TabLayer(visible = selectedTab == 1) {
                DeviceScreen(
                    isScanning = isScanning,
                    scannedDevices = scannedDevices,
                    savedDevices = savedDevices,
                    activeConnection = activeConnection,
                    onStartBleScan = { viewModel.bleDeviceManager.startScan() },
                    onStopBleScan = { viewModel.bleDeviceManager.stopScan() },
                    onConnectBleDevice = { viewModel.connectAndSaveBleDevice(it) },
                    onAddManualDevice = viewModel::addManualNetworkDevice,
                    onReconnectSaved = viewModel::reconnectSavedDevice,
                    onRemoveSaved = viewModel::removeSavedDevice,
                    onDisconnect = { viewModel.bleDeviceManager.disconnect() }
                )
            }

            TabLayer(visible = selectedTab == 2) {
                TaskHubScreen(
                    allTasks = allTasks,
                    onCreateTaskClick = { showCreateTaskDialog = true },
                    onToggleClaim = viewModel::toggleClaimTask,
                    onDeleteTask = viewModel::deleteTask,
                    onImportJsonUri = { uri -> viewModel.importTasksFromUri(context, uri) }
                )
            }

            TabLayer(visible = selectedTab == 3) {
                ProfileScreen(
                    profile = operatorProfile,
                    taskCount = allTasks.size,
                    recordCount = allRecords.size,
                    deviceCount = savedDevices.size,
                    onSaveProfile = viewModel::saveOperatorProfile,
                    onExportLogs = { viewModel.exportLogs(context) },
                    onSignOut = viewModel::signOutOperator,
                    onWipeAllData = viewModel::wipeAllLocalData
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .zIndex(9f)
                .padding(bottom = 96.dp, start = 16.dp, end = 16.dp)
        )

        LiquidGlassBottomBar(
            items = navItems,
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it },
            backdropLayer = backdropLayer,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .zIndex(10f)
        )
    }

    if (showCreateTaskDialog) {
        CreateTaskDialog(
            onDismiss = { showCreateTaskDialog = false },
            onConfirm = { title, category, hardware, target, stars, source, claim, notes ->
                viewModel.createTask(
                    title = title,
                    category = category,
                    hardwareModel = hardware,
                    targetCount = target,
                    difficultyStars = stars,
                    deadlineMillis = null,
                    source = source,
                    isClaimed = claim,
                    notes = notes
                )
                showCreateTaskDialog = false
            }
        )
    }

    activeSessionTask?.let { task ->
        val liveTask = allTasks.firstOrNull { it.id == task.id } ?: task
        CollectionSessionSheet(
            task = liveTask,
            activeConnection = activeConnection,
            initialMode = selectedMode,
            onDismiss = { activeSessionTask = null },
            onSaveEpisode = { durationSeconds, mode ->
                viewModel.recordEpisode(liveTask, durationSeconds, mode)
            }
        )
    }
}
