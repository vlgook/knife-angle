package io.github.vlgook.knifeangle

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

val STANDARD_KNIVES = listOf(
    Knife("FILLET", 7.5, R.string.knife_fillet),
    Knife("JAPANESE", 10.0, R.string.knife_japanese),
    Knife("EUROPEAN", 12.5, R.string.knife_european),
    Knife("EDC", 15.0, R.string.knife_edc),
    Knife("POCKET", 17.5, R.string.knife_outdoor),
    Knife("TACTICAL", 20.0, R.string.knife_tactical),
    Knife("FROZEN", 22.5, R.string.knife_frozen),
    Knife("CLEAVER", 25.0, R.string.knife_craft),
)

fun loadOwnKnives(p: SharedPreferences): List<Knife> = try {
    readKnives(JSONArray(p.getString("ownKnives", "[]")))
} catch (_: JSONException) { emptyList() }

fun saveOwnKnives(p: SharedPreferences, list: List<Knife>) {
    p.edit().putString("ownKnives", writeKnives(list).toString()).apply()
}

// Версії до 1.5.1 показували повний кут і так його й зберігали. Формат лишився: "full" – подвоєний кут на сторону.
// Решта кутів – на сторону, як на екрані.
fun writeKnives(list: List<Knife>) = JSONArray().apply {
    for (k in list) put(JSONObject().put("id", k.id).put("name", k.name).put("full", k.angle * 2)
        .put("single", k.single).put("angle2", k.angle2).put("note", k.note)
        .put("history", JSONArray().apply {
            for (h in k.history) put(JSONObject().put("at", h.at).put("angle", h.angle).put("angle2", h.angle2)
                .put("stones", JSONArray(h.stones)))
        }))
}

/** Записи, у яких немає назви або кут поза межами, пропускаємо: файл могли правити руками. */
fun readKnives(a: JSONArray): List<Knife> = (0 until a.length()).mapNotNull { a.optJSONObject(it) }.mapNotNull(::readKnife)

private const val ID_MAX = 64

private fun optStr(o: JSONObject, key: String): String = if (o.isNull(key)) "" else o.optString(key)

private fun readKnife(o: JSONObject): Knife? {
    val id = optStr(o, "id").trim().take(ID_MAX)
    val name = optStr(o, "name").trim().take(KNIFE_NAME_MAX)
    val angle = o.optDouble("full", 0.0) / 2
    if (id.isEmpty() || name.isEmpty() || STANDARD_KNIVES.any { it.id == id } || angle !in TARGET_MIN..TARGET_MAX) return null
    val list = o.optJSONArray("history")
    val history = if (list != null) (0 until list.length()).mapNotNull { list.optJSONObject(it) }.map {
        Sharpening(it.optLong("at"), it.optDouble("angle", 0.0), it.optDouble("angle2", 0.0), readNames(it.optJSONArray("stones")))
    } else listOf(Sharpening(o.optLong("doneAt"), o.optDouble("doneAngle", 0.0))) // 1.7–1.8: лише остання заточка
    return Knife(
        id, angle, name = name, single = o.optBoolean("single"),
        angle2 = o.optDouble("angle2", 0.0).takeIf { it in TARGET_MIN..TARGET_MAX } ?: 0.0,
        note = optStr(o, "note").take(NOTE_MAX),
        history = history.filter { it.at > 0 && it.angle > 0 && it.angle < 90 && it.angle2 >= 0 && it.angle2 < 90 }
            .sortedByDescending { it.at }.take(HISTORY_MAX),
    )
}

private fun readNames(a: JSONArray?): List<String> = if (a == null) emptyList() else
    (0 until a.length()).map { if (a.isNull(it)) "" else a.optString(it).trim().take(KNIFE_NAME_MAX + 6) }
        .filter { it.isNotEmpty() }.take(STONES_MAX)

fun loadStones(p: SharedPreferences): List<Stone> = try {
    readStones(JSONArray(p.getString("stones", "[]")))
} catch (_: JSONException) { emptyList() }

fun saveStones(p: SharedPreferences, list: List<Stone>) {
    p.edit().putString("stones", writeStones(list).toString()).apply()
}

fun writeStones(list: List<Stone>) = JSONArray().apply {
    for (s in list) put(JSONObject().put("id", s.id).put("name", s.name).put("mm", s.mm).put("grit", s.grit))
}

fun readStones(a: JSONArray): List<Stone> = (0 until a.length()).mapNotNull { a.optJSONObject(it) }.mapNotNull { o ->
    val id = optStr(o, "id").trim().take(ID_MAX)
    val name = optStr(o, "name").trim().take(KNIFE_NAME_MAX)
    val mm = parseMm(optStr(o, "mm"))
    if (id.isEmpty() || name.isEmpty() || mm == null) null
    else Stone(id, name, mm, parseGrit(optStr(o, "grit")) ?: 0)
}

fun backupToFile(b: Backup): String = JSONObject().put("app", "knife-angle").put("format", 1)
    .put("knives", writeKnives(b.knives)).put("stones", writeStones(b.stones)).toString(2)

/** Ножі й камені з файлу або null, якщо файл не наш. У файлах версії 1.9 каменів ще немає. */
fun backupFromFile(text: String): Backup? = try {
    val o = JSONObject(text)
    if (o.optString("app") != "knife-angle") null
    else Backup(readKnives(o.getJSONArray("knives")), readStones(o.optJSONArray("stones") ?: JSONArray()))
} catch (_: JSONException) { null }
