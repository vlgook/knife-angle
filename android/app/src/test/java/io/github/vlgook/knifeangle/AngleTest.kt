package io.github.vlgook.knifeangle

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.cos
import kotlin.math.sin

class AngleTest {
    private fun rad(d: Double) = Math.toRadians(d)

    /** Телефон на боковому ребрі: нахил ребра [e], завал екрана [roll] навколо ребра. */
    private fun g(e: Double, roll: Double = 0.0) = Triple(
        G * cos(rad(e)) * cos(rad(roll)), G * sin(rad(e)), G * cos(rad(e)) * sin(rad(roll)))

    private fun feed(l: Level, e: Double, from: Long, ms: Long, noise: Double = 0.0, bias: Double = 0.0, r: Random = Random(1)) {
        val (x, y, z) = g(e)
        for (t in from until from + ms step 20)
            l.add(t, x + noise * r.nextGaussian(), y + bias + noise * r.nextGaussian(), z + noise * r.nextGaussian())
    }

    @Test fun rollDoesNotMatter() {
        for (roll in listOf(-170.0, -60.0, 0.0, 35.0, 90.0, 180.0)) {
            val (x, y, z) = g(23.0, roll)
            assertEquals(23.0, elevation(x, y, z), 1e-9)
        }
    }

    @Test fun differenceBothSlopes() {
        assertEquals(20.0, edgeAngle(32.0, 12.0), 1e-9)
        assertEquals(20.0, edgeAngle(-32.0, -12.0), 1e-9)
        assertEquals(20.0, edgeAngle(12.0, -8.0), 1e-9)
    }

    @Test fun reversedPhone() {
        assertTrue(looksReversed(-32.0, 12.0))
        assertFalse(looksReversed(32.0, 12.0))
        assertFalse(looksReversed(20.0, -1.0))
    }

    @Test fun noisyBiasedSensorStillGivesAngle() {
        // шум 0,03 м/с², зсув нуля 0,25 м/с² (≈1,5° абсолютної похибки)
        val r = Random(7)
        val l = Level()
        feed(l, 12.0, 0, 1200, 0.03, 0.25, r)
        assertTrue(l.stable)
        val table = l.value!!
        assertTrue(table > 13.0)
        feed(l, 32.0, 5000, 1200, 0.03, 0.25, r)
        assertTrue(l.stable)
        assertEquals(20.0, edgeAngle(l.value!!, table), 0.3)
    }

    @Test fun movingIsNotStable() {
        val l = Level()
        for (i in 0..100) { val (x, y, z) = g(i * 0.05); l.add(i * 20L, x, y, z) }
        assertFalse(l.stable)
    }

    @Test fun muteAndGap() {
        val l = Level()
        feed(l, 10.0, 0, 1000)
        l.mute(1500)
        feed(l, 40.0, 1000, 480)
        assertEquals(10.0, l.value!!, 1e-6)
        feed(l, 15.0, 1500, 100)
        assertEquals(15.0, l.value!!, 1e-6)
        assertFalse(l.stable)
    }

    @Test fun signalOncePerEntry() {
        val s = TargetSignal()
        assertFalse(s.update(18.0, 20.0, true))
        assertFalse(s.update(20.2, 20.0, false))
        assertTrue(s.update(20.2, 20.0, true))
        assertFalse(s.update(20.0, 20.0, true))
        assertFalse(s.update(20.6, 20.0, true))
        assertFalse(s.update(20.4, 20.0, true))
        assertFalse(s.update(22.0, 20.0, true))
        assertTrue(s.update(19.6, 20.0, true))
    }

    @Test fun targetStep() {
        assertEquals(20.5, stepTarget(20.0, 0.5), 0.0)
        assertEquals(TARGET_MAX, stepTarget(40.0, 0.5), 0.0)
        assertEquals(TARGET_MIN, stepTarget(8.0, -0.5), 0.0)
    }
}
