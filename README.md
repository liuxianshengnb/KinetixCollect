# KinetixCollect — 硬件数据采集与任务管理 Android 应用源码

基于 **Kotlin + Jetpack Compose + Material 3 + Room + Preferences DataStore + Android BLE + AGSL RuntimeShader** 构建的完整 Android Studio 工程。

## 核心特点

1. **零假数据（100% 真实本地持久化）**
   - 应用首次安装后不预置任何硬编码 Demo 数据，所有页面均提供清晰的空状态引导。
   - **任务与采集记录**：使用 Room SQLite (`kinetix_collect.db`) 持久化，支持手动新建任务、通过系统文件选择器导入真实 JSON 任务清单、实时计时录制并按正式/测试模式统计今日时长与条数。
   - **设备连接**：集成真实 `BluetoothLeScanner` / `BluetoothGatt` BLE 蓝牙扫描与连接流程，同时支持手动添加局域网/IP 端点设备。
   - **操作员档案与日志导出**：基于 Preferences DataStore 保存操作员配置，并通过 `FileProvider` 将真实任务、采集记录与设备档案打包为时间戳 JSON 文件导出分享。

2. **原创瑞士工业网格视觉设计**
   - 冷灰白画布 (`#F3F4F6`) + 曜石黑 (`#0D0F12`) 主仪表盘 + 等宽数字 (`tnum`) 遥测读数，结构克制、对比度清晰。

3. **iOS Liquid Glass 晶体液态玻璃底部导航栏 (`LiquidGlassBottomBar.kt`)**
   - 支持点击与**长按/左右拖动**，120Hz 弹簧物理形变（速度耦合拉伸 + 触觉反馈）。
   - 按住或拖动时水滴透镜抬升至图标之上 (`zIndex` 高于图标层)，在 Android 13+ (API 33+) 上通过自定义 **AGSL `RuntimeShader`** 实现零高斯模糊的晶体桶形折射放大与边缘 RGB 色散，无乳白雾感、无重影；Android 10–12 自动降级为清晰的 Canvas 菲涅尔高光边缘与缩放放大。

## 编译与运行环境

- **Android Studio**: Ladybug (2024.2) 或更高版本
- **JDK**: 17
- **Android Gradle Plugin**: 8.7.2 / **Kotlin**: 2.0.21
- **minSdk**: 29 (Android 10) / **targetSdk**: 35 (Android 15)

### 打开方式
1. 解压压缩包后，在 Android Studio 中选择 **Open** 打开 `KinetixCollect` 根目录。
2. 等待 Gradle Sync 自动拉取依赖（需联网）。
3. 连接真机（推荐 Android 13+ 以完整体验 AGSL 液态玻璃折射着色器与真实 BLE 蓝牙扫描）并点击 **Run**。

## JSON 任务清单导入格式示例

在「任务」页面点击右上角上传图标，即可导入如下结构的 `.json` 文件：

```json
[
  {
    "title": "装配区_主板安装操作采集",
    "category": "工业装配",
    "hardwareModel": "ZERO G0",
    "targetCount": 50,
    "difficultyStars": 4,
    "source": "OFFICIAL",
    "isClaimed": false
  }
]
```
