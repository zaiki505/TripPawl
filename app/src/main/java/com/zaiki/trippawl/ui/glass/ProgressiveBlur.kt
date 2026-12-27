package com.zaiki.trippawl.ui.glass

import android.graphics.RenderEffect as PlatformRenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import org.intellij.lang.annotations.Language

/** The side where the blur is strongest. */
enum class ScrollEdgeSide { Top, Bottom }

/**
 * A blur that grows from nothing at the inner end to [maxRadius] at [side], for a strip of [size].
 *
 * Blurs sideways, then up and down, which looks the same as a round blur for a fraction of the cost.
 *
 * @param fadeIn how much the weakest part is see-through, for a strip laid over the sharp original.
 * @param fadeOut how much the strongest part is see-through, for content that dissolves at its edge.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal fun progressiveBlur(
    size: Size,
    maxRadius: Float,
    side: ScrollEdgeSide,
    fadeIn: Float = 0f,
    fadeOut: Float = 0f
): RenderEffect {
    fun pass(axis: Offset, fadeIn: Float, fadeOut: Float): PlatformRenderEffect {
        val shader = RuntimeShader(PROGRESSIVE_BLUR_AGSL)
        shader.setFloatUniform("size", size.width, size.height)
        shader.setFloatUniform("axis", axis.x, axis.y)
        shader.setFloatUniform("maxRadius", maxRadius)
        shader.setFloatUniform("fromTop", if (side == ScrollEdgeSide.Top) 1f else 0f)
        shader.setFloatUniform("fadeIn", fadeIn)
        shader.setFloatUniform("fadeOut", fadeOut)
        return PlatformRenderEffect.createRuntimeShaderEffect(shader, "content")
    }
    return PlatformRenderEffect.createChainEffect(
        pass(axis = Offset(0f, 1f), fadeIn = fadeIn, fadeOut = fadeOut),
        pass(axis = Offset(1f, 0f), fadeIn = 0f, fadeOut = 0f)
    ).asComposeRenderEffect()
}

/**
 * One direction of a Gaussian blur. Samples stay inside the recorded area, because outside it there
 * is nothing. They must stay about two pixels apart or closer, because wider gaps show up as a
 * pattern of dots, so `maxRadius` should not go much past 24 pixels.
 */
@Language("AGSL")
private const val PROGRESSIVE_BLUR_AGSL = """
uniform shader content;
uniform float2 size;
uniform float2 axis;
uniform float maxRadius;
uniform float fromTop;
uniform float fadeIn;
uniform float fadeOut;

half4 main(float2 coord) {
    float progress = clamp(coord.y / size.y, 0.0, 1.0);
    if (fromTop > 0.5) {
        progress = 1.0 - progress;
    }
    float radius = maxRadius * smoothstep(0.0, 1.0, progress);

    half4 sum = half4(0.0);
    float total = 0.0;
    for (int i = -12; i <= 12; i++) {
        float x = float(i) / 12.0;
        float weight = exp(-2.0 * x * x);
        float2 at = clamp(coord + axis * x * radius, float2(0.5), size - 0.5);
        sum += content.eval(at) * weight;
        total += weight;
    }
    float visible = mix(1.0, smoothstep(0.0, 0.25, progress), fadeIn)
        * (1.0 - fadeOut * smoothstep(0.2, 1.0, progress));
    return sum / total * visible;
}
"""
