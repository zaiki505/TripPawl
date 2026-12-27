package com.zaiki.trippawl.ui.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/*
 * Ported from LiquidMorphAnimation in UiUi (https://github.com/ktiays/UiUi, MIT). Two blobs stand for
 * a button and its menu. Opening, the button's blob shrinks and slips under the menu while the menu's
 * shoots out of it. Closing runs the other way. Springs, delays and distances are UiUi's own.
 */

/** Seconds to respond and damping, before [Speed]. */
private class Response(val seconds: Float, val damping: Float = 1f)

/** Every spring and delay runs this much faster than its number says. */
private const val Speed = 0.7f

private val Eject = Response(0.5f, 0.75f)
private val Absorb = Response(0.7f, 0.8f)
private val Collapse = Response(0.3f)
private val KickRise = Response(0.2f)
private val UnionRise = Response(0.1f)
private val UnionReturn = Response(0.6f)
private val BlurIn = Response(0.3f)
private val BlurOut = Response(0.45f, 0.8f)
private val LensGrowReturn = Response(0.6f)
private val LensShrinkReturn = Response(0.4f)

/** The button's blob ends this far on the way to the middle of the menu, at the same scale. */
private const val TuckedShare = 0.25f

/** UiUi blurs the distance field by 20 pt. This much smoothing gives necks of the same width. */
private val UnionReach = 36.dp

private val MenuKick = 80.dp
private val ButtonKick = 40.dp
private val LensDisplacement = 75.dp
private val ContentBlur = 4.dp

/** One blob as it is drawn right now. */
internal class MorphShape(val center: Offset, val size: Size, val scale: Float, val radius: Float) {
    val bounds: Rect
        get() {
            val half = Offset(size.width * scale / 2, size.height * scale / 2)
            return Rect(center - half, center + half)
        }
}

private class BlobTarget(val center: Offset, val size: Size, val scale: Float, val radius: Float)

private class Blob {
    val x = Animatable(0f)
    val y = Animatable(0f)
    val width = Animatable(0f)
    val height = Animatable(0f)
    val scale = Animatable(1f)
    val radius = Animatable(0f)
    val kick = Animatable(0f)

    val channels = listOf(x, y, width, height, scale, radius, kick)

    val shape: MorphShape
        get() {
            val size = Size(max(width.value, 0f), max(height.value, 0f))
            return MorphShape(
                center = Offset(x.value, y.value + kick.value * scale.value),
                size = size,
                scale = scale.value,
                radius = radius.value.coerceIn(0f, size.minDimension / 2)
            )
        }

    suspend fun snapTo(target: BlobTarget) {
        x.snapTo(target.center.x)
        y.snapTo(target.center.y)
        width.snapTo(target.size.width)
        height.snapTo(target.size.height)
        scale.snapTo(target.scale)
        radius.snapTo(target.radius)
        kick.snapTo(0f)
    }
}

@Stable
internal class LiquidMenuMorph(private val scope: CoroutineScope, private val density: Density) {
    private val menu = Blob()
    private val button = Blob()

    /** 0 shows what is on the button, 1 what is in the menu. */
    val progress = Animatable(0f)

    /** How far the button's own colour has turned into the glass of the menu. */
    val glass = Animatable(0f)
    val unionReach = Animatable(0f)
    val contentBlur = Animatable(0f)
    val contentScale = Animatable(1f)
    val contentLens = Animatable(0f)

    private val channels: List<Animatable<Float, AnimationVector1D>> =
        menu.channels + button.channels + listOf(progress, glass, unionReach, contentBlur, contentScale, contentLens)

    var menuFrame by mutableStateOf(Rect.Zero)
        private set
    private var menuRadius = 0f
    private var buttonFrame by mutableStateOf(Rect.Zero)
    private var buttonRadius = 0f
    private var schedule: Job? = null

    val menuShape: MorphShape get() = menu.shape
    val buttonShape: MorphShape get() = button.shape

    /** Everything the two blobs come near. */
    val area: Rect
        get() = Rect(
            min(menuFrame.left, buttonFrame.left),
            min(menuFrame.top, buttonFrame.top),
            max(menuFrame.right, buttonFrame.right),
            max(menuFrame.bottom, buttonFrame.bottom)
        )

    fun setMenu(frame: Rect, radius: Float) {
        menuFrame = frame
        menuRadius = radius
    }

    /** Looks exactly like the button. */
    suspend fun startAt(source: Rect, radius: Float) {
        setButton(source, radius)
        menu.snapTo(seed())
        button.snapTo(atRest())
        progress.snapTo(0f)
        glass.snapTo(0f)
        unionReach.snapTo(0f)
        contentBlur.snapTo(0f)
        contentScale.snapTo(1f)
        contentLens.snapTo(0f)
    }

    /** Returns once the menu has come to rest. */
    suspend fun open(source: Rect, radius: Float) {
        setButton(source, radius)
        val tucked = tucked()
        val round = opened(radius = menuFrame.width)
        button.moveTo(tucked, Eject)
        button.width.springTo(tucked.size.width, Collapse)
        button.radius.springTo(tucked.radius, Collapse)
        button.kick.springTo(0f, Eject)
        menu.moveTo(round, Eject)
        menu.kick.springTo(kick(MenuKick.px), KickRise)
        progress.springTo(1f, Eject, Fraction)
        glass.springTo(1f, Collapse, Fraction)
        lensOn(isGrowing = true)

        runSteps {
            after(0.1f) {
                menu.radius.springTo(menuRadius, Eject)
                menu.kick.springTo(0f, Eject)
            }
            after(0.12f) { lensOff(isGrowing = true) }
            after(0.3f) { unionReach.springTo(0f, UnionReturn) }
        }
        settle()
    }

    /** Returns once only the button is left, wherever [source] has moved to by then. */
    suspend fun close(source: () -> Rect, radius: () -> Float) {
        setButton(source(), radius())
        retreat()
        menu.kick.springTo(kick(MenuKick.px), KickRise)
        button.kick.springTo(-kick(ButtonKick.px), Absorb)
        progress.springTo(0f, Absorb, Fraction)
        glass.springTo(0f, Absorb, Fraction)
        lensOn(isGrowing = false)

        runSteps {
            after(0.1f) {
                menu.kick.springTo(0f, Absorb)
                lensOff(isGrowing = false)
                unionReach.springTo(0f, UnionReturn)
            }
            after(0.15f) { button.kick.springTo(0f, Absorb) }
        }
        val follower = scope.launch {
            snapshotFlow(source).collect { frame ->
                if (frame != buttonFrame && !frame.isEmpty) {
                    setButton(frame, radius())
                    retreat()
                }
            }
        }
        settle()
        follower.cancel()
    }

    private fun retreat() {
        menu.moveTo(seed(), Absorb)
        button.moveTo(atRest(), Absorb)
    }

    private fun setButton(frame: Rect, radius: Float) {
        buttonFrame = frame
        buttonRadius = radius
    }

    private fun atRest() = BlobTarget(buttonFrame.center, buttonFrame.size, 1f, buttonRadius)

    /** The menu before it opens: a dot half as high as the button, in the middle of it. */
    private fun seed(): BlobTarget {
        val width = menuFrame.width
        val scale = buttonFrame.height * 0.5f / max(menuFrame.maxDimension, 1f)
        return BlobTarget(buttonFrame.center, Size(width, width), scale, width / 2)
    }

    /** The button inside the open menu: a dot a quarter of the way to its middle. */
    private fun tucked(): BlobTarget {
        val side = buttonFrame.minDimension
        val inset = side * TuckedShare / 2
        fun between(from: Float, to: Float, start: Float, end: Float) =
            lerp(from, to, TuckedShare).coerceIn(start + inset, max(end - inset, start + inset))
        val center = Offset(
            between(buttonFrame.center.x, menuFrame.center.x, menuFrame.left, menuFrame.right),
            between(buttonFrame.center.y, menuFrame.center.y, menuFrame.top, menuFrame.bottom)
        )
        return BlobTarget(center, Size(side, side), TuckedShare, side / 2)
    }

    private fun opened(radius: Float) = BlobTarget(menuFrame.center, menuFrame.size, 1f, radius)

    /** A push away from the button, stronger for taller menus. */
    private fun kick(base: Float): Float {
        val height = with(density) { menuFrame.height.toDp().value }
        val strength = ((height - 60f) / 140f).coerceIn(0.5f, 1f)
        val hangsDown = buttonFrame.center.y <= menuFrame.center.y
        return base * strength * if (hangsDown) 1f else -1f
    }

    private fun lensOn(isGrowing: Boolean) {
        val side = if (isGrowing) menuFrame.minDimension else buttonFrame.minDimension
        val strength = with(density) { (side.toDp().value / 250f).coerceAtMost(1f) }
        val menuHeight = with(density) { menuFrame.height.toDp().value }
        contentLens.springTo(LensDisplacement.px * strength, if (isGrowing) Eject else Absorb)
        contentBlur.springTo(ContentBlur.px, BlurIn)
        contentScale.springTo(lerp(1.65f, 1.2f, ((menuHeight - 215f) / 305f).coerceIn(0f, 1f)), BlurIn, Fraction)
        unionReach.springTo(UnionReach.px, UnionRise)
    }

    private fun lensOff(isGrowing: Boolean) {
        contentLens.springTo(0f, if (isGrowing) LensGrowReturn else LensShrinkReturn)
        contentBlur.springTo(0f, BlurOut)
        contentScale.springTo(1f, BlurOut, Fraction)
    }

    private fun Blob.moveTo(target: BlobTarget, response: Response) {
        x.springTo(target.center.x, response)
        y.springTo(target.center.y, response)
        width.springTo(target.size.width, response)
        height.springTo(target.size.height, response)
        scale.springTo(target.scale, response, Fraction)
        radius.springTo(target.radius, response)
    }

    /** Launched, not awaited, so a new target takes over with the speed already gained. */
    private fun Animatable<Float, AnimationVector1D>.springTo(
        target: Float,
        response: Response,
        threshold: Float = Pixel
    ) {
        scope.launch { animateTo(target, glassSpring(response.seconds * Speed, response.damping, threshold)) }
    }

    private fun runSteps(steps: suspend StepScope.() -> Unit) {
        schedule?.cancel()
        schedule = scope.launch {
            val durationScale = currentCoroutineContext()[MotionDurationScale]?.scaleFactor ?: 1f
            StepScope(durationScale).steps()
        }
    }

    /** Runs steps in order, each some seconds after the start, before [Speed]. */
    private class StepScope(private val durationScale: Float) {
        private var elapsed = 0f

        suspend fun after(seconds: Float, step: () -> Unit) {
            delay(((seconds - elapsed) * Speed * durationScale * 1_000).toLong().coerceAtLeast(0L))
            elapsed = seconds
            step()
        }
    }

    private suspend fun settle() {
        schedule?.join()
        snapshotFlow { channels.none { it.isRunning } }.first { it }
    }

    private val Dp.px: Float
        get() = with(density) { toPx() }

    private companion object {
        const val Pixel = 0.5f
        const val Fraction = 0.002f
    }
}
