package io.github.vlgook.knifeangle

import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KnifeFileTest {
    private val full = Knife(
        "own1", 12.0, name = "Деба", angle2 = 17.5, note = "VG-10\nкамені 400 і 1000",
        history = listOf(Sharpening(20, 12.1, 17.4, listOf("Aoto 400", "Shapton 1000")), Sharpening(10, 12.0)),
    )

    @Test fun roundTrip() {
        val list = listOf(full, Knife("own2", 18.0, name = "Янагіба", single = true))
        val stones = listOf(Stone("s1", "Aoto", 5.1, 400), Stone("s2", "Шкіра", 7.0))
        val b = backupFromFile(backupToFile(Backup(list, stones)))!!
        assertEquals(list, b.knives)
        assertEquals(stones, b.stones)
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
        assertNull(backupFromFile(""))
        assertNull(backupFromFile("hello"))
        assertNull(backupFromFile("""{"app":"other","knives":[]}"""))
        assertNull(backupFromFile("""{"app":"knife-angle"}"""))
        // непридатні записи пропускаємо, решту беремо
        val b = backupFromFile("""{"app":"knife-angle","knives":[5, {"id":"x"}, {"id":"y","name":"y","full":300},
            {"id":"FILLET","name":"z","full":30}, {"id":"ok","name":"ok","full":30,"angle2":99,
            "history":[{"at":0,"angle":15},{"at":5,"angle":15},{"at":9,"angle":400}]}],
            "stones":[7, {"id":"s"}, {"id":"s","name":"s","mm":900}, {"id":"s","name":"s","mm":6,"grit":"x"}]}""")!!
        assertEquals(listOf(Knife("ok", 15.0, name = "ok", history = listOf(Sharpening(5, 15.0)))), b.knives)
        assertEquals(listOf(Stone("s", "s", 6.0)), b.stones)
        // файл версії 1.9: каменів немає
        assertEquals(0, backupFromFile("""{"app":"knife-angle","knives":[]}""")!!.stones.size)
    }

    @Test fun nullFieldsAndIds() {
        val longId = "a".repeat(100)
        val b = backupFromFile(
            """{"app":"knife-angle","knives":[
                {"id":"   ","name":"Blank","full":30},
                {"id":null,"name":"NullId","full":30},
                {"id":"$longId","name":"Chef","full":30,"note":null,"history":[{"at":5,"angle":15,"stones":[null,"  ","Aoto"]}]}
            ],"stones":[
                {"id":"  ","name":"Blank","mm":5},
                {"id":"$longId","name":"Aoto","mm":5.5,"grit":null}
            ]}""",
        )!!
        assertEquals(1, b.knives.size)
        assertEquals(64, b.knives[0].id.length)
        assertEquals("", b.knives[0].note)
        assertEquals(listOf("Aoto"), b.knives[0].history[0].stones)
        assertEquals(1, b.stones.size)
        assertEquals(64, b.stones[0].id.length)
        assertEquals(0, b.stones[0].grit)
    }
}
