package com.zaiki.trippawl.ui.glass

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassMotionTest {

    private val frame = 1f / 60f

    @Test
    fun `rubber band resists more the further it is pulled and never passes the limit`() {
        val pulls = listOf(5f, 20f, 100f, 10_000f).map { rubberBand(it, limit = 12f) }

        assertEquals(pulls.sorted(), pulls)
        assertTrue(pulls.first() < 5f)
        assertTrue(pulls.all { it < 12f })
    }

    @Test
    fun `rubber band pulls the same in both directions and rests at zero`() {
        assertEquals(-rubberBand(30f, limit = 12f), rubberBand(-30f, limit = 12f), 0f)
        assertEquals(0f, rubberBand(0f, limit = 12f), 0f)
        assertEquals(0f, rubberBand(30f, limit = 0f), 0f)
    }

    @Test
    fun `jelly swings only slightly past rest and settles within half a second`() {
        val spring = JellySpring()
        repeat(30) { spring.step(target = 1f, seconds = frame) }

        val release = List(30) {
            spring.step(target = 0f, seconds = frame)
            spring.value
        }

        assertTrue("should overshoot a little", release.min() in -0.1f..-0.02f)
        assertTrue("should be nearly still", abs(release.last()) < 0.03f)
    }

    @Test
    fun `jelly stays stable when frames are dropped`() {
        val spring = JellySpring()

        repeat(200) {
            spring.step(target = if (it % 2 == 0) 1f else 0f, seconds = 0.7f)
            assertTrue(abs(spring.value) < 2f)
        }
    }
}
