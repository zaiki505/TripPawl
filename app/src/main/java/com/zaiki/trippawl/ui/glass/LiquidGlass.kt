package com.zaiki.trippawl.ui.glass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.zaiki.trippawl.ui.theme.ZaikiThemeTokens
import kotlin.math.ceil

/**
 * How one kind of surface responds to the clear-to-frosted preference.
 *
 * Each pair runs from fully clear to fully frosted. Controls with a few words on them go almost
 * fully clear, with just enough blur that a word behind them never reads as one of theirs. A sheet
 * full of text needs more of both.
 *
 * @param lensDepth how far the bent rim reaches inwards, as a fraction of the shorter side.
 * @param lensDistance how far the rim displaces what is behind it, as a fraction of the shorter side.
 * @param solidAlpha tint used when the device cannot blur or the user asked for less transparency.
 */
@Immutable
data class GlassMaterial(
    val clearBlur: Dp,
    val frostedBlur: Dp,
    val clearTint: Float,
    val frostedTint: Float,
    val lensDepth: Float = 0.25f,
    val lensDistance: Float = 0.5f,
    val dispersion: Float = 0f,
    val solidAlpha: Float = 0.97f
) {
    internal fun tintAlpha(appearance: GlassAppearance): Float =
        if (appearance.isGlassEnabled) lerp(clearTint, frostedTint, appearance.frosting) else solidAlpha
}

object GlassMaterials {
    val Bar = GlassMaterial(
        clearBlur = 3.dp, frostedBlur = 26.dp, clearTint = 0.2f, frostedTint = 0.84f,
        lensDepth = 0.2f, lensDistance = 0.35f, dispersion = 0.04f
    )
    val FloatingAction = GlassMaterial(
        clearBlur = 0.dp, frostedBlur = 14.dp, clearTint = 0.8f, frostedTint = 0.92f
    )
    val FloatingControl = GlassMaterial(
        clearBlur = 2.dp, frostedBlur = 18.dp, clearTint = 0.2f, frostedTint = 0.85f
    )

    /** Sheets, dialogs and menus. Mostly text, so they stay well tinted even at their clearest. */
    val Sheet = GlassMaterial(
        clearBlur = 16.dp, frostedBlur = 40.dp, clearTint = 0.8f, frostedTint = 0.97f
    )

    /**
     * A thin tint straight over the aurora, used without a backdrop. The aurora is already painted
     * behind every card and is too smooth for a bend to show, while a lens per card costs about
     * 10 ms per scrolled frame.
     */
    val Card = GlassMaterial(
        clearBlur = 0.dp, frostedBlur = 0.dp, clearTint = 0.03f, frostedTint = 0.44f, solidAlpha = 0.44f
    )
    val CardLight = Card.copy(clearTint = 0.15f, frostedTint = 0.86f, solidAlpha = 0.86f)

    /** The clear lens a moving control lifts into while a finger holds it. */
    val Lens = GlassMaterial(
        clearBlur = 0.dp, frostedBlur = 0.dp, clearTint = 0.05f, frostedTint = 0.05f,
        lensDepth = 0.2f, lensDistance = 0.22f, dispersion = 0.05f, solidAlpha = 0.3f
    )
}

internal val MaxLensDepth = 20.dp
internal val MaxLensDistance = 60.dp

/** Blur wide enough to hide that the backdrop behind it was rendered at [ReducedScale]. */
private val ReducedScaleBlur = 6.dp
private const val ReducedScale = 0.4f

/** Share of the milky top sheen that is left on fully clear glass. */
internal const val ClearSheen = 0.3f

/**
 * Draws a glass surface behind this content: the [backdrop] blurred and bent at the rim, a [tint]
 * whose strength follows the user's preference, and a rim that catches light from the top left.
 *
 * With a null [backdrop] only the tint and rim are drawn. That is what glass nested in glass should
 * use, because a second lens on top of the first only looks muddy.
 *
 * @param surface set for a control that can merge with another, which then draws the rim for both.
 */
@Composable
fun Modifier.liquidGlass(
    backdrop: GlassBackdrop?,
    shape: Shape,
    material: GlassMaterial,
    tint: Color,
    accent: Color = Color.Unspecified,
    surface: GlassSurface? = null
): Modifier = this then LiquidGlassElement(
    backdrop = backdrop,
    shape = shape,
    material = material,
    tint = tint,
    accent = accent,
    surface = surface,
    isDark = ZaikiThemeTokens.colors.isDark,
    appearance = LocalGlassAppearance.current
)

/**
 * The rim and sheen of glass without a lens, for small controls that already sit on a glass card.
 */
@Composable
fun Modifier.glassEdge(shape: Shape, accent: Color = Color.Unspecified): Modifier {
    val isDark = ZaikiThemeTokens.colors.isDark
    return edge(shape, rimColors(isDark, accent), sheenAlpha(isDark, accent)) { true }
}

/** The same for a button that can merge with others, which then draw one rim together. */
@Composable
internal fun Modifier.surfaceEdge(surface: GlassSurface, sheenAlpha: Float): Modifier =
    edge(surface.shape, surface.rim, sheenAlpha) { !surface.isMerging && !surface.isTakenOver }

private fun Modifier.edge(
    shape: Shape,
    rimColors: List<Color>,
    sheenAlpha: Float,
    hasRim: () -> Boolean
): Modifier = drawWithCache {
    val path = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
    val rim = diagonal(size, rimColors)
    val sheen = sheenBrush(size, sheenAlpha)
    onDrawWithContent {
        clipPath(path) { drawRect(sheen) }
        drawContent()
        if (hasRim()) drawRim(path, rim)
    }
}

/** Draws a shadow around the shape but never inside it, where see-through glass would reveal it. */
fun Modifier.outerShadow(
    elevation: Dp,
    shape: Shape,
    ambientColor: Color,
    spotColor: Color
): Modifier = this
    .drawWithCache {
        val path = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
        onDrawWithContent {
            clipPath(path, ClipOp.Difference) { this@onDrawWithContent.drawContent() }
        }
    }
    .shadow(elevation, shape, clip = false, ambientColor = ambientColor, spotColor = spotColor)

private data class LiquidGlassElement(
    val backdrop: GlassBackdrop?,
    val shape: Shape,
    val material: GlassMaterial,
    val tint: Color,
    val accent: Color,
    val surface: GlassSurface?,
    val isDark: Boolean,
    val appearance: GlassAppearance
) : ModifierNodeElement<LiquidGlassNode>() {
    override fun create() = LiquidGlassNode(this)

    override fun update(node: LiquidGlassNode) = node.update(this)

    override fun InspectorInfo.inspectableProperties() {
        name = "liquidGlass"
        properties["material"] = material
        properties["shape"] = shape
        properties["tint"] = tint
    }
}

private class LiquidGlassNode(
    private var spec: LiquidGlassElement
) : Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {

    private var layer: GraphicsLayer? = null
    private val lens = GlassLensEffect()
    private var originOnScreen = Offset.Zero

    private var cachedSize = Size.Unspecified
    private var cachedDirection: LayoutDirection? = null
    private var outline: Outline = Outline.Rectangle(Rect.Zero)
    private val path = Path()
    private var rim: Brush? = null
    private var sheen: Brush? = null

    fun update(newSpec: LiquidGlassElement) {
        spec = newSpec
        cachedSize = Size.Unspecified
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
        if (size.minDimension <= 0f) {
            drawContent()
            return
        }
        prepareShape()

        val material = spec.material
        val frosting = spec.appearance.frosting
        val isGlass = spec.appearance.isGlassEnabled

        clipPath(path) {
            if (isGlass) drawBackdrop(material, frosting)
            drawRect(spec.tint.copy(alpha = material.tintAlpha(spec.appearance)))
            sheen?.let { drawRect(it, alpha = if (isGlass) lerp(ClearSheen, 1f, frosting) else 1f) }
        }
        drawContent()
        if (spec.surface?.isMerging != true) rim?.let { drawRim(path, it) }
    }

    private fun DrawScope.drawBackdrop(material: GlassMaterial, frosting: Float) {
        val sources = spec.backdrop?.sources ?: return
        val target = layer ?: return
        // Only read so that a new version draws this surface again.
        spec.appearance.backdropVersion
        val blurRadius = lerp(material.clearBlur.toPx(), material.frostedBlur.toPx(), frosting)
        val renderScale = if (blurRadius >= ReducedScaleBlur.toPx()) ReducedScale else 1f
        val renderSize = IntSize(
            ceil(size.width * renderScale).toInt(),
            ceil(size.height * renderScale).toInt()
        )

        target.record(renderSize) {
            scale(renderScale, pivot = Offset.Zero) {
                sources.forEach { source ->
                    val offset = source.originOnScreen - originOnScreen
                    translate(offset.x, offset.y) { drawLayer(source.layer) }
                }
            }
        }
        target.renderEffect = lens.get(lensParams(material, blurRadius, renderScale))
        scale(1f / renderScale, pivot = Offset.Zero) { drawLayer(target) }
    }

    private fun DrawScope.lensParams(
        material: GlassMaterial,
        blurRadius: Float,
        renderScale: Float
    ): GlassLensParams {
        val shortSide = size.minDimension
        val rounded = (outline as? Outline.Rounded)?.roundRect
        return GlassLensParams(
            size = size * renderScale,
            topLeft = (rounded?.topLeftCornerRadius?.x ?: 0f) * renderScale,
            topRight = (rounded?.topRightCornerRadius?.x ?: 0f) * renderScale,
            bottomRight = (rounded?.bottomRightCornerRadius?.x ?: 0f) * renderScale,
            bottomLeft = (rounded?.bottomLeftCornerRadius?.x ?: 0f) * renderScale,
            blurRadius = blurRadius * renderScale,
            depth = (shortSide * material.lensDepth).coerceAtMost(MaxLensDepth.toPx()) * renderScale,
            distance = (shortSide * material.lensDistance).coerceAtMost(MaxLensDistance.toPx()) * renderScale,
            dispersion = material.dispersion
        )
    }

    private fun ContentDrawScope.prepareShape() {
        if (size == cachedSize && layoutDirection == cachedDirection) return
        cachedSize = size
        cachedDirection = layoutDirection
        outline = spec.shape.createOutline(size, layoutDirection, this)
        path.rewind()
        path.addOutline(outline)
        rim = diagonal(size, rimColors(spec.isDark, spec.accent))
        sheen = sheenBrush(size, sheenAlpha(spec.isDark, spec.accent))
    }
}

/** Bright where light enters at the top left, almost gone midway, and lit again where it leaves. */
internal fun rimColors(isDark: Boolean, accent: Color): List<Color> = when {
    accent != Color.Unspecified -> listOf(
        accent.copy(alpha = 0.85f),
        accent.copy(alpha = 0.28f),
        accent.copy(alpha = 0.55f)
    )
    isDark -> listOf(
        Color.White.copy(alpha = 0.40f),
        Color.White.copy(alpha = 0.07f),
        Color.White.copy(alpha = 0.20f)
    )
    else -> listOf(
        Color.White,
        Color.Black.copy(alpha = 0.10f),
        Color.Black.copy(alpha = 0.16f)
    )
}

private fun diagonal(size: Size, colors: List<Color>): Brush =
    Brush.linearGradient(colors, start = Offset.Zero, end = Offset(size.width, size.height))

/** Strong only on neutral light glass. On coloured glass it would wash out the white label. */
internal fun sheenAlpha(isDark: Boolean, accent: Color): Float =
    if (!isDark && accent == Color.Unspecified) 0.35f else 0.07f

/** How far down a surface its sheen reaches. */
private const val SheenReach = 0.55f

private fun sheenBrush(size: Size, alpha: Float): Brush = Brush.verticalGradient(
    colors = listOf(Color.White.copy(alpha = alpha), Color.White.copy(alpha = 0f)),
    endY = size.height * SheenReach
)

internal val RimWidth = 1.1.dp

/** Clipped to the shape, so only the inner half of the stroke shows and the edge stays crisp. */
private fun DrawScope.drawRim(path: Path, brush: Brush) {
    clipPath(path) {
        drawPath(path = path, brush = brush, style = Stroke(width = RimWidth.toPx() * 2))
    }
}
