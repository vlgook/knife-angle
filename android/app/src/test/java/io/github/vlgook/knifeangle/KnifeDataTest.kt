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
}
