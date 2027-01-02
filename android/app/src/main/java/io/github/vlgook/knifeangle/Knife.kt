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
            for (h in k.history) put(JSONObject().put("at", h.at).put("angle", h.angle).put("angle2", h.angle2))
        }))
}

/** Записи, у яких немає назви або кут поза межами, пропускаємо: файл могли правити руками. */
fun readKnives(a: JSONArray): List<Knife> = (0 until a.length()).mapNotNull { a.optJSONObject(it) }.mapNotNull(::readKnife)

private fun readKnife(o: JSONObject): Knife? {
    val id = o.optString("id")
    val name = o.optString("name").trim().take(KNIFE_NAME_MAX)
    val angle = o.optDouble("full", 0.0) / 2
    if (id.isEmpty() || name.isEmpty() || STANDARD_KNIVES.any { it.id == id } || angle !in TARGET_MIN..TARGET_MAX) return null
    val list = o.optJSONArray("history")
    val history = if (list != null) (0 until list.length()).mapNotNull { list.optJSONObject(it) }.map {
        Sharpening(it.optLong("at"), it.optDouble("angle", 0.0), it.optDouble("angle2", 0.0))
    } else listOf(Sharpening(o.optLong("doneAt"), o.optDouble("doneAngle", 0.0))) // 1.7–1.8: лише остання заточка
    return Knife(
        id, angle, name = name, single = o.optBoolean("single"),
        angle2 = o.optDouble("angle2", 0.0).takeIf { it in TARGET_MIN..TARGET_MAX } ?: 0.0,
        note = o.optString("note").take(NOTE_MAX),
        history = history.filter { it.at > 0 && it.angle > 0 && it.angle < 90 && it.angle2 >= 0 && it.angle2 < 90 }
            .sortedByDescending { it.at }.take(HISTORY_MAX),
    )
}

fun knivesToFile(list: List<Knife>): String =
    JSONObject().put("app", "knife-angle").put("format", 1).put("knives", writeKnives(list)).toString(2)

/** Ножі з файлу або null, якщо файл не наш. */
fun knivesFromFile(text: String): List<Knife>? = try {
    val o = JSONObject(text)
    if (o.optString("app") != "knife-angle") null else readKnives(o.getJSONArray("knives"))
} catch (_: JSONException) { null }
