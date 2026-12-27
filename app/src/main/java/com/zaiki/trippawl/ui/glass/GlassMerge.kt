package com.zaiki.trippawl.ui.glass

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.zaiki.trippawl.ui.theme.ZaikiThemeTokens
import kotlin.math.max
import org.intellij.lang.annotations.Language

/*
 * Buttons that flow together, after GlassGroupView in UiUi (https://github.com/ktiays/UiUi, MIT).
 * There, neighbouring controls share one outline: the smooth union of their shapes as they are drawn,
 * stretch included. Here they only do so around a pressed button, so at rest every button looks and
 * costs the same as before.
 */

/** Two buttons join once the gap between them is about half of this. */
private val MergeReach = 22.dp

private const val MaxMerged = 6

/** Group for controls that float over the page, which merge without sharing a parent. */
internal object FloatingControls

/**
 * What a button is made of, so that a neck between two buttons can continue both of them.
 *
 * @see rememberGlassSurface
 */
@Stable
class GlassSurface internal constructor(internal val group: Any?) {
    internal var shape by mutableStateOf<Shape>(RectangleShape)

    /** Start and end of a gradient that runs from the top left to the bottom right corner. */
    internal var fill by mutableStateOf<() -> List<Color>>({ listOf(Color.Transparent) })
    internal var rim by mutableStateOf(emptyList<Color>())

    internal var press: GlassPressState? = null
    internal var density = Density(1f)
    internal var coordinates: LayoutCoordinates? = null
    internal var cluster by mutableStateOf<GlassCluster?>(null)

    internal val fillStart: Color get() = fill().first()
    internal val fillEnd: Color get() = fill().last()

    /** While true a menu has grown out of the button and draws the surface. */
    internal var isTakenOver by mutableStateOf(false)

    /** While true the merged outline draws this button's rim, so the button must not. */
    internal val isMerging: Boolean
        get() = cluster?.shapes?.any { it.surface === this } == true
}

/** @param accent colour of the rim, or unspecified for clear glass. */
@Composable
internal fun rememberGlassSurface(
    shape: Shape,
    fill: () -> List<Color>,
    accent: Color = Color.Unspecified,
    group: Any? = null
): GlassSurface = rememberSurface(shape, fill, rimColors(ZaikiThemeTokens.colors.isDark, accent), group)

@Composable
fun rememberGlassSurface(
    shape: Shape,
    fill: List<Color>,
    accent: Color = Color.Unspecified,
    hasRim: Boolean = true
): GlassSurface {
    val rim = if (hasRim) rimColors(ZaikiThemeTokens.colors.isDark, accent) else List(3) { Color.Transparent }
    return rememberSurface(shape, { fill }, rim, group = null)
}

/** For a button with a [border] of one colour. */
@Composable
fun rememberOutlinedSurface(shape: Shape, fill: Color, border: Color): GlassSurface =
    rememberSurface(shape, { listOf(fill) }, listOf(border, border, border), group = null)

@Composable
private fun rememberSurface(shape: Shape, fill: () -> List<Color>, rim: List<Color>, group: Any?): GlassSurface =
    remember(group) { GlassSurface(group) }.also {
        it.shape = shape
        it.fill = fill
        it.rim = rim
    }

/** Draws the fill, rim and sheen of [surface] behind a button. */
@Composable
fun Modifier.glassSurface(surface: GlassSurface, sheenAlpha: Float = 0f): Modifier {
    val fill = surface.fill()
    val brush = if (fill.size == 1) SolidColor(fill.first()) else Brush.linearGradient(fill)
    return this
        .clip(surface.shape)
        .drawBehind { if (!surface.isTakenOver) drawRect(brush) }
        .surfaceEdge(surface, sheenAlpha)
}

/** Every button on screen that may merge. Only looked through when one is pressed. */
private object GlassNeighborhood {
    private val surfaces = mutableListOf<GlassSurface>()

    fun add(surface: GlassSurface) {
        surfaces += surface
    }

    fun remove(surface: GlassSurface) {
        surfaces -= surface
    }

    /** Puts [pressed] in one cluster with the buttons beside it. */
    fun gatherAround(pressed: GlassSurface) {
        val key = pressed.groupKey() ?: return
        val members = surfaces.filter { it === pressed || it.groupKey() == key }
        val cluster = members.firstNotNullOfOrNull { member -> member.cluster?.takeIf { it.isActive } }
            ?: GlassCluster()
        cluster.members = members
        members.forEach { it.cluster = cluster }
    }

    /** Buttons belong together when they sit in the same row, column or flow of buttons. */
    private fun GlassSurface.groupKey(): Any? {
        if (group != null) return group
        val own = coordinates?.takeIf { it.isAttached } ?: return null
        var parent = own.parentLayoutCoordinates
        // A box that only wraps one button is not the row it sits in.
        while (parent != null && parent.size == own.size) parent = parent.parentLayoutCoordinates
        return parent
    }
}

/** A button as it is drawn right now. */
internal class MergedShape(
    val surface: GlassSurface,
    val origin: Offset,
    val center: Offset,
    val scaleX: Float,
    val scaleY: Float,
    val size: Size,
    val radius: Float,
    val merge: Float
) {
    val bounds: Rect
        get() {
            val halfWidth = size.width * scaleX / 2
            val halfHeight = size.height * scaleY / 2
            return Rect(center.x - halfWidth, center.y - halfHeight, center.x + halfWidth, center.y + halfHeight)
        }
}

@Stable
internal class GlassCluster {
    var members by mutableStateOf(emptyList<GlassSurface>())

    val isActive: Boolean
        get() = members.any { it.merge > 0f }

    /** A pressed button and its neighbours within reach, or nothing when no button has company. */
    val shapes: List<MergedShape> by derivedStateOf {
        if (!isActive) return@derivedStateOf emptyList()
        val all = members.mapNotNull { it.currentShape() }
        val pressed = all.filter { it.merge > 0f }
        // The most pressed go last, because the shader merges each shape into those before it.
        all.filter { shape -> pressed.any { it.isNear(shape) } }
            .sortedBy { it.merge }
            .takeLast(MaxMerged)
            .takeIf { it.size > 1 }
            .orEmpty()
    }

    /** Draws the necks. Floating controls let the one in front do it, or it would cover them. */
    val leader: GlassSurface?
        get() = (shapes.lastOrNull { it.surface.press == null } ?: shapes.lastOrNull())?.surface

    private fun MergedShape.isNear(other: MergedShape): Boolean {
        val reach = with(surface.density) { MergeReach.toPx() }
        val gapX = max(other.bounds.left - bounds.right, bounds.left - other.bounds.right)
        val gapY = max(other.bounds.top - bounds.bottom, bounds.top - other.bounds.bottom)
        return max(gapX, gapY) < reach
    }

    private fun GlassSurface.currentShape(): MergedShape? {
        val placed = coordinates?.takeIf { it.isAttached } ?: return null
        val size = placed.size.toSize()
        if (size.minDimension <= 0f) return null
        val origin = placed.positionInRoot()
        val flex = press?.currentFlex(size) ?: DrawnFlex.Rest
        return MergedShape(
            surface = this,
            origin = origin,
            center = origin + Offset(size.width / 2, size.height / 2) + flex.shift,
            scaleX = flex.scaleX,
            scaleY = flex.scaleY,
            size = size,
            radius = cornerRadius(size),
            merge = merge
        )
    }

    private val GlassSurface.merge: Float
        get() = press?.merge ?: 0f

    private fun GlassSurface.cornerRadius(size: Size): Float {
        val outline = shape.createOutline(size, LayoutDirection.Ltr, density)
        return (outline as? Outline.Rounded)?.roundRect?.topLeftCornerRadius?.x ?: 0f
    }
}

@get:ChecksSdkIntAtLeast(api = Build.VERSION_CODES.TIRAMISU)
private val canMerge: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

/**
 * Lets this button flow together with the ones beside it while one of them is pressed. Goes outside
 * the layer that stretches the button. Leave out [press] for a control that never stretches itself.
 */
internal fun Modifier.glassMerge(surface: GlassSurface, press: GlassPressState? = null): Modifier =
    this then GlassMergeElement(surface, press)

private data class GlassMergeElement(
    val surface: GlassSurface,
    val press: GlassPressState?
) : ModifierNodeElement<GlassMergeNode>() {
    override fun create() = GlassMergeNode(surface, press)

    override fun update(node: GlassMergeNode) = node.update(surface, press)

    override fun InspectorInfo.inspectableProperties() {
        name = "glassMerge"
    }
}

private class GlassMergeNode(
    private var surface: GlassSurface,
    private var press: GlassPressState?
) : Modifier.Node(), DrawModifierNode, LayoutAwareModifierNode, CompositionLocalConsumerModifierNode {

    private var outline: Any? = null

    override fun onAttach() {
        if (!canMerge) return
        GlassNeighborhood.add(surface)
        connect()
    }

    override fun onDetach() {
        disconnect()
        GlassNeighborhood.remove(surface)
    }

    fun update(newSurface: GlassSurface, newPress: GlassPressState?) {
        if (newSurface === surface && newPress === press) return
        disconnect()
        GlassNeighborhood.remove(surface)
        newSurface.coordinates = surface.coordinates
        surface = newSurface
        press = newPress
        if (!canMerge) return
        GlassNeighborhood.add(surface)
        connect()
    }

    private fun connect() {
        surface.press = press
        press?.onPressed = { GlassNeighborhood.gatherAround(surface) }
    }

    private fun disconnect() {
        press?.onPressed = null
        surface.cluster = null
    }

    override fun onPlaced(coordinates: LayoutCoordinates) {
        surface.density = requireDensity()
        surface.coordinates = coordinates
    }

    override fun ContentDrawScope.draw() {
        val shapes = surface.cluster?.shapes.orEmpty()
        val own = shapes.indexOfFirst { it.surface === surface }
        if (own < 0 || !canMerge || !currentValueOf(LocalGlassAppearance).isGlassEnabled) {
            drawContent()
            return
        }
        val merged = outline as? MergedOutline ?: MergedOutline().also { outline = it }
        val origin = shapes[own].origin
        if (surface.cluster?.leader === surface) with(merged) { drawNecks(shapes, origin) }
        drawContent()
        with(merged) { drawRim(shapes, origin, own) }
    }
}

/** Draws what a set of [MergedShape]s has in common: the necks between them and one rim around all. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class MergedOutline {
    private val necks = RuntimeShader(MERGE_AGSL)
    private val rim = RuntimeShader(MERGE_AGSL)
    private val necksBrush = ShaderBrush(necks)
    private val rimBrush = ShaderBrush(rim)

    fun DrawScope.drawNecks(shapes: List<MergedShape>, origin: Offset) {
        necks.describe(shapes, origin, owner = -1, scope = this)
        val area = shapes.map { it.bounds }.reduce { all, next ->
            Rect(
                minOf(all.left, next.left), minOf(all.top, next.top),
                maxOf(all.right, next.right), maxOf(all.bottom, next.bottom)
            )
        }.translate(-origin)
        drawRect(brush = necksBrush, topLeft = area.topLeft, size = area.size)
    }

    fun DrawScope.drawRim(shapes: List<MergedShape>, origin: Offset, own: Int) {
        rim.describe(shapes, origin, owner = own, scope = this)
        val area = shapes[own].bounds.translate(-origin).inflate(1f)
        drawRect(brush = rimBrush, topLeft = area.topLeft, size = area.size)
    }

    private fun RuntimeShader.describe(shapes: List<MergedShape>, origin: Offset, owner: Int, scope: DrawScope) {
        val reach = with(scope) { MergeReach.toPx() }
        val frames = FloatArray(MaxMerged * 4) { 1f }
        val outlines = FloatArray(MaxMerged * 4) { 1f }
        shapes.forEachIndexed { index, shape ->
            val at = index * 4
            frames[at] = shape.center.x - origin.x
            frames[at + 1] = shape.center.y - origin.y
            frames[at + 2] = max(shape.scaleX, 0.01f)
            frames[at + 3] = max(shape.scaleY, 0.01f)
            outlines[at] = shape.size.width / 2
            outlines[at + 1] = shape.size.height / 2
            outlines[at + 2] = minOf(shape.radius, shape.size.minDimension / 2)
            outlines[at + 3] = reach * shape.merge.coerceIn(0f, 1f)
        }
        setFloatUniform("frames", frames)
        setFloatUniform("outlines", outlines)
        setFloatUniform("fillStarts", shapes.colors { it.fillStart })
        setFloatUniform("fillEnds", shapes.colors { it.fillEnd })
        setFloatUniform("rimStarts", shapes.colors { it.rim[0] })
        setFloatUniform("rimMiddles", shapes.colors { it.rim[1] })
        setFloatUniform("rimEnds", shapes.colors { it.rim[2] })
        setFloatUniform("count", shapes.size.toFloat())
        setFloatUniform("owner", owner.toFloat())
        setFloatUniform("rimWidth", with(scope) { RimWidth.toPx() })
    }

    private fun List<MergedShape>.colors(pick: (GlassSurface) -> Color): FloatArray {
        val values = FloatArray(MaxMerged * 4)
        forEachIndexed { index, shape -> pick(shape.surface).premultipliedInto(values, index * 4) }
        return values
    }
}

internal fun Color.premultipliedInto(values: FloatArray, at: Int) {
    values[at] = red * alpha
    values[at + 1] = green * alpha
    values[at + 2] = blue * alpha
    values[at + 3] = alpha
}

/**
 * Each shape is a rounded rectangle that may be stretched. `joined` is the distance to the smooth
 * union of all of them, which bridges a gap narrower than half the reach. Colours blend by the same
 * shares as the distances, so a neck runs from one button's colour into the other's.
 *
 * With `owner` below zero this paints the necks, which are whatever the union adds to the shapes.
 * Otherwise it paints the rim of that one shape, which disappears where a neck is attached.
 */
@Language("AGSL")
private const val MERGE_AGSL = """
uniform float4 frames[6];
uniform float4 outlines[6];
uniform float4 fillStarts[6];
uniform float4 fillEnds[6];
uniform float4 rimStarts[6];
uniform float4 rimMiddles[6];
uniform float4 rimEnds[6];
uniform float count;
uniform float owner;
uniform float rimWidth;

half4 main(float2 coord) {
    float joined = 100000.0;
    float nearest = 100000.0;
    float own = 100000.0;
    float4 fill = float4(0.0);
    float4 rim = float4(0.0);

    for (int i = 0; i < 6; i++) {
        if (float(i) < count) {
            float2 stretch = frames[i].zw;
            float2 halfSize = outlines[i].xy;
            float radius = outlines[i].z;
            float reach = outlines[i].w;

            float2 p = (coord - frames[i].xy) / stretch;
            float2 q = abs(p) - halfSize + radius;
            float inShape = min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - radius;
            float2 normal = q.x > q.y ? float2(1.0, 0.0) : float2(0.0, 1.0);
            if (q.x > 0.0 && q.y > 0.0) {
                normal = normalize(q);
            }
            float distance = inShape / length(normal / stretch);

            float along = clamp(dot(p + halfSize, halfSize) / (2.0 * dot(halfSize, halfSize)), 0.0, 1.0);
            float4 shapeFill = mix(fillStarts[i], fillEnds[i], along);
            float4 shapeRim = along < 0.5
                ? mix(rimStarts[i], rimMiddles[i], along * 2.0)
                : mix(rimMiddles[i], rimEnds[i], along * 2.0 - 1.0);

            float closeness = reach > 0.0 ? max(reach - abs(joined - distance), 0.0) / reach : 0.0;
            float blend = 0.5 * closeness * closeness;
            float share = distance < joined ? 1.0 - blend : blend;
            joined = min(joined, distance) - blend * reach * 0.5;
            fill = mix(fill, shapeFill, share);
            rim = mix(rim, shapeRim, share);

            nearest = min(nearest, distance);
            if (abs(float(i) - owner) < 0.5) {
                own = distance;
            }
        }
    }

    float inside = clamp(0.5 - joined, 0.0, 1.0);
    float band = clamp(joined + rimWidth + 0.5, 0.0, 1.0);
    if (owner >= 0.0) {
        return half4(rim * band * inside * clamp(0.5 - own, 0.0, 1.0));
    }
    float outside = clamp(nearest + 0.5, 0.0, 1.0);
    float4 neck = rim * band + fill * (1.0 - rim.a * band);
    return half4(neck * inside * outside);
}
"""
