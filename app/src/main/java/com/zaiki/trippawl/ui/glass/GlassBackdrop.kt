package com.zaiki.trippawl.ui.glass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import com.zaiki.trippawl.domain.model.PricingSettings

/**
 * Content recorded with [glassSource] so that glass above it can bend it.
 *
 * Positions are kept in screen space, not root space: bottom sheets and dialogs live in their own
 * window, so the screen is the only coordinate system they share with the content behind them.
 */
@Stable
class GlassSource internal constructor(internal val layer: GraphicsLayer) {
    internal var originOnScreen by mutableStateOf(Offset.Zero)
}

/**
 * Everything a glass surface sees through itself, ordered back to front.
 *
 * A surface must never be drawn inside one of its own sources, because it would then record itself.
 */
@Immutable
data class GlassBackdrop(val sources: List<GlassSource>)

/** Stacks [source] in front of this backdrop. */
operator fun GlassBackdrop?.plus(source: GlassSource): GlassBackdrop =
    GlassBackdrop(this?.sources.orEmpty() + source)

@Composable
fun rememberGlassSource(): GlassSource {
    val layer = rememberGraphicsLayer()
    return remember(layer) { GlassSource(layer) }
}

/**
 * How the user wants glass to look. Read while drawing, so dragging the Settings slider redraws
 * glass without recomposing any screen.
 */
@Stable
class GlassAppearance(initialFrost: Float = PricingSettings.DEFAULT_GLASS_FROST) {
    /** 0 is clear, 1 is fully frosted. */
    var frost by mutableFloatStateOf(initialFrost)

    /**
     * [frost] eased so that most of the frosting is gone well before the clear end, instead of only
     * at the last pixel of the slider. Surfaces should use this rather than [frost].
     */
    val frosting: Float
        get() {
            val clarity = 1f - frost.coerceIn(0f, 1f)
            return 1f - clarity * clarity
        }

    /** Replaces glass with a near-solid surface when the system asks for high contrast text. */
    var reduceTransparency by mutableStateOf(false)

    /** False when surfaces fall back to a plain tint instead of showing what is behind them. */
    val isGlassEnabled: Boolean
        get() = GlassLensEffect.isSupported && !reduceTransparency

    /** Changes when glass has to look at its backdrop again. Surfaces read it while drawing. */
    internal var backdropVersion by mutableIntStateOf(0)
        private set

    /**
     * Keeps glass in step with [pageColor] while the theme fades from one to the other.
     *
     * A sheet has its own window and can draw before the page behind it is repainted, which would
     * leave the old theme showing through until something else moved.
     */
    suspend fun followPageColor(pageColor: () -> Color) {
        snapshotFlow(pageColor).collect {
            repeat(FramesUntilRepainted) { withFrameNanos {} }
            backdropVersion++
        }
    }
}

/** One frame to compose a new page color and one for every window to draw it. */
private const val FramesUntilRepainted = 2

val LocalGlassAppearance = staticCompositionLocalOf { GlassAppearance() }

/** The aurora alone, for controls that are part of the screen and so cannot sample all of it. */
val LocalAuroraBackdrop = compositionLocalOf<GlassBackdrop?> { null }

/** The whole screen. Only for surfaces outside it: the navigation bar, sheets, dialogs and menus. */
val LocalScreenBackdrop = compositionLocalOf<GlassBackdrop?> { null }

/** Records this content into [source] and draws it unchanged. */
fun Modifier.glassSource(source: GlassSource): Modifier = this then GlassSourceElement(source)

private data class GlassSourceElement(
    val source: GlassSource
) : ModifierNodeElement<GlassSourceNode>() {
    override fun create() = GlassSourceNode(source)

    override fun update(node: GlassSourceNode) {
        node.source = source
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "glassSource"
    }
}

private class GlassSourceNode(
    var source: GlassSource
) : Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        source.originOnScreen = coordinates.positionOnScreen()
    }

    override fun ContentDrawScope.draw() {
        source.layer.record { this@draw.drawContent() }
        drawLayer(source.layer)
    }
}
