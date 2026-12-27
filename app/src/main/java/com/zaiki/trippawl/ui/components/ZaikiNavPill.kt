package com.zaiki.trippawl.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.zaiki.trippawl.ui.glass.FloatingControls
import com.zaiki.trippawl.ui.glass.GlassAppearance
import com.zaiki.trippawl.ui.glass.GlassBackdrop
import com.zaiki.trippawl.ui.glass.GlassMaterials
import com.zaiki.trippawl.ui.glass.GlassTabsLens
import com.zaiki.trippawl.ui.glass.GlassTabsState
import com.zaiki.trippawl.ui.glass.LocalGlassAppearance
import com.zaiki.trippawl.ui.glass.glassMerge
import com.zaiki.trippawl.ui.glass.glassSource
import com.zaiki.trippawl.ui.glass.glassTabsDrag
import com.zaiki.trippawl.ui.glass.liquidGlass
import com.zaiki.trippawl.ui.glass.outerShadow
import com.zaiki.trippawl.ui.glass.plus
import com.zaiki.trippawl.ui.glass.rememberGlassSource
import com.zaiki.trippawl.ui.glass.rememberGlassSurface
import com.zaiki.trippawl.ui.glass.rememberGlassTabsState
import com.zaiki.trippawl.ui.theme.ZaikiThemeTokens
import kotlin.math.cos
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
 * - The capsule and lens stretch with speed, wobble as they stop, and resist a pull past the ends.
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
    val capsuleShape = RoundedCornerShape(percent = 50)
    val barTint = if (isDark) Color(0xFF16151E) else Color(0xFFF3F3F8)
    // Clear glass has little tint to set words apart from the page, so their colour gets stronger.
    val appearance = LocalGlassAppearance.current
    val activeContentColor = if (isDark) {
        lerp(Color(0xFFEBD6FF), Color(0xFFD9B0FF), appearance.frosting)
    } else {
        lerp(Color(0xFF5516B8), Color(0xFF6D28D9), appearance.frosting)
    }
    val inactiveContentColor = if (isDark) {
        lerp(Color.White, Color(0xFFC4C4CE), appearance.frosting)
    } else {
        lerp(Color(0xFF17171D), Color(0xFF51515C), appearance.frosting)
    }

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
            val state = rememberGlassTabsState(selectedIndex, tabCount, tabWidth)
            val barSource = rememberGlassSource()
            val appearance = LocalGlassAppearance.current
            val surface = rememberGlassSurface(
                shape = capsuleShape,
                fill = { listOf(barTint.copy(alpha = GlassMaterials.Bar.tintAlpha(appearance))) },
                group = FloatingControls
            )

            // The bar and its labels are recorded together so the lens can bend the labels too.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .glassSource(barSource)
                    .glassTabsDrag(state, inset, isInsideList = false) { index ->
                        items.getOrNull(index)?.let { onNavigate(it.route) }
                    }
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .outerShadow(
                            elevation = if (isDark) 20.dp else 8.dp,
                            shape = capsuleShape,
                            ambientColor = Color.Black,
                            spotColor = Color.Black
                        )
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .glassMerge(surface)
                        .liquidGlass(
                            backdrop = backdrop,
                            shape = capsuleShape,
                            material = GlassMaterials.Bar,
                            tint = barTint,
                            surface = surface
                        )
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(inset)
                        .capsuleBounds(state)
                        .graphicsLayer { alpha = 1f - state.lift.coerceIn(0f, 1f) }
                        .activeCapsule(isDark, appearance)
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
                            onClick = {
                                state.choose(index)
                                onNavigate(item.route)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            GlassTabsLens(
                state = state,
                backdrop = backdrop + barSource,
                inset = inset,
                rest = DpSize(tabWidth, 54.dp),
                lifted = DpSize(tabWidth + 16.dp, 70.dp)
            )
        }
    }
}

/** Sizes and places the resting capsule where [state] says it is. */
private fun Modifier.capsuleBounds(state: GlassTabsState): Modifier = layout { measurable, constraints ->
    val bar = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
    val capsule = state.capsuleIn(bar).roundToIntRect()
    val placeable = measurable.measure(Constraints.fixed(capsule.width, capsule.height))
    layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(capsule.topLeft) }
}

/** Purple capsule under the selected tab. Its fill clears up with the bar, its glowing ring stays. */
private fun Modifier.activeCapsule(isDark: Boolean, appearance: GlassAppearance): Modifier = drawWithCache {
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
        val fillAlpha = if (appearance.isGlassEnabled) lerp(0.3f, 1f, appearance.frosting) else 1f
        drawRoundRect(brush = fill, cornerRadius = CornerRadius(size.height / 2f), alpha = fillAlpha)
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
    val bounceState = remember { ZaikiBounceState() }

    Column(
        modifier = modifier
            .fillMaxHeight()
            .selectable(
                selected = isSelected,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab
            ) {
                scope.launch { bounceState.bounce() }
                onClick()
            }
            .zaikiBounceLayer(bounceState),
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
