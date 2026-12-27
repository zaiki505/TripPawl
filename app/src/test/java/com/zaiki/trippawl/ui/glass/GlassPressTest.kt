package com.zaiki.trippawl.ui.glass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassPressTest {

    private val floating = Size(52f, 52f)
    private val paired = Size(160f, 40f)
    private val fullWidth = Size(340f, 44f)

    private fun flex(size: Size, drag: Offset, insideDrag: Offset = Offset.Zero) =
        pressedFlex(size, lift = 0f, maxStretch = 20f, drag = drag, insideDrag = insideDrag)

    @Test
    fun `a button swells by a fixed length on its longer side and keeps its proportions`() {
        val lift = pressLift(fullWidth, hasRoom = false)
        val held = pressedFlex(fullWidth, lift, maxStretch = 12f, drag = Offset.Zero, insideDrag = Offset.Zero)

        assertEquals(16f, held.growX, 0.01f)
        assertEquals(16f * 44f / 340f, held.growY, 0.01f)
        assertEquals(0f, held.shiftX, 0f)
        assertEquals(0f, held.shiftY, 0f)
    }

    @Test
    fun `a button beside another one never grows across the 8 dp gap`() {
        assertEquals(8f, pressLift(paired, hasRoom = false), 0f)
        assertEquals(16f, pressLift(paired, hasRoom = true), 0f)
        assertEquals(16f, pressLift(floating, hasRoom = true), 0f)
    }

    @Test
    fun `large surfaces lift less`() {
        assertEquals(4f, pressLift(Size(340f, 200f), hasRoom = true), 0f)
    }

    @Test
    fun `dragging stretches along the way and thins the other side by the same share`() {
        val right = flex(floating, Offset(100f, 0f))
        val left = flex(floating, Offset(-100f, 0f))

        assertTrue(right.growX > 0f)
        assertEquals(-right.growX, right.growY, 0.001f)
        assertTrue(right.shiftX > 0f)
        assertEquals(right.growX, left.growX, 0f)
        assertEquals(-right.shiftX, left.shiftX, 0f)
    }

    @Test
    fun `a drag counts for a quarter while it stays on the button`() {
        val inside = flex(floating, drag = Offset(20f, 0f), insideDrag = Offset(20f, 0f))
        val outside = flex(floating, drag = Offset(5f, 0f))

        assertEquals(outside.shiftX, inside.shiftX, 0.001f)
    }

    @Test
    fun `a long pull resists more and more and never passes the limit`() {
        val pulls = listOf(50f, 100f, 300f, 5_000f).map { flex(fullWidth, Offset(0f, it)) }

        assertEquals(pulls.map { it.shiftY }.sorted(), pulls.map { it.shiftY })
        assertTrue(pulls.all { it.shiftY < 20f && it.growY < 20f && it.growX > -20f })
        assertTrue("should be easy to see", flex(floating, Offset(100f, 0f)).shiftX > 8f)
    }

    @Test
    fun `small buttons bounce more on release than wide ones, and every hold is firmer`() {
        val small = pressSpring<Float>(floating, isHeld = false)
        val wide = pressSpring<Float>(fullWidth, isHeld = false)

        assertEquals(0.375f, small.dampingRatio, 0.001f)
        assertEquals(0.6f, wide.dampingRatio, 0.001f)
        assertTrue(pressSpring<Float>(floating, isHeld = true).stiffness > small.stiffness)
        assertTrue(pressSpring<Float>(fullWidth, isHeld = true).stiffness > wide.stiffness)
    }

    @Test
    fun `a button without a size stays at rest`() {
        assertEquals(GlassFlex.Rest, flex(Size.Zero, Offset(40f, 0f)))
    }
}
