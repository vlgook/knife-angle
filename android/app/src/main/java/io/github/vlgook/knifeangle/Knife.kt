package io.github.vlgook.knifeangle

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** [full] – повний кут леза, міряємо половину, [angle] на сторону. У свого ножа є [name], у готового [title]. */
class Knife(val id: String, val full: Double, val title: Int = 0, val name: String = "") {
    val own get() = title == 0
    val angle get() = full / 2
}

val STANDARD_KNIVES = listOf(
    Knife("FILLET", 20.0, R.string.knife_fillet),
    Knife("EDC", 25.0, R.string.knife_edc),
    Knife("JAPANESE", 30.0, R.string.knife_japanese),
    Knife("POCKET", 35.0, R.string.knife_outdoor),
    Knife("EUROPEAN", 40.0, R.string.knife_european),
    Knife("HUNTING", 44.0, R.string.knife_hunting),
    Knife("CLEAVER", 50.0, R.string.knife_cleaver),
)

const val OWN_KNIVES_MAX = 5
const val KNIFE_NAME_MAX = 24

fun loadOwnKnives(p: SharedPreferences): List<Knife> = try {
    val a = JSONArray(p.getString("ownKnives", "[]"))
    (0 until a.length()).map { a.getJSONObject(it) }
        .map { Knife(it.getString("id"), it.getDouble("full"), name = it.getString("name")) }
        .take(OWN_KNIVES_MAX)
} catch (_: JSONException) { emptyList() }

fun saveOwnKnives(p: SharedPreferences, list: List<Knife>) {
    val a = JSONArray()
    for (k in list) a.put(JSONObject().put("id", k.id).put("name", k.name).put("full", k.full))
    p.edit().putString("ownKnives", a.toString()).apply()
}
