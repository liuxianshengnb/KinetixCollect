package com.kinetix.collect.ui.components

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.kinetix.collect.ui.theme.InkPrimary
import com.kinetix.collect.ui.theme.InkSecondary
import kotlin.math.abs
import kotlin.math.roundToInt

data class GlassNavItem(
    val id: String,
    val label: String,
    val icon: ImageVector
)

/**
 * AGSL RuntimeShader (Android 13+ / API 33+):
 * 零模糊晶体液态玻璃水滴透镜折射着色器。
 * 仅在水滴胶囊 SDF 内部执行光学桶形放大与边缘色散 (RGB Dispersion)，
 * 不做高斯模糊，确保底层图标与文字通透明亮、无重影、无乳白雾感。
 */
private const val LIQUID_GLASS_LENS_AGSL = """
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

        // Normalized depth inside droplet (0 at rim, 1 in core)
        float edgeZone = max(cornerRadius * 0.65, 1.0);
        float rimT = clamp(-dist / edgeZone, 0.0, 1.0);
        float rimFactor = 1.0 - rimT;

        // Smooth inward radial magnification + steep rim refraction
        float2 normDir = local / max(lensHalfSize, float2(1.0));
        float magnify = 1.0 - (0.095 * liftAmount);
        float rimBend = rimFactor * rimFactor * 9.5 * liftAmount;
        float2 refracted = lensCenter + local * magnify - normDir * rimBend;

        // Subtle chromatic dispersion strictly along the curved rim
        float dispersion = rimFactor * rimFactor * 1.9 * liftAmount;
        float2 dispVec = normDir * dispersion;

        half r = content.eval(clamp(refracted + dispVec, float2(0.0), resolution)).r;
        half g = content.eval(clamp(refracted, float2(0.0), resolution)).g;
        half b = content.eval(clamp(refracted - dispVec, float2(0.0), resolution)).b;
        half a = content.eval(clamp(refracted, float2(0.0), resolution)).a;

        // Crystal-clear specular boost at upper-left curve
        float spec = pow(clamp(rimFactor, 0.0, 1.0), 3.0) * 0.22 * liftAmount;
        return half4(
            clamp(r + half(spec), half(0.0), half(1.0)),
            clamp(g + half(spec), half(0.0), half(1.0)),
            clamp(b + half(spec * 1.15), half(0.0), half(1.0)),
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

    var barSize by remember { mutableStateOf(IntSize.Zero) }
    var isPressed by remember { mutableStateOf(false) }
    var dragIndexFloat by remember { mutableFloatStateOf(selectedIndex.toFloat()) }
    var dragVelocityStretch by remember { mutableFloatStateOf(0f) }
    var lastHapticIndex by remember { mutableIntStateOf(selectedIndex) }

    val targetIndexFloat = if (isPressed) dragIndexFloat else selectedIndex.toFloat()

    // 120Hz spring physics for droplet translation
    val animatedIndex by animateFloatAsState(
        targetValue = targetIndexFloat,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "droplet_x"
    )

    // Elevation lift when user presses/drags the water-droplet lens
    val lensLift by animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "droplet_lift"
    )

    val stretchX by animateFloatAsState(
        targetValue = if (isPressed) (1.06f + dragVelocityStretch.coerceIn(0f, 0.14f)) else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "droplet_stretch_x"
    )

    val stretchY by animateFloatAsState(
        targetValue = if (isPressed) (1.08f - dragVelocityStretch.coerceIn(0f, 0.06f)) else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "droplet_stretch_y"
    )

    val runtimeShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(LIQUID_GLASS_LENS_AGSL) }.getOrNull()
        } else {
            null
        }
    }

    val dockShape = RoundedCornerShape(34.dp)
    val horizontalInsetPx = with(density) { 6.dp.toPx() }
    val verticalInsetPx = with(density) { 6.dp.toPx() }

    val slotWidthPx = if (barSize.width > 0) {
        (barSize.width - horizontalInsetPx * 2f) / items.size
    } else 0f

    val dropletWidthPx = (slotWidthPx * stretchX).coerceAtLeast(1f)
    val dropletHeightPx = ((barSize.height - verticalInsetPx * 2f) * stretchY).coerceAtLeast(1f)
    val dropletCenterX = horizontalInsetPx + slotWidthPx * (animatedIndex + 0.5f)
    val dropletCenterY = barSize.height / 2f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .shadow(
                    elevation = 18.dp,
                    shape = dockShape,
                    ambientColor = Color(0x260D0F12),
                    spotColor = Color(0x2E0D0F12)
                )
                .clip(dockShape)
                // Crystal-clear translucent glass dock base (minimal haze, high clarity)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xE8FFFFFF),
                            Color(0xD9F6F8FC)
                        )
                    )
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFFFFFFF),
                            Color(0x88D5DCE8)
                        )
                    ),
                    shape = dockShape
                )
                .onSizeChanged { barSize = it }
                .pointerInput(items.size, barSize.width) {
                    if (barSize.width <= 0) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        isPressed = true
                        val innerWidth = (barSize.width - horizontalInsetPx * 2f).coerceAtLeast(1f)
                        val slotW = innerWidth / items.size

                        fun xToFloatIndex(x: Float): Float {
                            return ((x - horizontalInsetPx) / slotW - 0.5f)
                                .coerceIn(0f, (items.size - 1).toFloat())
                        }

                        var prevX = down.position.x
                        dragIndexFloat = xToFloatIndex(down.position.x)
                        val initialIdx = dragIndexFloat.roundToInt().coerceIn(0, items.lastIndex)
                        lastHapticIndex = initialIdx

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                val finalIdx = dragIndexFloat.roundToInt().coerceIn(0, items.lastIndex)
                                isPressed = false
                                dragVelocityStretch = 0f
                                onSelect(finalIdx)
                                break
                            }
                            val dx = abs(change.position.x - prevX)
                            prevX = change.position.x
                            dragVelocityStretch = (dx / 45f).coerceIn(0f, 0.14f)
                            dragIndexFloat = xToFloatIndex(change.position.x)

                            val hoveredIdx = dragIndexFloat.roundToInt().coerceIn(0, items.lastIndex)
                            if (hoveredIdx != lastHapticIndex) {
                                lastHapticIndex = hoveredIdx
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    }
                }
        ) {
            // Resting subtle pill behind active tab when not actively dragging
            if (barSize.width > 0 && lensLift < 0.99f) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(0f)
                ) {
                    val alphaRest = (1f - lensLift).coerceIn(0f, 1f)
                    val restLeft = dropletCenterX - dropletWidthPx / 2f
                    val restTop = dropletCenterY - dropletHeightPx / 2f
                    val radius = dropletHeightPx / 2f

                    // Clean resting crystal capsule (subtle cool tint + sharp top specular)
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF0D0F12).copy(alpha = 0.075f * alphaRest),
                                Color(0xFF0D0F12).copy(alpha = 0.045f * alphaRest)
                            ),
                            startY = restTop,
                            endY = restTop + dropletHeightPx
                        ),
                        topLeft = Offset(restLeft, restTop),
                        size = Size(dropletWidthPx, dropletHeightPx),
                        cornerRadius = CornerRadius(radius, radius)
                    )
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.92f * alphaRest),
                                Color(0xFF94A3B8).copy(alpha = 0.28f * alphaRest)
                            ),
                            startY = restTop,
                            endY = restTop + dropletHeightPx
                        ),
                        topLeft = Offset(restLeft, restTop),
                        size = Size(dropletWidthPx, dropletHeightPx),
                        cornerRadius = CornerRadius(radius, radius),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
            }

            // Tab icons & labels layer — refracted cleanly by AGSL RuntimeShader when droplet elevates
            val agslModifier = if (
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                runtimeShader != null &&
                barSize.width > 0 &&
                barSize.height > 0 &&
                lensLift > 0.01f
            ) {
                Modifier.graphicsLayer {
                    runtimeShader.setFloatUniform(
                        "resolution",
                        barSize.width.toFloat(),
                        barSize.height.toFloat()
                    )
                    runtimeShader.setFloatUniform("lensCenter", dropletCenterX, dropletCenterY)
                    runtimeShader.setFloatUniform(
                        "lensHalfSize",
                        dropletWidthPx / 2f,
                        dropletHeightPx / 2f
                    )
                    runtimeShader.setFloatUniform("cornerRadius", dropletHeightPx / 2f)
                    runtimeShader.setFloatUniform("liftAmount", lensLift)
                    renderEffect = RenderEffect
                        .createRuntimeShaderEffect(runtimeShader, "content")
                        .asComposeRenderEffect()
                }
            } else {
                Modifier
            }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(1f)
                    .then(agslModifier)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { index, item ->
                    val distanceFromDroplet = abs(animatedIndex - index)
                    val isUnderDroplet = distanceFromDroplet < 0.5f
                    val isActive = if (isPressed) isUnderDroplet else index == selectedIndex

                    // Fallback crisp magnification on API 29-32 where AGSL is unavailable
                    val fallbackScale = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU && isPressed) {
                        1f + (1f - distanceFromDroplet.coerceIn(0f, 1f)) * 0.13f * lensLift
                    } else {
                        1f
                    }

                    val tint = if (isActive) InkPrimary else InkSecondary.copy(alpha = 0.72f)

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .graphicsLayer {
                                scaleX = fallbackScale
                                scaleY = fallbackScale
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
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = item.label,
                            color = tint,
                            fontSize = 11.sp,
                            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }

            // Elevated crystal water-droplet specular rim overlay (zIndex ABOVE icons when pressed/dragged)
            if (barSize.width > 0 && lensLift > 0.01f) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(2f)
                ) {
                    val left = dropletCenterX - dropletWidthPx / 2f
                    val top = dropletCenterY - dropletHeightPx / 2f
                    val radius = dropletHeightPx / 2f

                    // Zero-blur pure transparent interior with ultra-subtle specular sheen
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.24f * lensLift),
                                Color.Transparent,
                                Color(0xFF0A84FF).copy(alpha = 0.06f * lensLift)
                            ),
                            startY = top,
                            endY = top + dropletHeightPx
                        ),
                        topLeft = Offset(left, top),
                        size = Size(dropletWidthPx, dropletHeightPx),
                        cornerRadius = CornerRadius(radius, radius)
                    )

                    // Crisp outer Fresnel glass rim (top-left bright specular, bottom-right subtle cyan/violet)
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.96f * lensLift),
                                Color(0xFFE0F2FE).copy(alpha = 0.45f * lensLift),
                                Color(0xFF0D0F12).copy(alpha = 0.14f * lensLift),
                                Color(0xFFC4B5FD).copy(alpha = 0.42f * lensLift)
                            ),
                            start = Offset(left, top),
                            end = Offset(left + dropletWidthPx, top + dropletHeightPx)
                        ),
                        topLeft = Offset(left, top),
                        size = Size(dropletWidthPx, dropletHeightPx),
                        cornerRadius = CornerRadius(radius, radius),
                        style = Stroke(width = 1.4.dp.toPx())
                    )

                    // Inner top specular highlight arc
                    val inset = 2.dp.toPx()
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.65f * lensLift),
                                Color.Transparent
                            ),
                            startY = top + inset,
                            endY = top + dropletHeightPx * 0.45f
                        ),
                        topLeft = Offset(left + inset, top + inset),
                        size = Size(
                            (dropletWidthPx - inset * 2f).coerceAtLeast(1f),
                            (dropletHeightPx - inset * 2f).coerceAtLeast(1f)
                        ),
                        cornerRadius = CornerRadius(
                            (radius - inset).coerceAtLeast(1f),
                            (radius - inset).coerceAtLeast(1f)
                        ),
                        style = Stroke(width = 0.9.dp.toPx())
                    )
                }
            }
        }
    }
}
