package com.kinetix.collect.ui.components

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

data class GlassNavItem(
    val id: String,
    val label: String,
    val icon: ImageVector
)

private val IosActiveBlue = Color(0xFF007AFF)
private val IosInactiveInk = Color(0xFF1C1C1E).copy(alpha = 0.62f)

/**
 * AGSL 1: 外层悬浮玻璃胶囊的背景边缘折射着色器（Android 13+）
 * 让底栏背后的滚动页面文字/卡片透出并在胶囊边缘产生真实的光学弯折。
 */
private const val DOCK_BACKDROP_AGSL = """
    uniform shader content;
    uniform float2 resolution;
    uniform float cornerRadius;

    float sdRoundedBox(float2 p, float2 b, float r) {
        float2 q = abs(p) - b + float2(r);
        return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
    }

    half4 main(float2 fragCoord) {
        float2 halfSize = resolution * 0.5;
        float2 local = fragCoord - halfSize;
        float dist = sdRoundedBox(local, halfSize, cornerRadius);
        if (dist > 0.0) {
            return content.eval(fragCoord);
        }

        float edgeZone = max(cornerRadius * 0.55, 1.0);
        float rim = 1.0 - clamp(-dist / edgeZone, 0.0, 1.0);
        float2 normDir = local / max(halfSize, float2(1.0));
        float bend = rim * rim * 10.0;
        float2 uv = clamp(fragCoord - normDir * bend, float2(0.0), resolution);

        half4 col = content.eval(uv);
        // Subtle luminous crystal glass tint while keeping underlying content readable
        half3 tinted = mix(col.rgb, half3(0.98, 0.99, 1.0), half(0.58));
        return half4(tinted, half(1.0));
    }
"""

/**
 * AGSL 2: 悬浮溢出式水滴透镜着色器（参考 KernelSU / iOS 26 Liquid Glass）
 * - 水滴外部完全透明（0 重影）
 * - 水滴中心：零模糊 1.18x 凸透镜清晰放大底层图标 + 背后页面内容
 * - 水滴弯月边缘（外圈 34%）：强烈斯涅尔折射弯曲 + 鲜明 RGB 棱镜色散 + 玻璃镜面焦散高光
 */
private const val DROPLET_LENS_AGSL = """
    uniform shader content;
    uniform float2 resolution;
    uniform float2 lensCenter;
    uniform float2 lensHalfSize;
    uniform float cornerRadius;
    uniform float liftAmount;

    float sdRoundedBox(float2 p, float2 b, float r) {
        float2 q = abs(p) - b + float2(r);
        return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
    }

    half4 main(float2 fragCoord) {
        if (liftAmount <= 0.005) {
            return half4(0.0);
        }

        float2 local = fragCoord - lensCenter;
        float dist = sdRoundedBox(local, lensHalfSize, cornerRadius);

        // Smooth anti-aliased outer edge of the floating water droplet
        float edgeAlpha = smoothstep(1.2, -1.2, dist) * liftAmount;
        if (edgeAlpha <= 0.001) {
            return half4(0.0);
        }

        // Meniscus depth profile: 0 in center dome, 1 at steep outer glass rim
        float rimBand = max(cornerRadius * 0.82, 1.0);
        float rim = 1.0 - clamp(-dist / rimBand, 0.0, 1.0);
        float meniscus = rim * rim;

        float2 normDir = local / max(lensHalfSize, float2(1.0));

        // Strong crystal convex magnification + dramatic edge bending like real water drop
        float magnify = 1.0 - (0.16 * liftAmount);
        float edgePull = meniscus * 18.0 * liftAmount;
        float2 baseUv = lensCenter + local * magnify - normDir * edgePull;

        // Vivid prismatic RGB chromatic dispersion along the thick curved glass rim
        float disp = meniscus * 4.2 * liftAmount;
        float2 dispVec = normDir * disp;

        half r = content.eval(clamp(baseUv + dispVec, float2(0.0), resolution)).r;
        half g = content.eval(clamp(baseUv, float2(0.0), resolution)).g;
        half b = content.eval(clamp(baseUv - dispVec, float2(0.0), resolution)).b;

        // Crystal-clear specular dome sheen + bottom caustic bounce
        float topGlint = clamp(-normDir.y, 0.0, 1.0) * pow(rim, 2.2) * 0.34;
        float bottomCaustic = clamp(normDir.y, 0.0, 1.0) * pow(rim, 2.5) * 0.22;
        float fresnel = pow(rim, 3.2) * 0.25;
        float spec = (topGlint + bottomCaustic + fresnel) * liftAmount;

        half3 rgb = half3(
            clamp(r + half(spec), half(0.0), half(1.0)),
            clamp(g + half(spec * 1.03), half(0.0), half(1.0)),
            clamp(b + half(spec * 1.12), half(0.0), half(1.0))
        );

        // Premultiplied alpha output
        return half4(rgb * half(edgeAlpha), half(edgeAlpha));
    }
"""

@Composable
fun LiquidGlassBottomBar(
    items: List<GlassNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    backdropLayer: GraphicsLayer,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return

    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    // Records the live region (real scrolling page backdrop + dock + icons) for the overflowing droplet lens
    val compositeLayer = rememberGraphicsLayer()

    var stageSize by remember { mutableStateOf(IntSize.Zero) }
    var stageRootPos by remember { mutableStateOf(Offset.Zero) }
    var dockRootPos by remember { mutableStateOf(Offset.Zero) }
    var activeVisualIndex by remember { mutableIntStateOf(selectedIndex) }

    // 120Hz 零重组物理状态
    val dropletIndexAnim = remember { Animatable(selectedIndex.toFloat()) }
    val lensLiftAnim = remember { Animatable(0f) }
    val stretchXAnim = remember { Animatable(1f) }
    val stretchYAnim = remember { Animatable(1f) }

    LaunchedEffect(selectedIndex) {
        activeVisualIndex = selectedIndex
        dropletIndexAnim.animateTo(
            targetValue = selectedIndex.toFloat(),
            animationSpec = spring(
                dampingRatio = 0.64f,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }

    val dockShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(DOCK_BACKDROP_AGSL) }.getOrNull()
        } else null
    }
    val dropletShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(DROPLET_LENS_AGSL) }.getOrNull()
        } else null
    }

    val dockHeightDp = 62.dp
    val stageHeightDp = 86.dp // 比底栏高出 24dp，让水滴透镜按压/拖动时能自然上下溢出！
    val dockShape = remember { RoundedCornerShape(31.dp) }
    val dockBorderBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.96f),
                Color(0xFFCBD5E1).copy(alpha = 0.45f),
                Color.White.copy(alpha = 0.72f)
            )
        )
    }

    val horizontalInsetPx = with(density) { 5.dp.toPx() }
    val dockHeightPx = with(density) { dockHeightDp.toPx() }
    val dockVerticalInsetPx = with(density) { 5.dp.toPx() }
    val stroke1dp = with(density) { 1.dp.toPx() }
    val stroke16dp = with(density) { 1.6.dp.toPx() }
    val stroke09dp = with(density) { 0.9.dp.toPx() }
    val inset2dp = with(density) { 2.dp.toPx() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 4.dp)
            .height(stageHeightDp)
            .onSizeChanged { stageSize = it }
            .onGloballyPositioned { stageRootPos = it.positionInRoot() }
            .pointerInput(items.size, stageSize.width) {
                if (stageSize.width <= 0) return@pointerInput
                val innerW = (stageSize.width - horizontalInsetPx * 2f).coerceAtLeast(1f)
                val slotW = innerW / items.size
                val maxIdx = (items.size - 1).toFloat()

                fun xToIndex(x: Float): Float =
                    ((x - horizontalInsetPx) / slotW - 0.5f).coerceIn(0f, maxIdx)

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val startIdx = xToIndex(down.position.x)
                    var prevX = down.position.x
                    var lastHaptic = startIdx.roundToInt().coerceIn(0, items.lastIndex)
                    activeVisualIndex = lastHaptic

                    // 按下瞬间：水滴透镜大幅膨胀并向上下溢出悬浮
                    scope.launch {
                        lensLiftAnim.animateTo(
                            1f,
                            spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessHigh)
                        )
                    }
                    scope.launch {
                        dropletIndexAnim.animateTo(
                            startIdx,
                            spring(dampingRatio = 0.70f, stiffness = Spring.StiffnessMedium)
                        )
                    }
                    scope.launch {
                        stretchXAnim.animateTo(1.18f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium))
                    }
                    scope.launch {
                        stretchYAnim.animateTo(1.36f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium))
                    }

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            val finalIdx = xToIndex(change.position.x)
                                .roundToInt()
                                .coerceIn(0, items.lastIndex)
                            activeVisualIndex = finalIdx
                            onSelect(finalIdx)

                            // 松手：120Hz 果冻弹簧回落到停靠胶囊
                            scope.launch {
                                dropletIndexAnim.animateTo(
                                    finalIdx.toFloat(),
                                    spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMediumLow)
                                )
                            }
                            scope.launch {
                                lensLiftAnim.animateTo(
                                    0f,
                                    spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMedium)
                                )
                            }
                            scope.launch {
                                stretchXAnim.animateTo(
                                    1f,
                                    spring(dampingRatio = 0.54f, stiffness = Spring.StiffnessMedium)
                                )
                            }
                            scope.launch {
                                stretchYAnim.animateTo(
                                    1f,
                                    spring(dampingRatio = 0.54f, stiffness = Spring.StiffnessMedium)
                                )
                            }
                            break
                        }

                        val currX = change.position.x
                        val dx = abs(currX - prevX)
                        prevX = currX

                        val targetFloat = xToIndex(currX)
                        val velStretch = (dx / 34f).coerceIn(0f, 0.20f)

                        scope.launch { dropletIndexAnim.snapTo(targetFloat) }
                        scope.launch { stretchXAnim.snapTo(1.18f + velStretch) }
                        scope.launch { stretchYAnim.snapTo(1.36f - velStretch * 0.42f) }

                        val hovered = targetFloat.roundToInt().coerceIn(0, items.lastIndex)
                        if (hovered != lastHaptic) {
                            lastHaptic = hovered
                            activeVisualIndex = hovered
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // LAYER 1: 录制完整复合区域（背后真实滚动页面 + 悬浮玻璃底栏 + 4个图标）供水滴透镜折射采样
        Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(1f)
                .drawWithContent {
                    if (size.width > 0f && size.height > 0f) {
                        compositeLayer.record {
                            // 先把背后真实页面内容画进复合层（这样水滴溢出底栏上/下边缘时也能折射真实页面文字！）
                            translate(-stageRootPos.x, -stageRootPos.y) {
                                drawLayer(backdropLayer)
                            }
                            this@drawWithContent.drawContent()
                        }
                    }
                    // 主界面只正常绘制底栏本身，不重复覆盖外部页面背景
                    this@drawWithContent.drawContent()
                },
            contentAlignment = Alignment.Center
        ) {
            // 居中 62dp 悬浮玻璃胶囊底栏
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(dockHeightDp)
                    .shadow(
                        elevation = 18.dp,
                        shape = dockShape,
                        ambientColor = Color(0x1C0D0F12),
                        spotColor = Color(0x240D0F12)
                    )
                    .clip(dockShape)
                    .onGloballyPositioned { dockRootPos = it.positionInRoot() }
            ) {
                // 1A: 实时折射背后滚动页面的通透玻璃底层
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                dockShader != null &&
                                size.width > 0f &&
                                size.height > 0f
                            ) {
                                dockShader.setFloatUniform("resolution", size.width, size.height)
                                dockShader.setFloatUniform("cornerRadius", size.height * 0.5f)
                                renderEffect = RenderEffect
                                    .createRuntimeShaderEffect(dockShader, "content")
                                    .asComposeRenderEffect()
                            }
                        }
                        .drawWithContent {
                            translate(-dockRootPos.x, -dockRootPos.y) {
                                drawLayer(backdropLayer)
                            }
                            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                                drawRect(Color(0xD8F8FAFC))
                            }
                        }
                )

                // 1B: 玻璃胶囊高亮外描边
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .border(width = 1.dp, brush = dockBorderBrush, shape = dockShape)
                )

                // 1C: 静态停靠态的紧凑浅灰玻璃药丸（松手时停在当前选中 Tab 后面，完全像 KernelSU）
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val lift = lensLiftAnim.value
                    if (size.width <= 0f || lift >= 0.99f) return@Canvas

                    val alphaRest = (1f - lift).coerceIn(0f, 1f)
                    val slotW = (size.width - horizontalInsetPx * 2f) / items.size
                    val pillW = (slotW * 0.94f).coerceAtLeast(1f)
                    val pillH = (size.height - dockVerticalInsetPx * 2f).coerceAtLeast(1f)
                    val cx = horizontalInsetPx + slotW * (dropletIndexAnim.value + 0.5f)
                    val cy = size.height / 2f
                    val left = cx - pillW / 2f
                    val top = cy - pillH / 2f
                    val r = pillH / 2f

                    drawRoundRect(
                        color = Color(0xFF0D0F12).copy(alpha = 0.065f * alphaRest),
                        topLeft = Offset(left, top),
                        size = Size(pillW, pillH),
                        cornerRadius = CornerRadius(r, r)
                    )
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.85f * alphaRest),
                                Color.Transparent
                            ),
                            startY = top,
                            endY = top + pillH
                        ),
                        topLeft = Offset(left, top),
                        size = Size(pillW, pillH),
                        cornerRadius = CornerRadius(r, r),
                        style = Stroke(width = stroke1dp)
                    )
                }

                // 1D: 4 个导航图标与文字
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEachIndexed { index, item ->
                        val isActive = index == activeVisualIndex
                        val tint = if (isActive) IosActiveBlue else IosInactiveInk

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                tint = tint,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = item.label,
                                color = tint,
                                fontSize = 10.5.sp,
                                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // LAYER 2: 溢出式悬浮水滴透镜（zIndex = 2f，采样 compositeLayer 做真实凸透镜放大 + 边缘 RGB 色散）
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && dropletShader != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(2f)
                    .graphicsLayer {
                        val lift = lensLiftAnim.value
                        if (size.width > 0f && size.height > 0f && lift > 0.005f) {
                            val slotW = (size.width - horizontalInsetPx * 2f) / items.size
                            val baseH = dockHeightPx - dockVerticalInsetPx * 2f
                            val w = (slotW * stretchXAnim.value).coerceAtLeast(1f)
                            val h = (baseH * stretchYAnim.value).coerceAtMost(size.height - 4f).coerceAtLeast(1f)
                            val cx = horizontalInsetPx + slotW * (dropletIndexAnim.value + 0.5f)
                            val cy = size.height / 2f

                            dropletShader.setFloatUniform("resolution", size.width, size.height)
                            dropletShader.setFloatUniform("lensCenter", cx, cy)
                            dropletShader.setFloatUniform("lensHalfSize", w / 2f, h / 2f)
                            dropletShader.setFloatUniform("cornerRadius", h / 2f)
                            dropletShader.setFloatUniform("liftAmount", lift)
                            renderEffect = RenderEffect
                                .createRuntimeShaderEffect(dropletShader, "content")
                                .asComposeRenderEffect()
                        } else {
                            renderEffect = null
                        }
                    }
                    .drawWithContent {
                        if (lensLiftAnim.value > 0.005f) {
                            drawLayer(compositeLayer)
                        }
                    }
            )
        }

        // LAYER 3: 悬浮水滴的高光菲涅尔玻璃描边与立体投影 (zIndex = 3f)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(3f)
        ) {
            val lift = lensLiftAnim.value
            if (size.width <= 0f || lift <= 0.005f) return@Canvas

            val slotW = (size.width - horizontalInsetPx * 2f) / items.size
            val baseH = dockHeightPx - dockVerticalInsetPx * 2f
            val w = (slotW * stretchXAnim.value).coerceAtLeast(1f)
            val h = (baseH * stretchYAnim.value).coerceAtMost(size.height - 4f).coerceAtLeast(1f)
            val cx = horizontalInsetPx + slotW * (dropletIndexAnim.value + 0.5f)
            val cy = size.height / 2f
            val left = cx - w / 2f
            val top = cy - h / 2f
            val radius = h / 2f

            // 水滴下方柔和悬浮阴影，增强溢出立体的空间感
            drawRoundRect(
                color = Color(0xFF0D0F12).copy(alpha = 0.10f * lift),
                topLeft = Offset(left, top + 3.dp.toPx()),
                size = Size(w, h),
                cornerRadius = CornerRadius(radius, radius),
                style = Stroke(width = 3.dp.toPx())
            )

            // 棱镜菲涅尔外轮廓（左上纯白强高光 -> 冰青 -> 右下淡紫红微色散）
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.98f * lift),
                        Color(0xFFBAE6FD).copy(alpha = 0.65f * lift),
                        Color(0xFF0D0F12).copy(alpha = 0.10f * lift),
                        Color(0xFFE9D5FF).copy(alpha = 0.62f * lift)
                    ),
                    start = Offset(left, top),
                    end = Offset(left + w, top + h)
                ),
                topLeft = Offset(left, top),
                size = Size(w, h),
                cornerRadius = CornerRadius(radius, radius),
                style = Stroke(width = stroke16dp)
            )

            // 顶部弯月镜面高光弧
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.85f * lift),
                        Color.Transparent
                    ),
                    startY = top + inset2dp,
                    endY = top + h * 0.36f
                ),
                topLeft = Offset(left + inset2dp, top + inset2dp),
                size = Size((w - inset2dp * 2f).coerceAtLeast(1f), (h - inset2dp * 2f).coerceAtLeast(1f)),
                cornerRadius = CornerRadius((radius - inset2dp).coerceAtLeast(1f), (radius - inset2dp).coerceAtLeast(1f)),
                style = Stroke(width = stroke09dp)
            )
        }
    }
}
