package com.zaiki.trippawl.ui.glass

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.ceil

private val EdgeHeight = 32.dp
private val MaxBlur = 10.dp

/**
 * Puts the words in a focused field clear of the blur, while its frame may touch it. Forms need at
 * least this much padding at the end, or their last field can never get there, and then it is not
 * lifted above the keyboard either.
 */
private val FocusMargin = 24.dp

/** Shadows reach past the sides of a scrolling area, so its edges have to as well. */
private val SideRoom = 24.dp

private const val RenderScale = 0.5f

/**
 * Blurs content away where it scrolls out of view inside a sheet or dialog, instead of cutting it off
 * in a straight line. A side with nothing hidden stays sharp, so the first and last item are always
 * readable. Goes before the `verticalScroll` it belongs to.
 *
 * Whole pages use [ScrollEdge], which can blur everything behind it at once.
 */
fun Modifier.blurredScrollEdges(state: ScrollState): Modifier =
    this then BlurredScrollEdgesElement(ColumnOverflow(state))

/** The same for a lazy list, as the last modifier of the list itself. */
fun Modifier.blurredScrollEdges(state: LazyListState): Modifier =
    this then BlurredScrollEdgesElement(ListOverflow(state))

/**
 * Keeps the text field being typed in clear of the blurred edges. Goes around a scrolling form, inside
 * any pager, because a pager would take the extra room as a reason to turn the page.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun KeepFocusOffScrollEdges(content: @Composable () -> Unit) {
    val margin = with(LocalDensity.current) { FocusMargin.toPx() }
    val spec = remember(margin) { ClearOfEdgesSpec(margin) }
    CompositionLocalProvider(LocalBringIntoViewSpec provides spec, content = content)
}

/** The usual scrolling to a focused item, as if the area ended [margin] pixels early on both sides. */
@OptIn(ExperimentalFoundationApi::class)
private class ClearOfEdgesSpec(private val margin: Float) : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val edge = margin.coerceAtMost(containerSize / 3)
        return super.calculateScrollDistance(offset - edge, size, containerSize - edge * 2)
    }
}

/** How many pixels are hidden past each end. Only has to be exact close to that end. */
private interface Overflow {
    val above: Float
    val below: Float
}

private data class ColumnOverflow(private val state: ScrollState) : Overflow {
    override val above get() = state.value.toFloat()
    override val below get() = (state.maxValue - state.value).toFloat()
}

private data class ListOverflow(private val state: LazyListState) : Overflow {
    override val above: Float
        get() = if (state.firstVisibleItemIndex > 0) Float.MAX_VALUE else state.firstVisibleItemScrollOffset.toFloat()

    override val below: Float
        get() {
            val info = state.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull() ?: return 0f
            if (last.index < info.totalItemsCount - 1) return Float.MAX_VALUE
            return (last.offset + last.size + info.afterContentPadding - info.viewportEndOffset).toFloat()
        }
}

private data class BlurredScrollEdgesElement(
    val overflow: Overflow
) : ModifierNodeElement<BlurredScrollEdgesNode>() {
    override fun create() = BlurredScrollEdgesNode(overflow)

    override fun update(node: BlurredScrollEdgesNode) {
        node.overflow = overflow
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "blurredScrollEdges"
    }
}

private class BlurredScrollEdgesNode(
    var overflow: Overflow
) : Modifier.Node(), DrawModifierNode, CompositionLocalConsumerModifierNode {

    private var content: GraphicsLayer? = null
    private var top: EdgeStrip? = null
    private var bottom: EdgeStrip? = null

    override fun onAttach() {
        val graphics = requireGraphicsContext()
        content = graphics.createGraphicsLayer()
        top = EdgeStrip(ScrollEdgeSide.Top, graphics.createGraphicsLayer())
        bottom = EdgeStrip(ScrollEdgeSide.Bottom, graphics.createGraphicsLayer())
    }

    override fun onDetach() {
        val graphics = requireGraphicsContext()
        listOfNotNull(content, top?.layer, bottom?.layer).forEach(graphics::releaseGraphicsLayer)
        content = null
        top = null
        bottom = null
    }

    override fun ContentDrawScope.draw() {
        val contentLayer = content
        val edgeHeight = EdgeHeight.toPx().coerceAtMost(size.height / 3)
        // The edge grows with the first bit of scrolling, so it never pops in.
        val above = if (edgeHeight > 0f) (overflow.above / edgeHeight).coerceIn(0f, 1f) else 0f
        val below = if (edgeHeight > 0f) (overflow.below / edgeHeight).coerceIn(0f, 1f) else 0f
        if (contentLayer == null || (above == 0f && below == 0f)) {
            drawContent()
            return
        }

        contentLayer.record { this@draw.drawContent() }
        val sideRoom = SideRoom.toPx()
        clipRect(
            left = -sideRoom,
            top = if (above > 0f) edgeHeight else -sideRoom,
            right = size.width + sideRoom,
            bottom = if (below > 0f) size.height - edgeHeight else size.height + sideRoom
        ) {
            drawLayer(contentLayer)
        }
        val canBlur = currentValueOf(LocalGlassAppearance).isGlassEnabled
        if (above > 0f) top?.run { draw(contentLayer, edgeHeight, above, canBlur) }
        if (below > 0f) bottom?.run { draw(contentLayer, edgeHeight, below, canBlur) }
    }
}

/** One end of the scrolling area, drawn again from [layer] with the blur on it. */
private class EdgeStrip(private val side: ScrollEdgeSide, val layer: GraphicsLayer) {
    private var blur: RenderEffect? = null
    private var blurKey: Pair<Size, Float>? = null

    init {
        layer.compositingStrategy = CompositingStrategy.Offscreen
    }

    fun DrawScope.draw(content: GraphicsLayer, height: Float, strength: Float, canBlur: Boolean) {
        val isBlurred = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && canBlur
        val renderScale = if (isBlurred) RenderScale else 1f
        val sideRoom = SideRoom.toPx()
        val y = if (side == ScrollEdgeSide.Top) 0f else size.height - height
        val stripSize = Size(size.width + sideRoom * 2, height)
        val renderSize = IntSize(
            ceil(stripSize.width * renderScale).toInt(),
            ceil(stripSize.height * renderScale).toInt()
        )

        layer.record(renderSize) {
            scale(renderScale, pivot = Offset.Zero) {
                translate(sideRoom, -y) { drawLayer(content) }
                if (!isBlurred) drawFade(stripSize, strength)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            layer.renderEffect = if (isBlurred) blurFor(stripSize * renderScale, strength, MaxBlur.toPx() * renderScale) else null
        }
        // The effect paints past its own strip by repeating the outermost pixels, hence the clip.
        clipRect(left = -sideRoom, top = y, right = size.width + sideRoom, bottom = y + height) {
            translate(-sideRoom, y) {
                scale(1f / renderScale, pivot = Offset.Zero) { drawLayer(layer) }
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun blurFor(renderSize: Size, strength: Float, maxRadius: Float): RenderEffect? {
        val key = renderSize to strength
        if (key != blurKey) {
            blurKey = key
            blur = progressiveBlur(renderSize, maxRadius * strength, side, fadeOut = strength)
        }
        return blur
    }

    /** For devices without shaders: the content only fades. */
    private fun DrawScope.drawFade(stripSize: Size, strength: Float) {
        val edge = Color.Black.copy(alpha = 1f - strength)
        drawRect(
            brush = Brush.verticalGradient(
                colors = if (side == ScrollEdgeSide.Top) listOf(edge, Color.Black) else listOf(Color.Black, edge),
                startY = 0f,
                endY = stripSize.height
            ),
            size = stripSize,
            blendMode = BlendMode.DstIn
        )
    }
}
