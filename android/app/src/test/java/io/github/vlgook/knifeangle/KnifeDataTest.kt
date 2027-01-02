package io.github.vlgook.knifeangle

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class KnifeDataTest {
    private fun knife(id: String, vararg at: Long, name: String = id) =
        Knife(id, 15.0, name = name, history = at.map { Sharpening(it, 15.0) })

    @Test fun fullAngle() {
        assertEquals(30.0, Knife("a", 15.0).full, 0.0)
        assertEquals(15.0, Knife("a", 15.0, single = true).full, 0.0)
        assertEquals(29.0, Knife("a", 12.0, angle2 = 17.0).full, 0.0)
        assertFalse(Knife("a", 12.0, angle2 = 17.0, single = true).uneven)
    }

    @Test fun historyNewestFirstAndCapped() {
        var k = Knife("a", 15.0)
        for (t in 1L..60L) k = k.sharpened(Sharpening(t, 15.0))
        assertEquals(HISTORY_MAX, k.history.size)
        assertEquals(60L, k.history.first().at)
    }

    @Test fun mergeNeverOverwrites() {
        val mine = listOf(knife("a", 300, 100, name = "Мій"))
        val r = mergeKnives(mine, listOf(knife("a", 200, 100, name = "Старий"), knife("b", 50)))
        assertEquals(listOf("Мій", "b"), r.knives.map { it.name })
        assertEquals(listOf(300L, 200L, 100L), r.knives[0].history.map { it.at })
        assertEquals(listOf(1, 1, 0), listOf(r.added, r.updated, r.skipped))
    }

    @Test fun mergeTwiceChangesNothing() {
        val file = listOf(knife("a", 2, 1), knife("b"))
        val once = mergeKnives(emptyList(), file)
        val twice = mergeKnives(once.knives, file)
        assertEquals(once.knives, twice.knives)
        assertEquals(listOf(0, 0, 0), listOf(twice.added, twice.updated, twice.skipped))
    }

    @Test fun mergeRespectsLimit() {
        val r = mergeKnives(listOf(knife("a")), listOf(knife("b"), knife("c"), knife("a", 5)), max = 2)
        assertEquals(listOf("a", "b"), r.knives.map { it.id })
        assertEquals(listOf(1, 1, 1), listOf(r.added, r.updated, r.skipped))
    }

    @Test fun stoneLabel() {
        assertEquals("Shapton 1000", Stone("a", "Shapton", 5.0, 1000).label)
        assertEquals("Shapton 1000", Stone("a", "Shapton 1000", 5.0, 1000).label)
        assertEquals("King 1000 100", Stone("a", "King 1000", 5.0, 100).label)
        assertEquals("Шкіра", Stone("a", "Шкіра", 5.0).label)
    }

    @Test fun grit() {
        assertEquals(listOf(0, 400, null, null, null), listOf("", " 400 ", "0", "4k", "-5").map { parseGrit(it) })
    }

    @Test fun stonesOfOneSharpening() {
        val day = 24 * 3600_000L
        assertEquals(listOf("a", "b"), stonesForRecord(listOf("a", "b"), day, day + 1000, "b"))
        // учорашні камені до сьогоднішньої заточки не належать
        assertEquals(listOf("b"), stonesForRecord(listOf("a", "b"), day, 2 * day, "b"))
        assertEquals(emptyList<String>(), stonesForRecord(emptyList(), 0, day, null))
    }

    @Test fun mergeStonesKeepsMine() {
        val mine = listOf(Stone("a", "Мій", 5.0, 400))
        val file = listOf(Stone("a", "Чужий", 9.0, 400), Stone("x", "Мій", 5.0, 400), Stone("b", "Тонкий", 7.0, 3000), Stone("c", "Грубий", 7.0, 120))
        val r = mergeStones(mine, file)
        assertEquals(listOf("Грубий", "Мій", "Тонкий"), r.stones.map { it.name })
        assertEquals(listOf(2, 0), listOf(r.added, r.skipped))
        assertEquals(listOf(1, 1), mergeStones(mine, file, max = 2).let { listOf(it.added, it.skipped) })
    }
}
