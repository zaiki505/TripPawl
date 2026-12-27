package com.zaiki.trippawl.ui.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.zaiki.trippawl.ui.theme.ZaikiThemeTokens
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** Furthest the lens can be pulled past the first or last tab, as a share of one tab. */
private const val MaxEdgePull = 0.2f

/** How far above or below a control in a list the finger may drag before it lets go. */
private val CancelDistance = 70.dp

/**
 * The moving selection shared by the navigation bar and segmented controls: a capsule under the chosen
 * tab that lifts into a clear lens while a finger holds it.
 *
 * Positions count tabs from the left edge, so they are mirrored when tabs are laid out right to left.
 */
@Stable
internal class GlassTabsState(
    val tabCount: Int,
    private val isRtl: Boolean,
    private val chosenIndex: MutableState<Int>,
    private val held: MutableState<Boolean>,
    val position: Animatable<Float, AnimationVector1D>,
    private val lifted: State<Float>,
    private val jelly: JellyState
) {
    /** 0 while the capsule rests, 1 once it is a lens. */
    val lift: Float get() = lifted.value
    val stretch: Float get() = jelly.stretch
    var isHeld by held

    /** Moves the capsule at once, without waiting for the screen to confirm the new selection. */
    fun choose(index: Int) {
        chosenIndex.value = index
    }

    /** Converts between a tab's index and its place from the left. The same both ways. */
    fun mirrored(index: Int): Int = if (isRtl) tabCount - 1 - index else index

    /**
     * Bounds of the resting capsule inside [area]. When a spring carries it too far, it squashes against
     * the end instead of leaving it.
     */
    fun capsuleIn(area: Size): Rect {
        val tabWidth = area.width / tabCount
        val centre = tabWidth * (position.value + 0.5f)
        val halfWidth = tabWidth * jellyLength(stretch) / 2f
        val halfHeight = area.height * jellyThickness(stretch) / 2f
        return Rect(
            left = (centre - halfWidth).coerceIn(0f, area.width),
            top = area.height / 2f - halfHeight,
            right = (centre + halfWidth).coerceIn(0f, area.width),
            bottom = area.height / 2f + halfHeight
        )
    }
}

@Composable
internal fun rememberGlassTabsState(selectedIndex: Int, tabCount: Int, tabWidth: Dp): GlassTabsState {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    fun mirrored(index: Int) = if (isRtl) tabCount - 1 - index else index

    val chosenIndex = remember(selectedIndex) { mutableIntStateOf(selectedIndex) }
    val held = remember { mutableStateOf(false) }
    val position = remember { Animatable(mirrored(selectedIndex).toFloat()) }
    val lifted = animateFloatAsState(
        targetValue = if (held.value) 1f else 0f,
        animationSpec = glassSpring(if (held.value) 0.25f else 0.4f, 0.8f),
        label = "glassTabsLift"
    )
    val jelly = rememberJellyState(fullStretchSpeed = 900.dp) { tabWidth * position.value }

    LaunchedEffect(chosenIndex.intValue, held.value, isRtl) {
        if (!held.value) {
            position.animateTo(mirrored(chosenIndex.intValue).toFloat(), glassSpring(0.4f, 0.8f))
        }
    }
    return remember(tabCount, isRtl, chosenIndex, jelly) {
        GlassTabsState(tabCount, isRtl, chosenIndex, held, position, lifted, jelly)
    }
}

/**
 * Lets a finger pick up the capsule and drag it to another tab. Taps are left to the tabs themselves, so
 * they stay real tabs for TalkBack and keyboards.
 *
 * @param inset space between this element's edge and the first and last tab.
 * @param isInsideList gives way to a vertical scroll, and lets go without choosing when the finger
 *   strays too far above or below.
 */
@Composable
internal fun Modifier.glassTabsDrag(
    state: GlassTabsState,
    inset: Dp,
    isInsideList: Boolean,
    onChoose: (Int) -> Unit
): Modifier {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val currentOnChoose by rememberUpdatedState(onChoose)

    return pointerInput(state, inset, isInsideList) {
        val lastTab = state.tabCount - 1
        fun tabPosition(x: Float): Float =
            (x - inset.toPx()) / (size.width - inset.toPx() * 2f) * state.tabCount

        fun follow(x: Float) {
            val wanted = tabPosition(x) - 0.5f
            val nearest = wanted.coerceIn(0f, lastTab.toFloat())
            val target = nearest + rubberBand(wanted - nearest, limit = MaxEdgePull)
            scope.launch { state.position.animateTo(target, glassSpring(0.2f, 0.85f)) }
        }

        fun tabAt(x: Float): Int = tabPosition(x).toInt().coerceIn(0, lastTab)

        fun isTooFar(y: Float): Boolean =
            y < -CancelDistance.toPx() || y > size.height + CancelDistance.toPx()

        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var isDragging = false
            var hoveredTab = tabAt(down.position.x)
            state.isHeld = true
            follow(down.position.x)
            try {
                while (true) {
                    val change = awaitPointerEvent(PointerEventPass.Initial)
                        .changes.firstOrNull { it.id == down.id } ?: break
                    val moved = change.position - down.position
                    val x = change.position.x
                    if (!change.pressed) {
                        if (isDragging) {
                            change.consume()
                            val index = state.mirrored(tabAt(x))
                            state.choose(index)
                            currentOnChoose(index)
                        }
                        break
                    }
                    if (!isDragging) {
                        val isScroll = abs(moved.y) > viewConfiguration.touchSlop && abs(moved.y) > abs(moved.x)
                        if (isInsideList && isScroll) break
                        isDragging = abs(moved.x) > viewConfiguration.touchSlop
                    }
                    if (isDragging) {
                        change.consume()
                        if (isInsideList && isTooFar(change.position.y)) break
                        follow(x)
                        val tab = tabAt(x)
                        if (tab != hoveredTab) {
                            hoveredTab = tab
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                }
            } finally {
                state.isHeld = false
            }
        }
    }
}

/**
 * The lifted capsule. Place it beside the tabs it bends, never inside them: a lens cannot record itself.
 */
@Composable
internal fun GlassTabsLens(
    state: GlassTabsState,
    backdrop: GlassBackdrop?,
    inset: Dp,
    rest: DpSize,
    lifted: DpSize
) {
    val isVisible by remember(state) { derivedStateOf { state.lift > 0.01f } }
    if (!isVisible) return
    Box(
        modifier = Modifier
            .absoluteOffset {
                IntOffset((inset.toPx() + rest.width.toPx() * state.position.value).roundToInt(), inset.roundToPx())
            }
            .liftedSize(rest = rest, lifted = lifted, stretch = { state.stretch }) { state.lift }
            .graphicsLayer { alpha = state.lift.coerceIn(0f, 1f) }
            .liquidGlass(
                backdrop = backdrop,
                shape = CircleShape,
                material = GlassMaterials.Lens,
                tint = ZaikiThemeTokens.colors.highlight
            )
    )
}
