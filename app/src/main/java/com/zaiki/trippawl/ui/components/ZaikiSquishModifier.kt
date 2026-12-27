package com.zaiki.trippawl.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import com.zaiki.trippawl.ui.glass.GlassSurface
import com.zaiki.trippawl.ui.glass.glassMerge
import com.zaiki.trippawl.ui.glass.glassPressInput
import com.zaiki.trippawl.ui.glass.glassPressLayer
import com.zaiki.trippawl.ui.glass.glassPressLight
import com.zaiki.trippawl.ui.glass.glassSpring
import com.zaiki.trippawl.ui.glass.rememberGlassPressState
import com.zaiki.trippawl.ui.glass.touchLightGain
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.launch

/**
 * Zaiki Design System — Signature Motion
 * Source: zaiki-design-system/project/tokens/motion.css
 *
 * Implements the global `uiPop` squish interaction:
 * - 0%   { scale: 1.00, 1.00 }
 * - 30%  { scale: 0.90, 1.10 }
 * - 50%  { scale: 1.10, 0.90 }
 * - 70%  { scale: 0.97, 1.03 }
 * - 100% { scale: 1.00, 1.00 }
 */
val ZaikiEaseOutExpo = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
val ZaikiEaseBounce = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)
val ZaikiEaseSquish = CubicBezierEasing(0.175f, 0.885f, 0.32f, 1.275f)

class ZaikiSquishController {
    val scaleX = Animatable(1f)
    val scaleY = Animatable(1f)

    suspend fun triggerSquish() {
        kotlinx.coroutines.coroutineScope {
            launch {
                scaleX.animateTo(
                    targetValue = 1f,
                    animationSpec = keyframes {
                        durationMillis = 400
                        1.00f at 0 using ZaikiEaseSquish
                        0.90f at 120 using ZaikiEaseSquish
                        1.10f at 200 using ZaikiEaseSquish
                        0.97f at 280 using ZaikiEaseSquish
                        1.00f at 400
                    }
                )
            }
            launch {
                scaleY.animateTo(
                    targetValue = 1f,
                    animationSpec = keyframes {
                        durationMillis = 400
                        1.00f at 0 using ZaikiEaseSquish
                        1.10f at 120 using ZaikiEaseSquish
                        0.90f at 200 using ZaikiEaseSquish
                        1.03f at 280 using ZaikiEaseSquish
                        1.00f at 400
                    }
                )
            }
        }
    }
}

@Composable
fun rememberZaikiSquishController(): ZaikiSquishController {
    return remember { ZaikiSquishController() }
}

private fun Modifier.zaikiSquishLayer(
    controller: ZaikiSquishController,
    pressScale: () -> Float
): Modifier = this.graphicsLayer {
    val press = pressScale()
    scaleX = controller.scaleX.value * press
    scaleY = controller.scaleY.value * press
}

/** Surface grows a little toward the finger while held. Large surfaces use a smaller [liftedScale]. */
@Composable
private fun rememberPressLift(
    interactionSource: MutableInteractionSource,
    liftedScale: Float,
    dampingRatio: Float
): State<Float> {
    val isPressed by interactionSource.collectIsPressedAsState()
    return animateFloatAsState(
        targetValue = if (isPressed) liftedScale else 1f,
        animationSpec = spring(dampingRatio = dampingRatio, stiffness = Spring.StiffnessMedium),
        label = "glassPressLift"
    )
}

/**
 * Springy version of `uiPop` for tabs, whose icon and label stay put while a lens does the pressing.
 * Tapping again before it settles adds to the motion already there instead of starting over.
 */
@Stable
class ZaikiBounceState {
    private val wobble = Animatable(0f)

    /** Runs from -1 (tall and thin) to 1 (short and wide). */
    val amount: Float
        get() = wobble.value.coerceIn(-1f, 1f)

    suspend fun bounce() {
        wobble.animateTo(
            targetValue = 0f,
            animationSpec = glassSpring(0.3f, 0.45f),
            initialVelocity = (wobble.velocity - BOUNCE_KICK).coerceAtLeast(-BOUNCE_KICK)
        )
    }

    private companion object {
        /** Speed that swings the spring in [bounce] out to about 1. */
        const val BOUNCE_KICK = 36f
    }
}

private const val BounceStretch = 0.08f

fun Modifier.zaikiBounceLayer(state: ZaikiBounceState): Modifier = this.graphicsLayer {
    scaleX = 1f + BounceStretch * state.amount
    scaleY = 1f - BounceStretch * state.amount
}

/**
 * The motion every button shares. It swells as soon as a finger lands, stretches after the finger, and
 * bounces back on release. There is no separate click animation: letting go is the bounce.
 *
 * @param hasRoom for buttons that float or stand alone, which can swell further than ones in a row.
 * @param lightShape outline that the light under the finger stays inside. Null for bare icons, which
 *   have no surface to light up.
 * @param surfaceColor colour of a strongly tinted button, which decides how bright that light is.
 * @param surface what the button is made of, if it should flow together with the buttons beside it.
 */
fun Modifier.zaikiSquishClickable(
    enabled: Boolean = true,
    role: Role = Role.Button,
    onClickLabel: String? = null,
    hasRoom: Boolean = false,
    lightShape: Shape? = null,
    surfaceColor: Color = Color.Unspecified,
    surface: GlassSurface? = null,
    onClick: () -> Unit
): Modifier = composed {
    val press = rememberGlassPressState(hasRoom)
    val lightGain = touchLightGain(surfaceColor)

    // Touch is handled by glassPressInput, so what arrives here comes from a keyboard.
    val interactionSource = remember { MutableInteractionSource() }
    LaunchedEffect(interactionSource, press) {
        interactionSource.interactions.filterIsInstance<PressInteraction>().collect { interaction ->
            if (interaction is PressInteraction.Press) press.press(position = null) else press.release()
        }
    }

    this
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClickLabel = onClickLabel,
            role = role,
            onClick = onClick
        )
        .glassPressInput(press, enabled, onClick)
        .then(if (surface != null) Modifier.glassMerge(surface, press) else Modifier)
        .glassPressLayer(press)
        .then(if (lightShape != null) Modifier.glassPressLight(press, lightShape, lightGain) else Modifier)
}

/**
 * Applies the signature Zaiki `uiPop` squish animation on click or long-click. For cards, which hold
 * too much text to stretch like a button does.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.zaikiSquishCombinedClickable(
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
): Modifier = composed {
    val scope = rememberCoroutineScope()
    val controller = rememberZaikiSquishController()
    val interactionSource = remember { MutableInteractionSource() }
    val pressLift = rememberPressLift(interactionSource, liftedScale = 1.015f, dampingRatio = 0.7f)

    this
        .zaikiSquishLayer(controller) { pressLift.value }
        .combinedClickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            role = Role.Button,
            onLongClick = onLongClick?.let { longClick ->
                {
                    scope.launch { controller.triggerSquish() }
                    longClick()
                }
            },
            onClick = {
                scope.launch { controller.triggerSquish() }
                onClick()
            }
        )
}
