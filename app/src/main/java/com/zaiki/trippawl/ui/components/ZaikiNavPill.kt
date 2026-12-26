package com.zaiki.trippawl.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.zaiki.trippawl.ui.glass.GlassBackdrop
import com.zaiki.trippawl.ui.glass.GlassMaterials
import com.zaiki.trippawl.ui.glass.glassSource
import com.zaiki.trippawl.ui.glass.glassSpring
import com.zaiki.trippawl.ui.glass.liftedSize
import com.zaiki.trippawl.ui.glass.liquidGlass
import com.zaiki.trippawl.ui.glass.plus
import com.zaiki.trippawl.ui.glass.rememberGlassSource
import com.zaiki.trippawl.ui.theme.ZaikiThemeTokens
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.launch

/**
 * Icon types for the 4 top-level destinations in [ZaikiNavPill].
 */
enum class ZaikiNavIconType {
    HOME,
    RIDERS,
    HISTORY,
    SETTINGS
}

/**
 * Represents a top-level destination in the floating [ZaikiNavPill].
 */
data class ZaikiNavItem(
    val route: String,
    val label: String,
    val iconType: ZaikiNavIconType
)

/**
 * Zaiki Design System — Liquid Glass Floating Navigation Bar
 *
 * - Compact `62.dp` height with `22.dp` horizontal margin.
 * - The bar bends and frosts the screen scrolling beneath it ([backdrop]).
 * - At rest the selected tab sits on the purple capsule. While a finger is down the capsule lifts
 *   into a clear lens that follows it, and letting go selects the nearest tab.
 */
@Composable
fun ZaikiNavPill(
    items: List<ZaikiNavItem>,
    currentRoute: String?,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
    backdrop: GlassBackdrop? = null
) {
    val colors = ZaikiThemeTokens.colors
    val isDark = colors.isDark
    val selectedIndex = items.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)
    val tabCount = items.size.coerceAtLeast(1)
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    // Positions below count from the left edge, so mirror the index when tabs are laid out RTL.
    fun visualIndex(index: Int) = if (isRtl) tabCount - 1 - index else index

    val capsuleShape = RoundedCornerShape(percent = 50)
    val barTint = if (isDark) Color(0xFF16151E) else Color(0xFFF3F3F8)
    val activeContentColor = if (isDark) Color(0xFFD9B0FF) else Color(0xFF6D28D9)
    val inactiveContentColor = if (isDark) Color(0xFFC4C4CE) else Color(0xFF51515C)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
        ) {
            val inset = 4.dp
            val tabWidth = (maxWidth - inset * 2) / tabCount
            val tabWidthPx = with(LocalDensity.current) { tabWidth.toPx() }
            val insetPx = with(LocalDensity.current) { inset.toPx() }

            val scope = rememberCoroutineScope()
            val haptics = LocalHapticFeedback.current
            val currentOnNavigate by rememberUpdatedState(onNavigate)
            val currentItems by rememberUpdatedState(items)
            val barSource = rememberGlassSource()

            var isHeld by remember { mutableStateOf(false) }
            val capsulePosition = remember { Animatable(visualIndex(selectedIndex).toFloat()) }
            val lift by animateFloatAsState(
                targetValue = if (isHeld) 1f else 0f,
                animationSpec = glassSpring(if (isHeld) 0.25f else 0.4f, 0.8f),
                label = "zaikiNavLensLift"
            )

            LaunchedEffect(selectedIndex, isHeld, isRtl) {
                if (!isHeld) {
                    capsulePosition.animateTo(
                        targetValue = visualIndex(selectedIndex).toFloat(),
                        animationSpec = glassSpring(0.4f, 0.8f)
                    )
                }
            }

            val capsuleOffset: Density.() -> IntOffset = {
                IntOffset((insetPx + tabWidthPx * capsulePosition.value).roundToInt(), inset.roundToPx())
            }

            // The bar and its labels are recorded together so the lens can bend the labels too.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .glassSource(barSource)
                    .pointerInput(tabCount, tabWidthPx, isRtl) {
                        fun follow(x: Float) {
                            val target = ((x - insetPx) / tabWidthPx - 0.5f)
                                .coerceIn(0f, (tabCount - 1).toFloat())
                            scope.launch { capsulePosition.animateTo(target, glassSpring(0.2f, 0.85f)) }
                        }

                        fun tabAt(x: Float): Int =
                            ((x - insetPx) / tabWidthPx).toInt().coerceIn(0, tabCount - 1)

                        awaitEachGesture {
                            val down = awaitFirstDown(
                                requireUnconsumed = false,
                                pass = PointerEventPass.Initial
                            )
                            var isDragging = false
                            var hoveredTab = tabAt(down.position.x)
                            isHeld = true
                            follow(down.position.x)
                            try {
                                while (true) {
                                    val change = awaitPointerEvent(PointerEventPass.Initial)
                                        .changes.firstOrNull { it.id == down.id } ?: break
                                    val x = change.position.x
                                    if (!change.pressed) {
                                        // A tap is left to the tab itself, so it stays a real tab.
                                        if (isDragging) {
                                            change.consume()
                                            val index = visualIndex(tabAt(x))
                                            currentItems.getOrNull(index)?.let { currentOnNavigate(it.route) }
                                        }
                                        break
                                    }
                                    if (abs(x - down.position.x) > viewConfiguration.touchSlop) {
                                        isDragging = true
                                    }
                                    if (isDragging) {
                                        change.consume()
                                        follow(x)
                                        val tab = tabAt(x)
                                        if (tab != hoveredTab) {
                                            hoveredTab = tab
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                }
                            } finally {
                                isHeld = false
                            }
                        }
                    }
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .shadow(
                            elevation = if (isDark) 20.dp else 8.dp,
                            shape = capsuleShape,
                            ambientColor = Color.Black,
                            spotColor = Color.Black
                        )
                        .liquidGlass(
                            backdrop = backdrop,
                            shape = capsuleShape,
                            material = GlassMaterials.Bar,
                            tint = barTint
                        )
                )

                Box(
                    modifier = Modifier
                        .absoluteOffset(capsuleOffset)
                        .size(width = tabWidth, height = 54.dp)
                        .graphicsLayer { alpha = 1f - lift.coerceIn(0f, 1f) }
                        .activeCapsule(isDark)
                )

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(inset)
                        .selectableGroup(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEachIndexed { index, item ->
                        val isSelected = index == selectedIndex
                        val tint by animateColorAsState(
                            targetValue = if (isSelected) activeContentColor else inactiveContentColor,
                            animationSpec = tween(durationMillis = 180),
                            label = "zaikiNavTabTint"
                        )
                        NavTab(
                            item = item,
                            isSelected = isSelected,
                            tint = tint,
                            onClick = { onNavigate(item.route) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // A sibling of the recorded bar, never a child: a lens cannot record itself.
            val isLensVisible by remember { derivedStateOf { lift > 0.01f } }
            if (isLensVisible) {
                Box(
                    modifier = Modifier
                        .absoluteOffset(capsuleOffset)
                        .liftedSize(
                            rest = DpSize(tabWidth, 54.dp),
                            lifted = DpSize(tabWidth + 16.dp, 70.dp)
                        ) { lift }
                        .graphicsLayer { alpha = lift.coerceIn(0f, 1f) }
                        .liquidGlass(
                            backdrop = backdrop + barSource,
                            shape = capsuleShape,
                            material = GlassMaterials.Lens,
                            tint = colors.highlight
                        )
                )
            }
        }
    }
}

/** Purple capsule under the selected tab, filled right up to its glowing ring. */
private fun Modifier.activeCapsule(isDark: Boolean): Modifier = drawWithCache {
    val fill = Brush.verticalGradient(
        colors = if (isDark) {
            listOf(Color(0xFF4B247B).copy(alpha = 0.94f), Color(0xFF391B60).copy(alpha = 0.96f))
        } else {
            listOf(Color(0xFFEBD9FF).copy(alpha = 0.96f), Color(0xFFDCC2FF).copy(alpha = 0.98f))
        }
    )
    val ring = Brush.verticalGradient(
        colors = listOf(if (isDark) Color(0xFFA65BFF) else Color(0xFF9348FF), Color(0xFF7B3FE4))
    )
    val strokePx = 1.4.dp.toPx()
    onDrawBehind {
        drawRoundRect(brush = fill, cornerRadius = CornerRadius(size.height / 2f))
        drawRoundRect(
            brush = ring,
            topLeft = Offset(strokePx / 2f, strokePx / 2f),
            size = Size(size.width - strokePx, size.height - strokePx),
            cornerRadius = CornerRadius((size.height - strokePx) / 2f),
            style = Stroke(width = strokePx)
        )
    }
}

@Composable
private fun NavTab(
    item: ZaikiNavItem,
    isSelected: Boolean,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val squish = rememberZaikiSquishController()

    Column(
        modifier = modifier
            .fillMaxHeight()
            .selectable(
                selected = isSelected,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab
            ) {
                scope.launch { squish.triggerSquish() }
                onClick()
            }
            .zaikiSquishLayer(squish),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        ZaikiNavVectorIcon(
            iconType = item.iconType,
            color = tint,
            modifier = Modifier.size(19.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = item.label,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 11.sp,
                lineHeight = 12.sp,
                letterSpacing = 0.01.em,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Custom vector icons matching the 4 icons in the reference Zaiki navigation bar.
 */
@Composable
private fun ZaikiNavVectorIcon(
    iconType: ZaikiNavIconType,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.095f
        val stroke = Stroke(
            width = strokeWidth,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )

        when (iconType) {
            ZaikiNavIconType.HOME -> {
                val pad = w * 0.12f
                val gap = w * 0.11f
                val colW = (w - pad * 2 - gap) / 2f
                val tallH = (h - pad * 2 - gap) * 0.56f
                val shortH = (h - pad * 2 - gap) * 0.44f
                val r = CornerRadius(w * 0.09f, w * 0.09f)

                drawRoundRect(
                    color = color,
                    topLeft = Offset(pad, pad),
                    size = Size(colW, tallH),
                    cornerRadius = r,
                    style = stroke
                )
                drawRoundRect(
                    color = color,
                    topLeft = Offset(pad + colW + gap, pad),
                    size = Size(colW, shortH),
                    cornerRadius = r,
                    style = stroke
                )
                drawRoundRect(
                    color = color,
                    topLeft = Offset(pad, pad + tallH + gap),
                    size = Size(colW, shortH),
                    cornerRadius = r,
                    style = stroke
                )
                drawRoundRect(
                    color = color,
                    topLeft = Offset(pad + colW + gap, pad + shortH + gap),
                    size = Size(colW, tallH),
                    cornerRadius = r,
                    style = stroke
                )
            }

            ZaikiNavIconType.RIDERS -> {
                val wheelRadius = w * 0.095f
                val leftWheelCenter = Offset(w * 0.28f, h * 0.72f)
                val rightWheelCenter = Offset(w * 0.72f, h * 0.72f)
                val bottomY = h * 0.70f
                val beltY = h * 0.48f
                val roofY = h * 0.27f

                val carPath = Path().apply {
                    moveTo(leftWheelCenter.x + wheelRadius * 1.05f, bottomY)
                    lineTo(rightWheelCenter.x - wheelRadius * 1.05f, bottomY)

                    moveTo(rightWheelCenter.x + wheelRadius * 1.05f, bottomY)
                    lineTo(w * 0.87f, bottomY)
                    quadraticTo(w * 0.92f, bottomY, w * 0.92f, h * 0.60f)
                    lineTo(w * 0.92f, h * 0.54f)
                    quadraticTo(w * 0.92f, beltY, w * 0.82f, beltY)
                    lineTo(w * 0.74f, beltY)
                    lineTo(w * 0.63f, roofY)
                    quadraticTo(w * 0.60f, roofY, w * 0.54f, roofY)
                    lineTo(w * 0.27f, roofY)
                    quadraticTo(w * 0.21f, roofY, w * 0.17f, h * 0.35f)
                    lineTo(w * 0.11f, beltY)
                    quadraticTo(w * 0.08f, h * 0.52f, w * 0.08f, h * 0.60f)
                    lineTo(w * 0.08f, h * 0.64f)
                    quadraticTo(w * 0.08f, bottomY, w * 0.14f, bottomY)
                    lineTo(leftWheelCenter.x - wheelRadius * 1.05f, bottomY)
                }
                drawPath(path = carPath, color = color, style = stroke)

                drawCircle(
                    color = color,
                    radius = wheelRadius,
                    center = leftWheelCenter,
                    style = stroke
                )
                drawCircle(
                    color = color,
                    radius = wheelRadius,
                    center = rightWheelCenter,
                    style = stroke
                )
            }

            ZaikiNavIconType.HISTORY -> {
                val radius = w * 0.38f
                val center = Offset(w * 0.52f, h * 0.52f)
                val arcRect = Rect(
                    left = center.x - radius,
                    top = center.y - radius,
                    right = center.x + radius,
                    bottom = center.y + radius
                )

                val historyPath = Path().apply {
                    addArc(arcRect, startAngleDegrees = -145f, sweepAngleDegrees = 305f)
                }
                drawPath(path = historyPath, color = color, style = stroke)

                val arrowTip = Offset(w * 0.19f, h * 0.32f)
                val arrowPath = Path().apply {
                    moveTo(w * 0.17f, h * 0.14f)
                    lineTo(arrowTip.x, arrowTip.y)
                    lineTo(w * 0.36f, h * 0.31f)
                }
                drawPath(path = arrowPath, color = color, style = stroke)

                val handsPath = Path().apply {
                    moveTo(center.x, center.y - radius * 0.52f)
                    lineTo(center.x, center.y)
                    lineTo(center.x + radius * 0.42f, center.y + radius * 0.26f)
                }
                drawPath(path = handsPath, color = color, style = stroke)
            }

            ZaikiNavIconType.SETTINGS -> {
                val cx = w * 0.5f
                val cy = h * 0.5f
                val outerR = w * 0.42f
                val valleyR = w * 0.31f
                val innerR = w * 0.145f
                val teeth = 8

                val gearPath = Path()
                val stepRad = (2.0 * Math.PI) / teeth
                val toothHalfOuter = stepRad * 0.17
                val toothHalfValley = stepRad * 0.27

                for (i in 0 until teeth) {
                    val baseAngle = i * stepRad - Math.PI / 2.0
                    val a1 = baseAngle - toothHalfValley
                    val a2 = baseAngle - toothHalfOuter
                    val a3 = baseAngle + toothHalfOuter
                    val a4 = baseAngle + toothHalfValley
                    val nextValleyStart = (i + 1) * stepRad - Math.PI / 2.0 - toothHalfValley

                    val p1 = Offset(
                        (cx + valleyR * cos(a1)).toFloat(),
                        (cy + valleyR * sin(a1)).toFloat()
                    )
                    val p2 = Offset(
                        (cx + outerR * cos(a2)).toFloat(),
                        (cy + outerR * sin(a2)).toFloat()
                    )
                    val p3 = Offset(
                        (cx + outerR * cos(a3)).toFloat(),
                        (cy + outerR * sin(a3)).toFloat()
                    )
                    val p4 = Offset(
                        (cx + valleyR * cos(a4)).toFloat(),
                        (cy + valleyR * sin(a4)).toFloat()
                    )
                    val p5 = Offset(
                        (cx + valleyR * cos(nextValleyStart)).toFloat(),
                        (cy + valleyR * sin(nextValleyStart)).toFloat()
                    )

                    if (i == 0) {
                        gearPath.moveTo(p1.x, p1.y)
                    }
                    gearPath.lineTo(p2.x, p2.y)
                    gearPath.lineTo(p3.x, p3.y)
                    gearPath.lineTo(p4.x, p4.y)
                    gearPath.lineTo(p5.x, p5.y)
                }
                gearPath.close()

                drawPath(path = gearPath, color = color, style = stroke)
                drawCircle(
                    color = color,
                    radius = innerR,
                    center = Offset(cx, cy),
                    style = stroke
                )
            }
        }
    }
}
