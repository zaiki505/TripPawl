package com.zaiki.trippawl.ui.glass

import android.graphics.RenderEffect as PlatformRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.view.WindowManager
import androidx.annotation.RequiresApi
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.zaiki.trippawl.ui.theme.ZaikiRadii
import com.zaiki.trippawl.ui.theme.ZaikiThemeTokens
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt
import org.intellij.lang.annotations.Language

/** The button a menu grows out of. It disappears into the menu and comes back when that closes. */
@Stable
class GlassMenuSource internal constructor(internal val surface: GlassSurface, internal val layer: GraphicsLayer) {
    internal var bounds by mutableStateOf(Rect.Zero)

    /** True while the menu draws the button instead. Its colour then dyes the glass of the menu. */
    internal var isTakenOver: Boolean
        get() = surface.isTakenOver
        set(value) {
            surface.isTakenOver = value
        }
}

@Composable
fun rememberGlassMenuSource(surface: GlassSurface): GlassMenuSource {
    val layer = rememberGraphicsLayer()
    return remember(surface, layer) { GlassMenuSource(surface, layer) }
}

/** Marks the button that a [ZaikiGlassDropdownMenu] grows out of. Goes outside everything it draws. */
fun Modifier.glassMenuSource(source: GlassMenuSource): Modifier = this
    .onGloballyPositioned { source.bounds = Rect(it.positionOnScreen(), it.size.toSize()) }
    .drawWithContent {
        source.layer.record { this@drawWithContent.drawContent() }
        if (!source.isTakenOver) drawLayer(source.layer)
    }

/** Smallest gap between a menu and the edge of the screen. */
private val ScreenMargin = 8.dp

/** A button this close to the middle, as a share of the width, gets its menu centred on it. */
private const val CenterZone = 0.05f

/** Room around the menu for its overshoot. */
private val OvershootRoom = 56.dp

/**
 * Menu that flows out of its button and back into it. It covers the button, hangs down from the upper
 * half of the screen and stands up from the lower half, as in UiUi.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
internal fun LiquidMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    source: GlassMenuSource,
    content: @Composable ColumnScope.() -> Unit
) {
    var isShown by remember { mutableStateOf(false) }
    if (expanded && !isShown) isShown = true
    if (!isShown) return

    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    // The menu has a window of its own, which is not told about the bars and the keyboard.
    val insets = WindowInsets.safeDrawing
    val margins = with(density) {
        val gap = ScreenMargin.roundToPx()
        IntRect(
            left = insets.getLeft(density, direction) + gap,
            top = insets.getTop(density) + gap,
            right = insets.getRight(density, direction) + gap,
            bottom = insets.getBottom(density) + gap
        )
    }

    Popup(
        popupPositionProvider = CoverScreen,
        onDismissRequest = onDismissRequest,
        properties = menuWindow(isOpen = expanded)
    ) {
        LiquidMenuContent(
            expanded = expanded,
            source = source,
            margins = margins,
            onDismissRequest = onDismissRequest,
            onClosed = { isShown = false },
            content = content
        )
    }
}

private object CoverScreen : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ) = IntOffset.Zero
}

/** A closing menu lets touches through, so the page can be used before the last ripple has settled. */
private fun menuWindow(isOpen: Boolean): PopupProperties {
    val whileClosing = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
    return PopupProperties(
        flags = WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or if (isOpen) 0 else whileClosing,
        dismissOnBackPress = true,
        dismissOnClickOutside = false
    )
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun LiquidMenuContent(
    expanded: Boolean,
    source: GlassMenuSource,
    margins: IntRect,
    onDismissRequest: () -> Unit,
    onClosed: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = ZaikiThemeTokens.colors
    val density = LocalDensity.current
    val appearance = LocalGlassAppearance.current
    val backdrop = LocalScreenBackdrop.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val currentOnDismiss by rememberUpdatedState(onDismissRequest)
    val currentOnClosed by rememberUpdatedState(onClosed)

    val menuLayer = rememberGraphicsLayer()
    val morph = remember(scope, density) { LiquidMenuMorph(scope, density) }
    val painter = rememberLiquidMenuPainter(menuLayer)
    var windowOrigin by remember { mutableStateOf<Offset?>(null) }
    var menuFrame by remember { mutableStateOf<Rect?>(null) }

    fun sourceFrame() = source.bounds.translate(-(windowOrigin ?: Offset.Zero))
    fun sourceRadius() = with(density) {
        val outline = source.surface.shape.createOutline(source.bounds.size, LayoutDirection.Ltr, this)
        (outline as? Outline.Rounded)?.roundRect?.topLeftCornerRadius?.x ?: 0f
    }

    DisposableEffect(source) { onDispose { source.isTakenOver = false } }

    val isPlaced = menuFrame != null
    LaunchedEffect(expanded, isPlaced) {
        val menu = menuFrame ?: return@LaunchedEffect
        if (expanded) {
            morph.setMenu(menu, menuRadius(density))
            if (!source.isTakenOver) {
                morph.startAt(sourceFrame(), sourceRadius())
                // Its window has to be on screen before the button can disappear into it.
                repeat(FramesUntilShown) { withFrameNanos { } }
                source.isTakenOver = true
            }
            morph.open(sourceFrame(), sourceRadius())
        } else {
            morph.close(::sourceFrame, ::sourceRadius)
            source.isTakenOver = false
            repeat(FramesUntilShown) { withFrameNanos { } }
            currentOnClosed()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { windowOrigin = it.positionOnScreen() }
            .pointerInput(Unit) { detectTapGestures { currentOnDismiss() } }
            .drawWithContent {
                // The menu only records itself here. The painter then draws it through the glass.
                drawContent()
                with(painter) {
                    if (source.isTakenOver) {
                        draw(
                            morph = morph,
                            source = source,
                            backdrop = backdrop,
                            windowOrigin = windowOrigin ?: Offset.Zero,
                            appearance = appearance,
                            tint = colors.sheetBg,
                            isDark = colors.isDark
                        )
                    } else {
                        holdButton(source)
                    }
                }
            }
    ) {
        Column(
            modifier = Modifier
                .layout { measurable, constraints ->
                    val room = IntSize(
                        constraints.maxWidth - margins.left - margins.right,
                        constraints.maxHeight - margins.top - margins.bottom
                    )
                    val menu = measurable.measure(
                        constraints.copy(
                            minWidth = 0,
                            minHeight = 0,
                            maxWidth = room.width.coerceAtLeast(0),
                            maxHeight = room.height.coerceAtLeast(0)
                        )
                    )
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        if (windowOrigin == null) return@layout
                        val frame = menuFrame(
                            source = sourceFrame(),
                            menu = IntSize(menu.width, menu.height),
                            window = IntSize(constraints.maxWidth, constraints.maxHeight),
                            margins = margins
                        )
                        // It keeps its place while closing, wherever the button goes meanwhile.
                        val place = menuFrame?.takeIf { it.size == frame.size } ?: frame
                        menuFrame = place
                        menu.place(place.left.roundToInt(), place.top.roundToInt())
                    }
                }
                .drawWithContent { menuLayer.record { this@drawWithContent.drawContent() } }
                .pointerInput(Unit) { detectTapGestures { } }
                .blurredScrollEdges(scrollState)
                .width(IntrinsicSize.Max)
                .verticalScroll(scrollState)
                .padding(vertical = 8.dp),
            content = content
        )
    }
}

private const val FramesUntilShown = 2

private fun menuRadius(density: Density): Float {
    val outline = ZaikiRadii.Card.createOutline(Size(1_000f, 1_000f), LayoutDirection.Ltr, density)
    return (outline as? Outline.Rounded)?.roundRect?.topLeftCornerRadius?.x ?: 0f
}

private fun menuFrame(source: Rect, menu: IntSize, window: IntSize, margins: IntRect): Rect {
    val fromMiddle = source.center.x - window.width / 2f
    val centerZone = window.width * CenterZone
    val x = when {
        fromMiddle > centerZone -> source.right - menu.width
        fromMiddle < -centerZone -> source.left
        else -> source.center.x - menu.width / 2f
    }
    val y = if (source.center.y <= window.height / 2f) source.top else source.bottom - menu.height
    val left = x.coerceAtMost(window.width - margins.right - menu.width.toFloat()).coerceAtLeast(margins.left.toFloat())
    val top = y.coerceAtMost(window.height - margins.bottom - menu.height.toFloat()).coerceAtLeast(margins.top.toFloat())
    // Whole pixels, so that the text is as sharp as anywhere else.
    return Rect(Offset(left.roundToInt().toFloat(), top.roundToInt().toFloat()), menu.toSize())
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun rememberLiquidMenuPainter(menuLayer: GraphicsLayer): LiquidMenuPainter {
    val backdropLayer = rememberGraphicsLayer()
    val glassLayer = rememberGraphicsLayer()
    val contentLayer = rememberGraphicsLayer()
    val buttonLayer = rememberGraphicsLayer()
    return remember(menuLayer, backdropLayer, glassLayer, contentLayer, buttonLayer) {
        LiquidMenuPainter(menuLayer, backdropLayer, glassLayer, contentLayer, buttonLayer)
    }
}

/** Draws a [LiquidMenuMorph]: one piece of glass around both blobs, and what they hold inside it. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class LiquidMenuPainter(
    private val menuLayer: GraphicsLayer,
    private val backdropLayer: GraphicsLayer,
    private val glassLayer: GraphicsLayer,
    private val contentLayer: GraphicsLayer,
    private val buttonLayer: GraphicsLayer
) {
    private val glassShader = RuntimeShader(UNION_LENS_AGSL)
    private val contentShader = RuntimeShader(UNION_LENS_AGSL)

    fun DrawScope.draw(
        morph: LiquidMenuMorph,
        source: GlassMenuSource,
        backdrop: GlassBackdrop?,
        windowOrigin: Offset,
        appearance: GlassAppearance,
        tint: Color,
        isDark: Boolean
    ) {
        val area = morph.area.inflate(OvershootRoom.toPx())
        val origin = Offset(area.left.roundToInt().toFloat(), area.top.roundToInt().toFloat())
        val areaSize = IntSize(ceil(area.width).toInt(), ceil(area.height).toInt())
        if (areaSize.width <= 0 || areaSize.height <= 0) return

        translate(origin.x, origin.y) {
            drawGlass(morph, source.surface, backdrop, windowOrigin, appearance, tint, isDark, origin, areaSize)
            drawContents(morph, source, origin, areaSize)
        }
    }

    /**
     * Android empties a layer once no window draws it. The button's layer changes windows when the menu
     * takes over and when it hands back, so around both moments this window keeps an unseen copy.
     */
    fun DrawScope.holdButton(source: GlassMenuSource) {
        buttonLayer.record(source.layer.size) { drawLayer(source.layer) }
        buttonLayer.alpha = 0f
        drawLayer(buttonLayer)
    }

    private fun DrawScope.drawGlass(
        morph: LiquidMenuMorph,
        button: GlassSurface,
        backdrop: GlassBackdrop?,
        windowOrigin: Offset,
        appearance: GlassAppearance,
        tint: Color,
        isDark: Boolean,
        origin: Offset,
        areaSize: IntSize
    ) {
        val visibility = morph.glass.value.coerceIn(0f, 1f)
        val material = GlassMaterials.Sheet
        // Only read so that a new version draws the menu again.
        appearance.backdropVersion

        if (appearance.isGlassEnabled) {
            val blur = lerp(material.clearBlur.toPx(), material.frostedBlur.toPx(), appearance.frosting)
            val reduced = IntSize(
                ceil(areaSize.width * BackdropScale).toInt(),
                ceil(areaSize.height * BackdropScale).toInt()
            )
            backdropLayer.record(reduced) {
                scale(BackdropScale, pivot = Offset.Zero) {
                    backdrop?.sources.orEmpty().forEach { source ->
                        val offset = source.originOnScreen - windowOrigin - origin
                        translate(offset.x, offset.y) { drawLayer(source.layer) }
                    }
                }
            }
            val radius = blur * BackdropScale
            backdropLayer.renderEffect = PlatformRenderEffect
                .createBlurEffect(radius, radius, Shader.TileMode.CLAMP)
                .asComposeRenderEffect()
        }
        glassLayer.record(areaSize) {
            if (appearance.isGlassEnabled) {
                scale(1f / BackdropScale, pivot = Offset.Zero) { drawLayer(backdropLayer) }
            } else {
                // The shader never runs on an empty layer.
                drawRect(tint)
            }
        }

        val menu = morph.menuShape
        val shortSide = morph.menuFrame.minDimension
        glassShader.describe(morph, origin, areaSize)
        glassShader.setFloatUniform("depth", (shortSide * material.lensDepth).coerceAtMost(MaxLensDepth.toPx()))
        glassShader.setFloatUniform("bend", (shortSide * material.lensDistance).coerceAtMost(MaxLensDistance.toPx()))
        val menuTint = tint.copy(alpha = material.tintAlpha(appearance))
        glassShader.setBlend("tint", button.fillStart, menuTint, visibility)
        glassShader.setFloatUniform("glass", visibility)
        val rim = rimColors(isDark, Color.Unspecified)
        glassShader.setBlend("rimStart", button.rim[0], rim[0], visibility)
        glassShader.setBlend("rimMiddle", button.rim[1], rim[1], visibility)
        glassShader.setBlend("rimEnd", button.rim[2], rim[2], visibility)
        glassShader.setFloatUniform("rimWidth", RimWidth.toPx())
        glassShader.setFloatUniform("sheen", sheenAlpha(isDark, Color.Unspecified) * lerp(ClearSheen, 1f, appearance.frosting))
        val frame = menu.bounds.translate(-origin)
        glassShader.setFloatUniform("frame", frame.left, frame.top, max(frame.width, 1f), max(frame.height, 1f))
        glassLayer.renderEffect = PlatformRenderEffect
            .createRuntimeShaderEffect(glassShader, "content")
            .asComposeRenderEffect()
        drawLayer(glassLayer)
    }

    private fun DrawScope.drawContents(
        morph: LiquidMenuMorph,
        source: GlassMenuSource,
        origin: Offset,
        areaSize: IntSize
    ) {
        val progress = morph.progress.value
        val menu = morph.menuShape
        val group = morph.buttonShape

        menuLayer.alpha = progress.coerceIn(0f, 1f)
        menuLayer.setBlur((1f - progress).coerceAtLeast(0f) * CrossfadeBlur.toPx())
        buttonLayer.record(source.layer.size) { drawLayer(source.layer) }
        buttonLayer.alpha = (1f - progress).coerceIn(0f, 1f)
        buttonLayer.setBlur(progress.coerceIn(0f, 1f) * CrossfadeBlur.toPx())

        contentLayer.record(areaSize) {
            translate(-origin.x, -origin.y) {
                scale(morph.contentScale.value.coerceAtLeast(0.01f), pivot = menu.center) {
                    drawIn(group, buttonLayer, isCentred = true)
                    drawIn(menu, menuLayer, isCentred = false)
                }
            }
        }

        contentShader.describe(morph, origin, areaSize)
        // A drop smaller than the lens would only show smears.
        val lens = morph.contentLens.value.coerceIn(0f, menu.bounds.minDimension * MaxLensShare)
        contentShader.setFloatUniform("depth", max(lens, 0.01f))
        contentShader.setFloatUniform("bend", lens)
        listOf("tint", "rimStart", "rimMiddle", "rimEnd").forEach { contentShader.setFloatUniform(it, 0f, 0f, 0f, 0f) }
        contentShader.setFloatUniform("glass", 1f)
        contentShader.setFloatUniform("rimWidth", 0f)
        contentShader.setFloatUniform("sheen", 0f)
        contentShader.setFloatUniform("frame", 0f, 0f, 1f, 1f)
        val mask = PlatformRenderEffect.createRuntimeShaderEffect(contentShader, "content")
        val blur = morph.contentBlur.value
        val effect = if (blur < MinBlurPx) {
            mask
        } else {
            val blurred = PlatformRenderEffect.createBlurEffect(blur, blur, Shader.TileMode.DECAL)
            PlatformRenderEffect.createChainEffect(mask, blurred)
        }
        contentLayer.renderEffect = effect.asComposeRenderEffect()
        drawLayer(contentLayer)
    }

    /** The button sits in the middle of its blob. The menu hangs from the top of its own. */
    private fun DrawScope.drawIn(shape: MorphShape, layer: GraphicsLayer, isCentred: Boolean) {
        val size = layer.size
        val left = shape.center.x - size.width / 2f
        val top = if (isCentred) shape.center.y - size.height / 2f else shape.center.y - shape.size.height / 2f
        scale(shape.scale.coerceAtLeast(0.001f), pivot = shape.center) {
            translate(left, top) { drawLayer(layer) }
        }
    }

    private fun GraphicsLayer.setBlur(radius: Float) {
        renderEffect = if (radius < MinBlurPx) {
            null
        } else {
            PlatformRenderEffect.createBlurEffect(radius, radius, Shader.TileMode.DECAL).asComposeRenderEffect()
        }
    }

    private fun RuntimeShader.describe(morph: LiquidMenuMorph, origin: Offset, areaSize: IntSize) {
        fun put(name: String, shape: MorphShape) {
            val scale = shape.scale.coerceAtLeast(0f)
            setFloatUniform(
                "${name}Frame",
                shape.center.x - origin.x,
                shape.center.y - origin.y,
                shape.size.width * scale / 2,
                shape.size.height * scale / 2
            )
            setFloatUniform("${name}Radius", shape.radius * scale)
        }
        put("menu", morph.menuShape)
        put("button", morph.buttonShape)
        setFloatUniform("reach", morph.unionReach.value.coerceAtLeast(0f))
        setFloatUniform("size", areaSize.width.toFloat(), areaSize.height.toFloat())
    }

    /** Mixed after premultiplying, or a faint dark colour would pass through grey on its way to white. */
    private fun RuntimeShader.setBlend(name: String, from: Color, to: Color, fraction: Float) {
        val start = FloatArray(4).also { from.premultipliedInto(it, 0) }
        val end = FloatArray(4).also { to.premultipliedInto(it, 0) }
        setFloatUniform(name, FloatArray(4) { lerp(start[it], end[it], fraction) })
    }

    private companion object {
        const val BackdropScale = 0.4f
        const val MinBlurPx = 0.5f
        const val MaxLensShare = 0.15f
        val CrossfadeBlur = 4.dp
    }
}

/**
 * The slab of glass from `GlassLens.kt` for the smooth union of two shapes, with its tint, sheen and
 * rim, cut out along the outline. `glass` below 1 lets the sharp page through, which is how a plain
 * coloured button turns into glass. Without a tint it bends and cuts out what lies inside the glass.
 */
@Language("AGSL")
private const val UNION_LENS_AGSL = """
uniform shader content;
uniform float2 size;
uniform float4 menuFrame;
uniform float menuRadius;
uniform float4 buttonFrame;
uniform float buttonRadius;
uniform float reach;
uniform float depth;
uniform float bend;
uniform float glass;
uniform float4 tint;
uniform float4 rimStart;
uniform float4 rimMiddle;
uniform float4 rimEnd;
uniform float rimWidth;
uniform float sheen;
uniform float4 frame;

float shapeDistance(float2 coord, float4 shape, float radius) {
    float2 q = abs(coord - shape.xy) - shape.zw + radius;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - radius;
}

float unionDistance(float2 coord) {
    float a = shapeDistance(coord, menuFrame, menuRadius);
    float b = shapeDistance(coord, buttonFrame, buttonRadius);
    float closeness = reach > 0.0 ? max(reach - abs(a - b), 0.0) / reach : 0.0;
    return min(a, b) - closeness * closeness * reach * 0.25;
}

half4 main(float2 coord) {
    float distance = unionDistance(coord);
    float inside = clamp(0.5 - distance, 0.0, 1.0);
    if (inside <= 0.0) {
        return half4(0.0);
    }

    float2 at = coord;
    if (bend > 0.0 && -distance < depth) {
        float2 outward = float2(
            unionDistance(coord + float2(1.0, 0.0)) - unionDistance(coord - float2(1.0, 0.0)),
            unionDistance(coord + float2(0.0, 1.0)) - unionDistance(coord - float2(0.0, 1.0))
        );
        float slope = 1.0 - clamp(-distance / depth, 0.0, 1.0);
        float amount = 1.0 - sqrt(max(1.0 - slope * slope, 0.0));
        at -= outward / max(length(outward), 0.001) * amount * bend;
    }
    float4 color = float4(content.eval(clamp(at, float2(0.5), size - 0.5))) * glass;
    color = tint + color * (1.0 - tint.a);

    float2 local = coord - frame.xy;
    float shine = sheen * glass * clamp(1.0 - local.y / (frame.w * 0.55), 0.0, 1.0);
    color = float4(shine) + color * (1.0 - shine);

    float along = clamp(dot(local, frame.zw) / dot(frame.zw, frame.zw), 0.0, 1.0);
    float4 rim = along < 0.5
        ? mix(rimStart, rimMiddle, along * 2.0)
        : mix(rimMiddle, rimEnd, along * 2.0 - 1.0);
    rim *= clamp(distance + rimWidth + 0.5, 0.0, 1.0) * step(0.001, rimWidth);
    color = rim + color * (1.0 - rim.a);

    return half4(color * inside);
}
"""
