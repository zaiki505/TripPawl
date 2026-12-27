package com.zaiki.trippawl.ui.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector4D
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TwoWayConverter
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSupported
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.zaiki.trippawl.ui.theme.ZaikiThemeTokens
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sign
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/*
 * Press motion ported from FlexInteraction in UiUi (https://github.com/ktiays/UiUi, MIT). Sizes and
 * distances are in dp, which match its points. Buttons stretch further than they do there, so the
 * stretch has a soft limit that UiUi does not need.
 */

/** A finger this far outside a button still presses it. */
private val PressTolerance = 70.dp

/** Longest side below which a button counts as small: it stretches more easily and glows brighter. */
private const val SmallButton = 120f

/** Narrower buttons inside a card may sit 8 dp from another one, so they only grow by [CrowdedLift]. */
private const val CrowdedWidth = 200f
private const val CrowdedLift = 8f

/** Share of a drag that counts while the finger is still on the button. */
private const val InsideDragWeight = 0.25f

/** How many times further than in UiUi a drag stretches a button. */
private const val StretchGain = 8f

/** The most a side can stretch, in dp. Buttons without room stop earlier, or they would cover others. */
private const val MaxStretch = 20f
private const val MaxCrowdedStretch = 12f

/** Dragged this far, the light under the finger spreads out and dims. */
private const val DissipateDistance = 50f

/** Extra width and height, and how far the button has moved. */
internal data class GlassFlex(
    val growX: Float,
    val growY: Float,
    val shiftX: Float,
    val shiftY: Float
) {
    companion object {
        val Rest = GlassFlex(0f, 0f, 0f, 0f)

        val VectorConverter = TwoWayConverter<GlassFlex, AnimationVector4D>(
            convertToVector = { AnimationVector4D(it.growX, it.growY, it.shiftX, it.shiftY) },
            convertFromVector = { GlassFlex(it.v1, it.v2, it.v3, it.v4) }
        )
    }
}

/** A [GlassFlex] in pixels, for one size of button. It scales around its middle. */
internal class DrawnFlex(val scaleX: Float, val scaleY: Float, val shift: Offset) {
    companion object {
        val Rest = DrawnFlex(1f, 1f, Offset.Zero)
    }
}

/** 0 for a side of 44 dp or less, 1 from 160 dp. Everything about a press eases between the two. */
private fun largeness(side: Float): Float = ((side - 44f) / 116f).coerceIn(0f, 1f)

private fun isSmall(size: Size): Boolean = size.maxDimension < SmallButton

/** How much longer the longer side of a held button gets. */
internal fun pressLift(size: Size, hasRoom: Boolean): Float {
    val lift = if (isSmall(size)) 16f else lerp(16f, 4f, largeness(size.minDimension))
    return if (hasRoom || size.width >= CrowdedWidth) lift else minOf(lift, CrowdedLift)
}

/**
 * Shape of a held button. It stretches along [drag], the way from where the finger landed to where it
 * is now, and gets thinner across it. [insideDrag] is the part of that way that lies on the button.
 * The further it is pulled the more it resists, so no side changes by more than [maxStretch].
 */
internal fun pressedFlex(
    size: Size,
    lift: Float,
    maxStretch: Float,
    drag: Offset,
    insideDrag: Offset
): GlassFlex {
    if (size.minDimension <= 0f) return GlassFlex.Rest
    val stiffness = if (isSmall(size)) 2_000f else lerp(6_000f, 24_000f, largeness(size.minDimension))
    fun pull(total: Float, inside: Float) =
        (abs(total) - abs(inside) * (1f - InsideDragWeight)) * StretchGain / stiffness

    fun stretch(side: Float, pull: Float) = rubberBand(side * pull, limit = maxStretch, resistance = 1f)

    val pullX = pull(drag.x, insideDrag.x)
    val pullY = pull(drag.y, insideDrag.y)
    val lifted = lift / size.maxDimension
    return GlassFlex(
        growX = size.width * lifted + stretch(size.width, pullX) - stretch(size.width, pullY),
        growY = size.height * lifted + stretch(size.height, pullY) - stretch(size.height, pullX),
        shiftX = stretch(size.width, pullX) * sign(drag.x),
        shiftY = stretch(size.height, pullY) * sign(drag.y)
    )
}

/** Firm while held, loose on release. The smaller the button, the further it bounces. */
internal fun <T> pressSpring(size: Size, isHeld: Boolean): SpringSpec<T> {
    val large = if (isSmall(size)) 0f else largeness(size.maxDimension)
    return if (isHeld) {
        glassSpring(lerp(0.262f, 0.314f, large), 0.625f)
    } else {
        glassSpring(lerp(0.4f, 0.36f, large), lerp(0.375f, 0.6f, large))
    }
}

/** The light one touch leaves. A quick second tap adds its own while the first still fades. */
@Stable
private class TouchLight(position: Offset) {
    val centre = Animatable(position, Offset.VectorConverter)
    val opacity = Animatable(0f)
    val spread = Animatable(1f)
    var isDissipated = false
}

/** Shape and light of one button while it is pressed and as it comes to rest. */
@Stable
internal class GlassPressState(
    private val scope: CoroutineScope,
    private val density: Density,
    private val hasRoom: Boolean
) {
    private val flex = Animatable(GlassFlex.Rest, GlassFlex.VectorConverter)
    private val surfaceLight = Animatable(0f)
    private val mergeProgress = Animatable(0f)
    private val lights = mutableStateListOf<TouchLight>()
    private var releaseJob: Job? = null
    private var start = Offset.Zero
    private var startInWindow = Offset.Zero

    /** How far this button reaches for the ones beside it, from 0 to 1. */
    val merge: Float
        get() = mergeProgress.value

    /** Called before the button starts to move. */
    var onPressed: (() -> Unit)? = null

    /** Where the button is. Set by [glassPressInput]. */
    var coordinates: LayoutCoordinates? = null

    /** Size at rest, in dp. */
    private var size = Size.Zero

    fun resize(widthPx: Int, heightPx: Int) {
        size = Size(widthPx.toDp(), heightPx.toDp())
    }

    /** Positions are in pixels from the button's top left corner. Null presses its middle. */
    fun press(position: Offset?) {
        releaseJob?.cancel()
        lights.toList().forEach(::fadeOut)
        onPressed?.invoke()

        start = position?.toDp() ?: Offset(size.width / 2f, size.height / 2f)
        startInWindow = position?.inWindow() ?: Offset.Zero
        flexTo(drag = Offset.Zero, insideDrag = Offset.Zero)

        val light = TouchLight(start.onButton())
        lights += light
        scope.launch { light.opacity.animateTo(1f, glassSpring(0.1f)) }
        scope.launch { surfaceLight.animateTo(1f, glassSpring(0.1f)) }
        scope.launch { mergeProgress.animateTo(1f, glassSpring(0.25f)) }
    }

    fun drag(position: Offset) {
        val finger = position.toDp()
        // Measured on screen, because a button in a scrolling list moves along with the finger.
        val drag = position.inWindow() - startInWindow
        flexTo(drag = drag, insideDrag = finger.onButton() - start.onButton())

        val light = lights.lastOrNull() ?: return
        scope.launch { light.centre.animateTo(finger.onButton(), glassSpring(0.15f)) }
        if (!light.isDissipated && drag.getDistance() > DissipateDistance) {
            light.isDissipated = true
            scope.launch { light.opacity.animateTo(0.5f, glassSpring(0.5f)) }
            scope.launch { light.spread.animateTo(2f, glassSpring(0.5f)) }
        }
    }

    fun release() {
        releaseJob?.cancel()
        releaseJob = scope.launch {
            // A tap can end before the press has drawn a single frame. Let it start, so it still shows.
            if (flex.value == GlassFlex.Rest) repeat(2) { withFrameNanos { } }
            lights.toList().forEach(::fadeOut)
            launch { surfaceLight.animateTo(0f, glassSpring(0.5f)) }
            launch { mergeProgress.animateTo(0f, glassSpring(0.5f)) }
            flex.animateTo(GlassFlex.Rest, pressSpring(size, isHeld = false))
        }
    }

    private fun flexTo(drag: Offset, insideDrag: Offset) {
        val target = pressedFlex(
            size = size,
            lift = pressLift(size, hasRoom),
            maxStretch = if (hasRoom) MaxStretch else MaxCrowdedStretch,
            drag = drag,
            insideDrag = insideDrag
        )
        // Launched, not awaited, so the next target takes over with the speed already gained.
        scope.launch { flex.animateTo(target, pressSpring(size, isHeld = true)) }
    }

    private fun fadeOut(light: TouchLight) {
        scope.launch { light.spread.animateTo(4f, glassSpring(0.5f)) }
        scope.launch {
            light.opacity.animateTo(0f, glassSpring(0.5f))
            lights -= light
        }
    }

    /** How a button of [size] pixels is drawn right now. */
    fun currentFlex(size: Size): DrawnFlex = with(density) {
        val (growX, growY, shiftX, shiftY) = flex.value
        val scaleX = 1f + growX.dp.toPx() / size.width
        val scaleY = 1f + growY.dp.toPx() / size.height
        DrawnFlex(scaleX, scaleY, shift = Offset(shiftX.dp.toPx() * scaleX, shiftY.dp.toPx() * scaleY))
    }

    fun GraphicsLayerScope.applyFlex() {
        if (size.minDimension <= 0f) return
        val drawn = currentFlex(size)
        scaleX = drawn.scaleX
        scaleY = drawn.scaleY
        translationX = drawn.shift.x
        translationY = drawn.shift.y
    }

    fun DrawScope.drawLight(outline: Path, gain: Float) {
        if (lights.isEmpty() && surfaceLight.value <= 0f) return
        clipPath(outline) {
            drawSurfaceLight()
            lights.forEach { drawTouchLight(it, gain) }
        }
    }

    private fun DrawScope.drawSurfaceLight() {
        val strength = SurfaceBrightness * (1f - largeness(this@GlassPressState.size.minDimension))
        drawRect(
            color = Color.White,
            alpha = (strength * surfaceLight.value).coerceIn(0f, 1f),
            blendMode = BlendMode.Plus
        )
    }

    private fun DrawScope.drawTouchLight(light: TouchLight, gain: Float) {
        val button = this@GlassPressState.size
        val strength = if (isSmall(button)) 1f else lerp(0.3f, 0.2f, largeness(button.minDimension))
        val diameter = minOf(160f, button.minDimension * 1.5f)
        val radius = (diameter * LightReach * light.spread.value).dp.toPx()
        if (radius <= 0f) return

        // Dodging brightens the colour that is there, so dark words stay dark and no white haze appears.
        val canDodge = BlendMode.ColorDodge.isSupported()
        val color = if (canDodge) Color(gain, gain, gain) else Color.White
        val opacity = strength * light.opacity.value * if (canDodge) 1f else gain
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = LightFalloff.map { (distance, coverage) ->
                    distance to color.copy(alpha = (coverage * opacity).coerceIn(0f, 1f))
                }.toTypedArray(),
                center = Offset(light.centre.value.x.dp.toPx(), light.centre.value.y.dp.toPx()),
                radius = radius
            ),
            radius = radius,
            center = Offset(light.centre.value.x.dp.toPx(), light.centre.value.y.dp.toPx()),
            blendMode = if (canDodge) BlendMode.ColorDodge else BlendMode.SrcOver
        )
    }

    private fun Int.toDp(): Float = with(density) { this@toDp.toDp().value }

    private fun Offset.inWindow(): Offset {
        val button = coordinates?.takeIf { it.isAttached } ?: return toDp()
        return button.localToWindow(this).toDp()
    }

    private fun Offset.toDp(): Offset = this / density.density

    private fun Offset.onButton() = Offset(x.coerceIn(0f, size.width), y.coerceIn(0f, size.height))

    private companion object {
        const val SurfaceBrightness = 0.05f

        /** The light is a blurred disc. It has faded to about 1% this many diameters from its centre. */
        const val LightReach = 1.5f

        val LightFalloff = List(9) { step ->
            val distance = step / 8f
            distance to 0.39f * exp(-3.6f * distance * distance)
        }
    }
}

/** Shows the button's current shape. */
internal fun Modifier.glassPressLayer(state: GlassPressState): Modifier =
    graphicsLayer { with(state) { applyFlex() } }

/** Lights the button from within, clipped to [shape]. [gain] is how strongly it brightens, 0 to 1. */
internal fun Modifier.glassPressLight(state: GlassPressState, shape: Shape, gain: Float): Modifier =
    drawWithCache {
        val outline = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
        onDrawWithContent {
            drawContent()
            with(state) { drawLight(outline, gain) }
        }
    }

@Composable
internal fun rememberGlassPressState(hasRoom: Boolean): GlassPressState {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    return remember(density, hasRoom) { GlassPressState(scope, density, hasRoom) }
}

/** How strongly a touch brightens a button. Darker ones need more, or the light would not show. */
@Composable
internal fun touchLightGain(surface: Color): Float = when {
    surface != Color.Unspecified -> lerp(0.7f, 0.25f, surface.luminance().pow(1.25f))
    ZaikiThemeTokens.colors.isDark -> 0.75f
    else -> 0.4f
}

/**
 * Follows a finger on a button. The press starts on touch and survives sliding up to [PressTolerance]
 * off the button. When something else takes the drag, such as a scrolling list, the button keeps
 * stretching after the finger until it lifts, but letting go no longer clicks.
 *
 * Place it after `clickable`, which then never sees the touch and only serves keyboards and TalkBack,
 * and before [glassPressLayer], or the motion would move the finger it is following.
 */
@Composable
internal fun Modifier.glassPressInput(
    state: GlassPressState,
    enabled: Boolean,
    onClick: () -> Unit
): Modifier {
    val currentOnClick by rememberUpdatedState(onClick)
    return this
        .onSizeChanged { state.resize(it.width, it.height) }
        .onPlaced { state.coordinates = it }
        .pointerInput(state, enabled) {
            if (!enabled) return@pointerInput
            fun isNear(position: Offset): Boolean {
                val tolerance = PressTolerance.toPx()
                return position.x in -tolerance..size.width + tolerance &&
                    position.y in -tolerance..size.height + tolerance
            }

            awaitEachGesture {
                val down = awaitFirstDown()
                down.consume()
                var canClick = true
                var isClick = false
                state.press(down.position)
                try {
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        canClick = canClick && !change.isConsumed
                        if (!change.pressed) {
                            isClick = canClick && isNear(change.position)
                            if (isClick) change.consume()
                            break
                        }
                        state.drag(change.position)
                        // Parents see a move after this button does, so only now is it clear who took it.
                        val final = awaitPointerEvent(PointerEventPass.Final)
                        canClick = canClick && final.changes.none { it.id == down.id && it.isConsumed }
                    }
                } finally {
                    state.release()
                }
                if (isClick) currentOnClick()
            }
        }
}
