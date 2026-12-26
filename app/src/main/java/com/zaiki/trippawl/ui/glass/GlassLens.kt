package com.zaiki.trippawl.ui.glass

import android.graphics.RenderEffect as PlatformRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import org.intellij.lang.annotations.Language

/** Pixel values the lens is drawn with. Compared by value to avoid rebuilding an unchanged effect. */
internal data class GlassLensParams(
    val size: Size,
    val topLeft: Float,
    val topRight: Float,
    val bottomRight: Float,
    val bottomLeft: Float,
    val blurRadius: Float,
    val depth: Float,
    val distance: Float,
    val dispersion: Float
)

/**
 * Builds the blur and refraction applied to the backdrop behind one glass surface.
 *
 * - API 33+: blur, then refraction at the rim.
 * - API 31-32: blur only, because AGSL shaders do not exist there.
 * - Below 31: unsupported, see [isSupported].
 */
internal class GlassLensEffect {
    private var params: GlassLensParams? = null
    private var effect: RenderEffect? = null
    private var shader: Any? = null

    fun get(newParams: GlassLensParams): RenderEffect? {
        if (!isSupported) return null
        if (newParams != params) {
            params = newParams
            effect = build(newParams)
        }
        return effect
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun build(params: GlassLensParams): RenderEffect? {
        val blur = params.blurRadius.takeIf { it >= MIN_BLUR_PX }?.let {
            PlatformRenderEffect.createBlurEffect(it, it, Shader.TileMode.CLAMP)
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return blur?.asComposeRenderEffect()
        }
        val lens = refraction(params)
        val combined = if (blur == null) lens else PlatformRenderEffect.createChainEffect(lens, blur)
        return combined.asComposeRenderEffect()
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun refraction(params: GlassLensParams): PlatformRenderEffect {
        val runtimeShader = shader as? RuntimeShader
            ?: RuntimeShader(REFRACTION_AGSL).also { shader = it }
        runtimeShader.setFloatUniform("size", params.size.width, params.size.height)
        runtimeShader.setFloatUniform(
            "radii",
            params.topLeft,
            params.topRight,
            params.bottomRight,
            params.bottomLeft
        )
        runtimeShader.setFloatUniform("depth", params.depth)
        runtimeShader.setFloatUniform("reach", params.distance)
        runtimeShader.setFloatUniform("dispersion", params.dispersion)
        return PlatformRenderEffect.createRuntimeShaderEffect(runtimeShader, "content")
    }

    companion object {
        private const val MIN_BLUR_PX = 0.5f

        val isSupported: Boolean
            get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    }
}

/**
 * Treats the surface as a slab with a rounded edge. `depth` is how far that edge reaches inwards.
 * Inside it, each pixel shows content from further towards the centre, following the slope of a
 * quarter circle, so the bend is strongest at the rim and fades to nothing on the flat top.
 *
 * Sampling inwards also means the shader never reads outside the recorded area.
 */
@Language("AGSL")
private const val REFRACTION_AGSL = """
uniform shader content;
uniform float2 size;
uniform float4 radii;
uniform float depth;
uniform float reach;
uniform float dispersion;

float cornerRadius(float2 p) {
    return p.x < 0.0
        ? (p.y < 0.0 ? radii.x : radii.w)
        : (p.y < 0.0 ? radii.y : radii.z);
}

float signedDistance(float2 p, float2 halfSize, float radius) {
    float2 q = abs(p) - halfSize + radius;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - radius;
}

float2 outwardNormal(float2 p, float2 halfSize, float radius) {
    float2 q = abs(p) - halfSize + radius;
    float2 side = float2(p.x < 0.0 ? -1.0 : 1.0, p.y < 0.0 ? -1.0 : 1.0);
    if (q.x > 0.0 || q.y > 0.0) {
        return side * normalize(max(q, 0.0));
    }
    return q.x > q.y ? float2(side.x, 0.0) : float2(0.0, side.y);
}

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 p = coord - halfSize;
    float radius = cornerRadius(p);
    float inside = -signedDistance(p, halfSize, radius);
    if (depth <= 0.0 || inside >= depth) {
        return content.eval(coord);
    }

    float slope = 1.0 - clamp(inside / depth, 0.0, 1.0);
    float bend = 1.0 - sqrt(max(1.0 - slope * slope, 0.0));
    float normalRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float2 offset = -outwardNormal(p, halfSize, normalRadius) * bend * reach;

    half4 color = content.eval(coord + offset);
    if (dispersion > 0.0) {
        color.r = content.eval(coord + offset * (1.0 - dispersion)).r;
        color.b = content.eval(coord + offset * (1.0 + dispersion)).b;
    }
    return color;
}
"""
