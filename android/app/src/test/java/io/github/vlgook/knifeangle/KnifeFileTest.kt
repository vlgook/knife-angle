package io.github.vlgook.knifeangle

import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KnifeFileTest {
    private val full = Knife(
        "own1", 12.0, name = "Деба", angle2 = 17.5, note = "VG-10\nкамені 400 і 1000",
        history = listOf(Sharpening(20, 12.1, 17.4), Sharpening(10, 12.0)),
    )

    @Test fun roundTrip() {
        val list = listOf(full, Knife("own2", 18.0, name = "Янагіба", single = true))
        assertEquals(list, knivesFromFile(knivesToFile(list)))
    }

    /** Ножі, збережені версіями 1.3–1.8, читаються з тим самим кутом. */
    @Test fun oldFormats() {
        val k = readKnives(JSONArray("""[{"id":"own1","name":"Шеф","full":36},
            {"id":"own2","name":"Santoku","full":35.5,"doneAt":1000,"doneAngle":17.7,"single":true}]"""))
        assertEquals(18.0, k[0].angle, 0.0)
        assertEquals(emptyList<Sharpening>(), k[0].history)
        assertEquals(17.75, k[1].angle, 0.0)
        assertEquals(listOf(Sharpening(1000, 17.7)), k[1].history)
    }

    @Test fun brokenFiles() {
        assertNull(knivesFromFile(""))
        assertNull(knivesFromFile("hello"))
        assertNull(knivesFromFile("""{"app":"other","knives":[]}"""))
        assertNull(knivesFromFile("""{"app":"knife-angle"}"""))
        // непридатні записи пропускаємо, решту беремо
        val k = knivesFromFile("""{"app":"knife-angle","knives":[5, {"id":"x"}, {"id":"y","name":"y","full":300},
            {"id":"FILLET","name":"z","full":30}, {"id":"ok","name":"ok","full":30,"angle2":99,
            "history":[{"at":0,"angle":15},{"at":5,"angle":15},{"at":9,"angle":400}]}]}""")
        assertEquals(listOf(Knife("ok", 15.0, name = "ok", history = listOf(Sharpening(5, 15.0)))), k)
    }
}
