package com.zaiki.trippawl.ui.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.zaiki.trippawl.ui.theme.ZaikiThemeTokens
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** Spring described the way designers do: seconds to respond, and how much it overshoots. */
internal fun <T> glassSpring(responseSeconds: Float, dampingRatio: Float = 1f) = spring<T>(
    dampingRatio = dampingRatio,
    stiffness = (2.0 * PI / responseSeconds).let { it * it }.toFloat()
)

private val KnobSize = DpSize(37.dp, 24.dp)
private val LiftedKnobSize = DpSize(58.dp, 38.dp)
private val SwitchTrackSize = DpSize(63.dp, 28.dp)
private val SwitchInset = 2.dp

/**
 * Switch whose knob lifts into a clear lens while held and can be dragged across.
 * Releasing it back on the side it started from changes nothing.
 */
@Composable
fun ZaikiGlassSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val colors = ZaikiThemeTokens.colors
    val scope = rememberCoroutineScope()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    var isDragging by remember { mutableStateOf(false) }

    val position = remember { Animatable(if (checked) 1f else 0f) }
    LaunchedEffect(checked, isDragging) {
        if (!isDragging) position.animateTo(if (checked) 1f else 0f, glassSpring(0.3f))
    }

    val travelPx = with(LocalDensity.current) {
        (SwitchTrackSize.width - KnobSize.width - SwitchInset * 2).toPx()
    }
    val directionSign = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    val trackSource = rememberGlassSource()
    val offColor = if (colors.isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.14f)

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .toggleable(
                value = checked,
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .draggable(
                state = rememberDraggableState { delta ->
                    val next = (position.value + delta * directionSign / travelPx).coerceIn(0f, 1f)
                    scope.launch { position.snapTo(next) }
                },
                orientation = Orientation.Horizontal,
                enabled = enabled,
                onDragStarted = { isDragging = true },
                onDragStopped = {
                    val target = position.value > 0.5f
                    isDragging = false
                    if (target != checked) onCheckedChange(target)
                }
            )
            .size(SwitchTrackSize),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .glassSource(trackSource)
                .clip(CircleShape)
                .drawBehind { drawRect(lerp(offColor, colors.highlight, position.value)) }
                .glassEdge(CircleShape)
        )
        GlassKnob(
            isLifted = isPressed || isDragging,
            trackSource = trackSource,
            modifier = Modifier.offset {
                IntOffset((SwitchInset.toPx() + travelPx * position.value).roundToInt(), 0)
            }
        )
    }
}

/**
 * Slider with a glass thumb. Built on the Material slider, so TalkBack, keyboard and
 * tap-to-position behave exactly as users expect.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZaikiGlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    label: String,
    valueDescription: String,
    modifier: Modifier = Modifier
) {
    val colors = ZaikiThemeTokens.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isDragged by interactionSource.collectIsDraggedAsState()
    val trackSource = rememberGlassSource()
    val trackColor = if (colors.isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.12f)

    Slider(
        value = value,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        interactionSource = interactionSource,
        modifier = modifier.semantics {
            contentDescription = label
            stateDescription = valueDescription
        },
        thumb = {
            GlassKnob(isLifted = isPressed || isDragged, trackSource = trackSource)
        },
        track = { state ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(KnobSize.height)
                    .glassSource(trackSource)
                    .drawBehind {
                        val height = 6.dp.toPx()
                        val top = (size.height - height) / 2f
                        val radius = CornerRadius(height / 2f)
                        val range = state.valueRange
                        val fraction = (state.value - range.start) / (range.endInclusive - range.start)
                        val filled = size.width * fraction
                        val isRtl = layoutDirection == LayoutDirection.Rtl
                        drawRoundRect(trackColor, Offset(0f, top), Size(size.width, height), radius)
                        drawRoundRect(
                            color = colors.highlight,
                            topLeft = Offset(if (isRtl) size.width - filled else 0f, top),
                            size = Size(filled, height),
                            cornerRadius = radius
                        )
                    }
            )
        }
    )
}

/** A quiet white pill at rest, and a clear lens over the track while a finger holds it. */
@Composable
private fun GlassKnob(
    isLifted: Boolean,
    trackSource: GlassSource,
    modifier: Modifier = Modifier
) {
    val lift by animateFloatAsState(
        targetValue = if (isLifted) 1f else 0f,
        animationSpec = glassSpring(if (isLifted) 0.25f else 0.35f, 0.8f),
        label = "glassKnobLift"
    )
    val isLensVisible by remember { derivedStateOf { lift > 0.01f } }
    Box(modifier = modifier.liftedSize(KnobSize, LiftedKnobSize) { lift }) {
        if (isLensVisible) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = lift.coerceIn(0f, 1f) }
                    .liquidGlass(
                        backdrop = LocalAuroraBackdrop.current + trackSource,
                        shape = CircleShape,
                        material = GlassMaterials.Lens,
                        tint = Color.White
                    )
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = 1f - lift.coerceIn(0f, 1f) }
                .shadow(elevation = 3.dp, shape = CircleShape)
                .background(Color.White, CircleShape)
        )
    }
}

/**
 * Grows from [rest] to [lifted] around its centre while still occupying [rest] in the layout.
 * Resizing instead of scaling keeps the lens sampling the pixels that are really behind it.
 */
internal fun Modifier.liftedSize(
    rest: DpSize,
    lifted: DpSize,
    lift: () -> Float
): Modifier = layout { measurable, _ ->
    val progress = lift().coerceAtLeast(0f)
    val restWidth = rest.width.roundToPx()
    val restHeight = rest.height.roundToPx()
    val width = lerp(rest.width.toPx(), lifted.width.toPx(), progress).roundToInt()
    val height = lerp(rest.height.toPx(), lifted.height.toPx(), progress).roundToInt()
    val placeable = measurable.measure(Constraints.fixed(width, height))
    layout(restWidth, restHeight) {
        placeable.place((restWidth - width) / 2, (restHeight - height) / 2)
    }
}
