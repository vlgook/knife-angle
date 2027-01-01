package io.github.vlgook.knifeangle

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * [angle] – кут на сторону. У свого ножа є [name], у готового [title].
 * [single] – фаска лише з одного боку (янагіба, деба, стамеска): повний кут не подвоюється.
 * [doneAt] і [doneAngle] – коли й під яким кутом свій ніж заточено востаннє, 0 – не записано.
 */
data class Knife(
    val id: String, val angle: Double, val title: Int = 0, val name: String = "",
    val doneAt: Long = 0, val doneAngle: Double = 0.0, val single: Boolean = false,
) {
    val own get() = title == 0
}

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

const val OWN_KNIVES_MAX = 5
const val KNIFE_NAME_MAX = 24

// Версії до 1.5.1 показували повний кут і так його й зберігали. Формат лишився: "full" – подвоєний кут на сторону.
fun loadOwnKnives(p: SharedPreferences): List<Knife> = try {
    val a = JSONArray(p.getString("ownKnives", "[]"))
    (0 until a.length()).map { a.getJSONObject(it) }
        .map { Knife(it.getString("id"), it.getDouble("full") / 2, name = it.getString("name"),
            doneAt = it.optLong("doneAt"), doneAngle = it.optDouble("doneAngle", 0.0), single = it.optBoolean("single")) }
        .take(OWN_KNIVES_MAX)
} catch (_: JSONException) { emptyList() }

fun saveOwnKnives(p: SharedPreferences, list: List<Knife>) {
    val a = JSONArray()
    for (k in list) a.put(JSONObject().put("id", k.id).put("name", k.name).put("full", k.angle * 2)
        .put("doneAt", k.doneAt).put("doneAngle", k.doneAngle).put("single", k.single))
    p.edit().putString("ownKnives", a.toString()).apply()
}
