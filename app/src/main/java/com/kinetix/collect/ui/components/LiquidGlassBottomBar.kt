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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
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

// Apple iOS 26 Liquid Glass accent & neutral ink tokens
private val IosGlassBlue = Color(0xFF007AFF)
private val IosGlassInactiveInk = Color(0xFF1C1C1E).copy(alpha = 0.56f)

/**
 * AGSL RuntimeShader (Android 13+ / API 33+):
 * 仿 Apple iOS 26 Liquid Glass 晶体水滴透镜折射着色器（零高斯模糊）：
 * - 中心区：平滑凸透镜放大（约 1.12x），底层图标与文字锐利清晰无重影
 * - 弯月边缘区（外圈 28%）：按表面法线陡峭向内折射 + 棱镜 RGB 色散（红/蓝边缘分离）+ 焦散提亮
 * - 全程仅在 GPU 绘制阶段执行，不触发 Compose 重组
 */
private const val IOS_LIQUID_GLASS_AGSL = """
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
        float2 local = fragCoord - lensCenter;
        float dist = sdRoundedBox(local, lensHalfSize, cornerRadius);

        if (dist > 0.0 || liftAmount <= 0.005) {
            return content.eval(fragCoord);
        }

        // Meniscus curvature profile: 0 at flat dome core, 1 at steep glass edge
        float edgeBand = max(cornerRadius * 0.72, 1.0);
        float depthNorm = clamp(-dist / edgeBand, 0.0, 1.0);
        float rim = 1.0 - depthNorm;
        float meniscus = rim * rim;

        float2 normDir = local / max(lensHalfSize, float2(1.0));

        // Crystal convex magnification in center + strong Snell bending at glass rim
        float magnify = 1.0 - (0.115 * liftAmount);
        float rimBend = meniscus * 11.5 * liftAmount;
        float2 refracted = lensCenter + local * magnify - normDir * rimBend;

        // Prismatic RGB chromatic dispersion strictly along the curved rim
        float disp = meniscus * 2.2 * liftAmount;
        float2 dispVec = normDir * disp;

        half r = content.eval(clamp(refracted + dispVec, float2(0.0), resolution)).r;
        half g = content.eval(clamp(refracted, float2(0.0), resolution)).g;
        half b = content.eval(clamp(refracted - dispVec, float2(0.0), resolution)).b;
        half a = content.eval(clamp(refracted, float2(0.0), resolution)).a;

        // Subtle luminous caustic glint on upper-left & bottom internal bounce
        float topRim = clamp(-normDir.y, 0.0, 1.0) * pow(rim, 2.4) * 0.24 * liftAmount;
        float bottomBounce = clamp(normDir.y, 0.0, 1.0) * pow(rim, 2.8) * 0.14 * liftAmount;
        float glow = topRim + bottomBounce;

        return half4(
            clamp(r + half(glow), half(0.0), half(1.0)),
            clamp(g + half(glow * 1.04), half(0.0), half(1.0)),
            clamp(b + half(glow * 1.18), half(0.0), half(1.0)),
            a
        );
    }
"""

@Composable
fun LiquidGlassBottomBar(
    items: List<GlassNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return

    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var barSize by remember { mutableStateOf(IntSize.Zero) }
    var activeVisualIndex by remember { mutableIntStateOf(selectedIndex) }

    // 120Hz 零重组核心：所有物理状态使用 Animatable，仅在 Canvas/graphicsLayer 绘制阶段读取
    val dropletIndexAnim = remember { Animatable(selectedIndex.toFloat()) }
    val lensLiftAnim = remember { Animatable(0f) }
    val stretchXAnim = remember { Animatable(1f) }
    val stretchYAnim = remember { Animatable(1f) }

    LaunchedEffect(selectedIndex) {
        activeVisualIndex = selectedIndex
        dropletIndexAnim.animateTo(
            targetValue = selectedIndex.toFloat(),
            animationSpec = spring(
                dampingRatio = 0.68f,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }

    val runtimeShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(IOS_LIQUID_GLASS_AGSL) }.getOrNull()
        } else {
            null
        }
    }

    val dockShape = remember { RoundedCornerShape(32.dp) }
    val dockGlassBg = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xE0FFFFFF),
                Color(0xCCF4F6FA),
                Color(0xD6EEF2F8)
            )
        )
    }
    val dockRimBorder = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFFFFFFFF),
                Color(0x99E2E8F0),
                Color(0xB3CBD5E1)
            )
        )
    }

    val horizontalInsetPx = with(density) { 5.dp.toPx() }
    val verticalInsetPx = with(density) { 5.dp.toPx() }
    val stroke1dp = with(density) { 1.dp.toPx() }
    val stroke15dp = with(density) { 1.5.dp.toPx() }
    val stroke08dp = with(density) { 0.85.dp.toPx() }
    val inset2dp = with(density) { 2.dp.toPx() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 22.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .shadow(
                    elevation = 20.dp,
                    shape = dockShape,
                    ambientColor = Color(0x1E0D0F12),
                    spotColor = Color(0x280D0F12)
                )
                .clip(dockShape)
                .background(dockGlassBg)
                .border(width = 1.dp, brush = dockRimBorder, shape = dockShape)
                .onSizeChanged { barSize = it }
                .pointerInput(items.size, barSize.width) {
                    if (barSize.width <= 0) return@pointerInput
                    val innerWidth = (barSize.width - horizontalInsetPx * 2f).coerceAtLeast(1f)
                    val slotW = innerWidth / items.size
                    val maxIdx = (items.size - 1).toFloat()

                    fun xToIndex(x: Float): Float =
                        ((x - horizontalInsetPx) / slotW - 0.5f).coerceIn(0f, maxIdx)

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startIdx = xToIndex(down.position.x)
                        var prevX = down.position.x
                        var lastHaptic = startIdx.roundToInt().coerceIn(0, items.lastIndex)
                        activeVisualIndex = lastHaptic

                        // 模拟 iOS Liquid Glass 按下瞬间的水滴膨胀抬升与弹性果冻感
                        scope.launch {
                            lensLiftAnim.animateTo(
                                1f,
                                spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessHigh)
                            )
                        }
                        scope.launch {
                            dropletIndexAnim.animateTo(
                                startIdx,
                                spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)
                            )
                        }
                        scope.launch {
                            stretchXAnim.animateTo(1.10f, spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium))
                        }
                        scope.launch {
                            stretchYAnim.animateTo(1.14f, spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium))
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

                                // 松手 120Hz 液体弹性回落
                                scope.launch {
                                    dropletIndexAnim.animateTo(
                                        finalIdx.toFloat(),
                                        spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow)
                                    )
                                }
                                scope.launch {
                                    lensLiftAnim.animateTo(
                                        0f,
                                        spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMedium)
                                    )
                                }
                                scope.launch {
                                    stretchXAnim.animateTo(
                                        1f,
                                        spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMedium)
                                    )
                                }
                                scope.launch {
                                    stretchYAnim.animateTo(
                                        1f,
                                        spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMedium)
                                    )
                                }
                                break
                            }

                            val currX = change.position.x
                            val dx = abs(currX - prevX)
                            prevX = currX

                            val targetFloat = xToIndex(currX)
                            // 速度耦合形变：滑动越快水滴越扁长，体现液体表面张力
                            val velStretch = (dx / 38f).coerceIn(0f, 0.16f)

                            scope.launch { dropletIndexAnim.snapTo(targetFloat) }
                            scope.launch { stretchXAnim.snapTo(1.10f + velStretch) }
                            scope.launch { stretchYAnim.snapTo(1.14f - velStretch * 0.45f) }

                            val hovered = targetFloat.roundToInt().coerceIn(0, items.lastIndex)
                            if (hovered != lastHaptic) {
                                lastHaptic = hovered
                                activeVisualIndex = hovered
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    }
                }
        ) {
            // 1. 静态停靠态：iOS 26 轻盈透亮玻璃胶囊（位于图标下方）
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(0f)
            ) {
                val lift = lensLiftAnim.value
                if (size.width <= 0f || lift >= 0.99f) return@Canvas

                val alphaRest = (1f - lift).coerceIn(0f, 1f)
                val slotW = (size.width - horizontalInsetPx * 2f) / items.size
                val w = (slotW * stretchXAnim.value).coerceAtLeast(1f)
                val h = ((size.height - verticalInsetPx * 2f) * stretchYAnim.value).coerceAtLeast(1f)
                val cx = horizontalInsetPx + slotW * (dropletIndexAnim.value + 0.5f)
                val cy = size.height / 2f
                val left = cx - w / 2f
                val top = cy - h / 2f
                val radius = h / 2f

                // 柔和玻璃胶囊底色（淡雅 iOS 冰蓝微光，不浑浊）
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.85f * alphaRest),
                            Color(0xFFE8F1FF).copy(alpha = 0.55f * alphaRest)
                        ),
                        startY = top,
                        endY = top + h
                    ),
                    topLeft = Offset(left, top),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(radius, radius)
                )
                // 停靠胶囊顶部高光 + 底部微阴影描边
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.98f * alphaRest),
                            Color(0xFF007AFF).copy(alpha = 0.14f * alphaRest),
                            Color(0xFF94A3B8).copy(alpha = 0.25f * alphaRest)
                        ),
                        startY = top,
                        endY = top + h
                    ),
                    topLeft = Offset(left, top),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(radius, radius),
                    style = Stroke(width = stroke1dp)
                )
            }

            // 2. 图标与文字层（Android 13+ 由 AGSL 着色器实时在 GPU 做零模糊凸透镜折射）
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(1f)
                    .graphicsLayer {
                        val lift = lensLiftAnim.value
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            runtimeShader != null &&
                            size.width > 0f &&
                            size.height > 0f &&
                            lift > 0.01f
                        ) {
                            val slotW = (size.width - horizontalInsetPx * 2f) / items.size
                            val w = (slotW * stretchXAnim.value).coerceAtLeast(1f)
                            val h = ((size.height - verticalInsetPx * 2f) * stretchYAnim.value).coerceAtLeast(1f)
                            val cx = horizontalInsetPx + slotW * (dropletIndexAnim.value + 0.5f)
                            val cy = size.height / 2f

                            runtimeShader.setFloatUniform("resolution", size.width, size.height)
                            runtimeShader.setFloatUniform("lensCenter", cx, cy)
                            runtimeShader.setFloatUniform("lensHalfSize", w / 2f, h / 2f)
                            runtimeShader.setFloatUniform("cornerRadius", h / 2f)
                            runtimeShader.setFloatUniform("liftAmount", lift)
                            renderEffect = RenderEffect
                                .createRuntimeShaderEffect(runtimeShader, "content")
                                .asComposeRenderEffect()
                        } else {
                            renderEffect = null
                        }
                    }
                    .padding(horizontal = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { index, item ->
                    val isActive = index == activeVisualIndex
                    val tint = if (isActive) IosGlassBlue else IosGlassInactiveInk

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .graphicsLayer {
                                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                                    val lift = lensLiftAnim.value
                                    if (lift > 0.01f) {
                                        val dist = abs(dropletIndexAnim.value - index).coerceIn(0f, 1f)
                                        val s = 1f + (1f - dist) * 0.14f * lift
                                        scaleX = s
                                        scaleY = s
                                    } else {
                                        scaleX = 1f
                                        scaleY = 1f
                                    }
                                }
                            },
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

            // 3. 抬升态：晶体水滴表面高光、棱镜菲涅尔边缘与底部焦散反光 (zIndex = 2f，完全悬浮于图标之上)
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(2f)
            ) {
                val lift = lensLiftAnim.value
                if (size.width <= 0f || lift <= 0.01f) return@Canvas

                val slotW = (size.width - horizontalInsetPx * 2f) / items.size
                val w = (slotW * stretchXAnim.value).coerceAtLeast(1f)
                val h = ((size.height - verticalInsetPx * 2f) * stretchYAnim.value).coerceAtLeast(1f)
                val cx = horizontalInsetPx + slotW * (dropletIndexAnim.value + 0.5f)
                val cy = size.height / 2f
                val left = cx - w / 2f
                val top = cy - h / 2f
                val radius = h / 2f

                // 极清透表面光泽（零乳白雾感，仅保留顶部镜面光与底部微弱焦散）
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.28f * lift),
                            Color.Transparent,
                            Color.Transparent,
                            Color(0xFF38BDF8).copy(alpha = 0.10f * lift)
                        ),
                        startY = top,
                        endY = top + h
                    ),
                    topLeft = Offset(left, top),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(radius, radius)
                )

                // iOS 26 标志性棱镜菲涅尔外轮廓（左上纯白高光 -> 冰蓝 -> 右下紫青色散边）
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.98f * lift),
                            Color(0xFFBAE6FD).copy(alpha = 0.55f * lift),
                            Color(0xFF0D0F12).copy(alpha = 0.12f * lift),
                            Color(0xFFC4B5FD).copy(alpha = 0.52f * lift)
                        ),
                        start = Offset(left, top),
                        end = Offset(left + w, top + h)
                    ),
                    topLeft = Offset(left, top),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(radius, radius),
                    style = Stroke(width = stroke15dp)
                )

                // 顶部弯月镜面高光弧（模拟光源从顶部打在液态玻璃表面）
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.78f * lift),
                            Color.Transparent
                        ),
                        startY = top + inset2dp,
                        endY = top + h * 0.38f
                    ),
                    topLeft = Offset(left + inset2dp, top + inset2dp),
                    size = Size((w - inset2dp * 2f).coerceAtLeast(1f), (h - inset2dp * 2f).coerceAtLeast(1f)),
                    cornerRadius = CornerRadius((radius - inset2dp).coerceAtLeast(1f), (radius - inset2dp).coerceAtLeast(1f)),
                    style = Stroke(width = stroke08dp)
                )

                // 底部内侧焦散回光（光线穿过水滴底部聚焦的柔和亮边）
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Transparent,
                            Color.White.copy(alpha = 0.42f * lift)
                        ),
                        startY = top + h * 0.55f,
                        endY = top + h - inset2dp
                    ),
                    topLeft = Offset(left + inset2dp, top + inset2dp),
                    size = Size((w - inset2dp * 2f).coerceAtLeast(1f), (h - inset2dp * 2f).coerceAtLeast(1f)),
                    cornerRadius = CornerRadius((radius - inset2dp).coerceAtLeast(1f), (radius - inset2dp).coerceAtLeast(1f)),
                    style = Stroke(width = stroke08dp)
                )
            }
        }
    }
}
