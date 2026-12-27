package com.zaiki.trippawl.ui.glass

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.zaiki.trippawl.ui.theme.ZaikiThemeTokens
import kotlin.math.ceil

private val MaxBlur = 22.dp

/** The blur hides the lower resolution, and where it is weakest the sharp page still shows through. */
private const val RenderScale = 1f / 3f

private const val ClearTint = 0.4f
private const val FrostedTint = 0.75f
private const val SolidTint = 0.97f

/** Without blur the color alone has to hide the page, so it is full before it reaches the clock. */
private const val SolidTintFullAt = 0.45f

/**
 * Softens content as it scrolls off [side] of the screen: sharp at the inner end, and more blurred
 * the closer it gets to the edge.
 *
 * Without shaders (before Android 13), or when the user asked for less transparency, the content
 * fades into the page color instead.
 */
@Composable
fun ScrollEdge(
    backdrop: GlassBackdrop,
    side: ScrollEdgeSide,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.then(
            ScrollEdgeElement(
                backdrop = backdrop,
                side = side,
                pageColor = ZaikiThemeTokens.colors.bgPage,
                appearance = LocalGlassAppearance.current
            )
        )
    )
}

private data class ScrollEdgeElement(
    val backdrop: GlassBackdrop,
    val side: ScrollEdgeSide,
    val pageColor: Color,
    val appearance: GlassAppearance
) : ModifierNodeElement<ScrollEdgeNode>() {
    override fun create() = ScrollEdgeNode(this)

    override fun update(node: ScrollEdgeNode) = node.update(this)

    override fun InspectorInfo.inspectableProperties() {
        name = "scrollEdge"
        properties["side"] = side
    }
}

private class ScrollEdgeNode(
    private var spec: ScrollEdgeElement
) : Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {

    private var layer: GraphicsLayer? = null
    private var originOnScreen = Offset.Zero

    private var blur: RenderEffect? = null
    private var blurSize = Size.Unspecified

    fun update(newSpec: ScrollEdgeElement) {
        if (newSpec.side != spec.side) blurSize = Size.Unspecified
        spec = newSpec
        invalidateDraw()
    }

    override fun onAttach() {
        layer = requireGraphicsContext().createGraphicsLayer()
    }

    override fun onDetach() {
        layer?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
        layer = null
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        val position = coordinates.positionOnScreen()
        if (position != originOnScreen) {
            originOnScreen = position
            invalidateDraw()
        }
    }

    override fun ContentDrawScope.draw() {
        if (size.minDimension > 0f) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && spec.appearance.isGlassEnabled) {
                drawBlurredBackdrop()
                drawTint(lerp(ClearTint, FrostedTint, spec.appearance.frosting), fullAt = 1f)
            } else {
                drawTint(SolidTint, fullAt = SolidTintFullAt)
            }
        }
        drawContent()
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun DrawScope.drawBlurredBackdrop() {
        val target = layer ?: return
        val renderSize = IntSize(ceil(size.width * RenderScale).toInt(), ceil(size.height * RenderScale).toInt())
        target.record(renderSize) {
            scale(RenderScale, pivot = Offset.Zero) {
                spec.backdrop.sources.forEach { source ->
                    val offset = source.originOnScreen - originOnScreen
                    translate(offset.x, offset.y) { drawLayer(source.layer) }
                }
            }
        }
        val scaledSize = size * RenderScale
        if (scaledSize != blurSize) {
            blurSize = scaledSize
            blur = progressiveBlur(scaledSize, maxRadius = MaxBlur.toPx() * RenderScale, side = spec.side, fadeIn = 1f)
        }
        target.renderEffect = blur
        scale(1f / RenderScale, pivot = Offset.Zero) { drawLayer(target) }
    }

    /**
     * Keeps the clock and the gesture bar readable over whatever scrolls beneath them. Reaches full
     * strength at [fullAt], measured from the inner end (0) to the screen edge (1).
     */
    private fun DrawScope.drawTint(alpha: Float, fullAt: Float) {
        val isTop = spec.side == ScrollEdgeSide.Top
        val inner = if (isTop) size.height else 0f
        val edge = size.height - inner
        drawRect(
            Brush.verticalGradient(
                0f to spec.pageColor.copy(alpha = 0f),
                fullAt to spec.pageColor.copy(alpha = alpha),
                startY = inner,
                endY = edge
            )
        )
    }
}
