package com.zaiki.trippawl.ui.glass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.unit.Dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.currentCoroutineContext

/**
 * How far something moves when it is pulled [overshoot] past its end. It starts at [resistance] of
 * the pull and gets harder to move, so it never travels further than [limit].
 */
internal fun rubberBand(overshoot: Float, limit: Float, resistance: Float = 0.55f): Float {
    if (limit <= 0f) return 0f
    return sign(overshoot) * limit * (1f - 1f / (abs(overshoot) * resistance / limit + 1f))
}

/** An underdamped spring advanced one frame at a time, for a target that changes on every frame. */
internal class JellySpring(responseSeconds: Float = 0.3f, private val dampingRatio: Float = 0.65f) {
    private val frequency = (2.0 * PI / responseSeconds).toFloat()
    private var velocity = 0f

    var value = 0f
        private set

    val isSettled: Boolean
        get() = abs(value) < SETTLED_VALUE && abs(velocity) < SETTLED_VELOCITY

    fun step(target: Float, seconds: Float) {
        // A dropped frame is played back as several short steps. One long step could blow up.
        var remaining = seconds.coerceIn(0f, MAX_FRAME_SECONDS)
        while (remaining > 0f) {
            val dt = minOf(remaining, MAX_STEP_SECONDS)
            val pull = (target - value) * frequency * frequency
            velocity += (pull - 2f * dampingRatio * frequency * velocity) * dt
            value += velocity * dt
            remaining -= dt
        }
    }

    fun reset() {
        value = 0f
        velocity = 0f
    }

    private companion object {
        const val SETTLED_VALUE = 0.004f
        const val SETTLED_VELOCITY = 0.1f
        const val MAX_FRAME_SECONDS = 0.1f
        const val MAX_STEP_SECONDS = 0.01f
    }
}

/**
 * How stretched a moving piece of glass is: 1 while it travels fast, then swinging around 0 as it
 * comes to rest.
 */
@Stable
internal class JellyState(private val fullStretchSpeed: Dp) {
    private val spring = JellySpring()

    var stretch by mutableFloatStateOf(0f)
        private set

    /** Watches [position] and only asks for frames while it moves or the glass still wobbles. */
    suspend fun follow(position: () -> Dp) {
        snapshotFlow(position).collect {
            // The phone's animation speed setting. 0 means animations are turned off.
            val durationScale = currentCoroutineContext()[MotionDurationScale]?.scaleFactor ?: 1f
            if (durationScale == 0f) return@collect

            var lastPosition = position()
            var lastFrame = withFrameNanos { it }
            do {
                val frame = withFrameNanos { it }
                val seconds = (frame - lastFrame) / NANOS_PER_SECOND / durationScale
                val current = position()
                val speed = if (seconds > 0f) abs(current.value - lastPosition.value) / seconds else 0f
                spring.step(target = (speed / fullStretchSpeed.value).coerceAtMost(1f), seconds = seconds)
                stretch = spring.value
                lastPosition = current
                lastFrame = frame
            } while (speed > 0f || !spring.isSettled)
            spring.reset()
            stretch = 0f
        }
    }

    private companion object {
        const val NANOS_PER_SECOND = 1_000_000_000f
    }
}

/** Moving glass gets up to this much longer and thinner, as a factor of its size at rest. */
internal fun jellyLength(stretch: Float): Float = 1f + 0.24f * stretch
internal fun jellyThickness(stretch: Float): Float = 1f - 0.16f * stretch

@Composable
internal fun rememberJellyState(fullStretchSpeed: Dp, position: () -> Dp): JellyState {
    val state = remember(fullStretchSpeed) { JellyState(fullStretchSpeed) }
    val currentPosition by rememberUpdatedState(position)
    LaunchedEffect(state) { state.follow { currentPosition() } }
    return state
}
