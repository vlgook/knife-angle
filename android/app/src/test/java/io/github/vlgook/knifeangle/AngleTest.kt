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

    @Test fun tableTiltedTowardsPost() {
        // площадка -6°, стрижень +14°: це 20°, і телефон стоїть правильно
        val l = Level()
        feed(l, -6.0, 0, 1000); val table = l.value!!; val e = l.edge
        feed(l, 14.0, 5000, 1000)
        assertEquals(20.0, edgeAngle(l.value!!, table), 1e-6)
        assertFalse(otherEdge(l.edge, e))
    }

    @Test fun otherEdgeIsNoticed() {
        val (x, y, z) = g(14.0, 10.0)
        assertEquals(1, edgeDown(x, y, z))
        val (x2, y2, z2) = g(14.0, 175.0)
        assertTrue(otherEdge(edgeDown(x2, y2, z2), 1))
        val (x3, y3, z3) = g(14.0, 88.0)
        assertFalse(otherEdge(edgeDown(x3, y3, z3), 1))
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

    /** Скільки сигналів дає кут [a], що тримається [ms]. */
    private class Run(val s: TargetSignal = TargetSignal()) {
        var t = 0L
        fun hold(a: Double, ms: Long): Int { var n = 0; val end = t + ms; while (t < end) { if (s.update(t, a, 20.0)) n++; t += 20 }; return n }
    }

    @Test fun signalOncePerEntry() {
        val r = Run()
        assertEquals(0, r.hold(18.0, 1000))
        assertEquals(0, r.hold(20.2, 100))   // проскочили повз ціль
        assertEquals(0, r.hold(22.0, 1000))
        assertEquals(1, r.hold(20.2, 2000))
        assertEquals(0, r.hold(20.6, 1000))  // тремтіння на межі не дає повторів
        assertEquals(0, r.hold(20.0, 1000))
        assertEquals(0, r.hold(22.0, 1000))
        assertEquals(1, r.hold(19.6, 1000))
    }

    @Test fun shakyHandStillSignalsOnce() {
        // рука: шум датчика і тремтіння ±1,2° з частотою 7 Гц – «нерухомо» тут не буває
        val l = Level(); val s = TargetSignal(); val r = Random(3)
        var n = 0
        for (t in 0L until 5000L step 20) {
            val (x, y, z) = g(32.0 + 1.2 * sin(2 * Math.PI * 7 * t / 1000.0) + 0.3 * r.nextGaussian())
            l.add(t, x, y, z)
            if (s.update(t, edgeAngle(l.value!!, 12.0), 20.0)) n++
        }
        assertFalse(l.stable)
        assertEquals(1, n)
        assertTrue(l.settled)
        assertEquals(20.0, edgeAngle(l.value!!, 12.0), 0.5)
    }

    @Test fun targetStep() {
        assertEquals(20.5, stepTarget(20.0, 0.5), 0.0)
        assertEquals(TARGET_MAX, stepTarget(40.0, 0.5), 0.0)
        assertEquals(TARGET_MIN, stepTarget(7.5, -0.5), 0.0)
    }

    @Test fun angleInput() {
        assertEquals(17.0, parseAngle("17")!!, 0.0)
        assertEquals(17.5, parseAngle(" 17,5° ")!!, 0.0)
        assertEquals(7.5, parseAngle("7.5")!!, 0.0)
        assertEquals(40.0, parseAngle("40.0")!!, 0.0)
        for (bad in listOf("", "7.4", "41", "-30", "abc", "NaN", "Infinity", "3 5")) assertEquals(bad, null, parseAngle(bad))
    }

    @Test fun oldMeasurementsExpire() {
        val h = 3600_000L
        assertTrue(isFresh(100 * h, 100 * h))
        assertTrue(isFresh(100 * h, 112 * h))
        assertFalse(isFresh(100 * h, 112 * h + 1))
        assertFalse(isFresh(100 * h, 99 * h))  // годинник перевели назад
        assertFalse(isFresh(0, 100 * h))       // час не записано: дані зі старої версії
    }

    @Test fun stoneThickness() {
        assertEquals(2.0, guideShift(5.0, 7.0, 0.0), 1e-9)
        assertEquals(2.07, guideShift(5.0, 7.0, 15.0), 0.01)
        assertEquals(-2.07, guideShift(7.0, 5.0, 15.0), 0.01)
        // перевірка геометрією: напрямна на відстані 200 мм, стрижень на 30 мм камінь + тримач
        val a = Math.toRadians(14.0)
        fun guideHeight(offset: Double) = (200 * sin(a) + offset) / cos(a)
        assertEquals(guideHeight(13.0) - guideHeight(10.0), guideShift(10.0, 13.0, 14.0), 1e-9)
        assertEquals(6.5, parseMm(" 6,5 ")!!, 0.0)
        for (bad in listOf("", "0", "-3", "61", "abc", "NaN")) assertEquals(bad, null, parseMm(bad))
    }

    @Test fun voiceSpeaksOnlyAboutChanges() {
        val v = VoiceGuide()
        assertEquals(null, v.update(0, 0.3, 17.5, true))        // ще на площадці
        assertEquals(null, v.update(100, 15.0, 17.5, false))    // кут ще повзе
        assertEquals(2.5, v.update(200, 15.0, 17.5, true)!!, 1e-9)
        assertEquals(null, v.update(1000, 16.5, 17.5, true))    // не частіше ніж раз на 2,5 с
        assertEquals(1.0, v.update(3000, 16.5, 17.5, true)!!, 1e-9)
        assertEquals(null, v.update(9000, 16.6, 17.5, true))    // майже те саме
        assertEquals(0.0, v.update(9500, 17.3, 17.5, true)!!, 0.0)
        assertEquals(null, v.update(20000, 17.5, 17.5, true))   // уже сказано
        assertEquals(null, v.update(30000, 18.2, 17.5, true))   // тремтіння на межі
        assertEquals(-2.5, v.update(40000, 20.0, 17.5, true)!!, 1e-9)
        assertEquals(null, v.update(50000, 60.0, 17.5, true))   // телефон узяли в руки
    }

    @Test fun halves() {
        assertEquals(1, halfDegrees(0.6)); assertEquals(5, halfDegrees(-2.4)); assertEquals(6, halfDegrees(2.8))
    }

    @Test fun pacerSpeedsUpNearTarget() {
        val p = Pacer()
        assertTrue(p.interval(0.1) < p.interval(3.0) && p.interval(3.0) < p.interval(6.0))
        /** Скільки сигналів за 3 с, якщо кут тримається біля [a]. */
        fun ticks(a: Double, tol: Double = 0.5): Int {
            val q = Pacer(); var n = 0
            for (t in 0L until 3000L step 20) if (q.update(t, a, 17.5, tol)) n++
            return n
        }
        assertTrue(ticks(16.5) > 2 * ticks(12.0))
        assertEquals(0, ticks(17.3))          // у допуску
        assertEquals(0, ticks(16.0, 2.0))     // ширший допуск
        assertEquals(0, ticks(8.0))           // далеко
        assertEquals(0, Pacer().let { q -> (0L..3000L step 20).count { t -> q.update(t, 0.5, 7.5, 0.5) } })  // площадка
    }

    @Test fun pacerStopsWhenNothingMoves() {
        val p = Pacer()
        var late = 0
        for (t in 0L until 10000L step 20) if (p.update(t, 15.0, 17.5, 0.5) && t > 4100) late++
        assertEquals(0, late)
        assertTrue(p.update(10000, 15.5, 17.5, 0.5))  // напрямну знову рушили
    }

    @Test fun widerTolerance() {
        val r = Run(TargetSignal(2.0))
        assertEquals(1, r.hold(18.2, 1000))
        assertEquals(0, r.hold(22.1, 1000))   // на межі повторів немає
        val v = VoiceGuide().apply { tolerance = 2.0 }
        assertEquals(0.0, v.update(0, 16.0, 17.5, true)!!, 0.0)
    }

    @Test fun arrowGrowsWithDistance() {
        assertEquals(0.4f, arrowSize(0.0), 1e-6f); assertEquals(1f, arrowSize(-25.0), 1e-6f)
        assertTrue(arrowSize(-2.0) < arrowSize(5.0))
    }

    @Test fun toleranceMatchesTheScreen() {
        assertTrue(within(2.0004, 2.0)); assertTrue(within(-0.54, 0.5))   // на екрані 2,0 і 0,5
        assertFalse(within(2.06, 2.0)); assertFalse(within(-0.56, 0.5))   // 2,1 і 0,6
        assertEquals(1, Run(TargetSignal(2.0)).hold(22.0004, 1000))
    }

    private fun Posture.hold(from: Long, x: Double, y: Double, z: Double) =
        (from..from + 1000 step 100).mapNotNull { update(it, x, y, z) }

    @Test fun postureSwitchesOnce() {
        val p = Posture()
        assertEquals(listOf(false), p.hold(0, 0.0, 9.2, 3.4))
        // плазом і знову в руці: нічого не сталося
        assertEquals(emptyList<Boolean>(), p.hold(2000, 0.0, 0.5, 9.8))
        assertEquals(emptyList<Boolean>(), p.hold(4000, 0.5, 8.0, 5.0))
        assertEquals(listOf(true), p.hold(6000, 9.75, -1.0, 0.0))
        // крутий стрижень, 46° до горизонту, на будь-якому ребрі
        assertEquals(emptyList<Boolean>(), p.hold(8000, -6.8, 7.0, 0.0))
        assertEquals(listOf(false), p.hold(10000, 0.0, 9.8, 0.0))
    }

    @Test fun postureIgnoresShortTurn() {
        val p = Posture()
        p.hold(0, 0.0, 9.8, 0.0)
        assertEquals(null, p.update(2000, 9.8, 0.0, 0.0))
        assertEquals(null, p.update(2400, 9.8, 0.0, 0.0))
        assertEquals(null, p.update(2700, 0.0, 9.8, 0.0))
        assertEquals(null, p.update(2900, 9.8, 0.0, 0.0))
    }
}
