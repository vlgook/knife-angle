package io.github.vlgook.knifeangle

// Картка ножа без імпортів Android, щоб злиття списків перевіряли звичайні тести.

const val OWN_KNIVES_MAX = 30
const val KNIFE_NAME_MAX = 24
const val NOTE_MAX = 200
const val HISTORY_MAX = 50
const val STONES_MAX = 30

/**
 * Одна заточка: коли й під яким кутом. [angle2] – друга сторона, 0 – не міряли окремо.
 * [stones] – назви каменів на той день: камінь можуть видалити, а запис лишиться.
 */
data class Sharpening(val at: Long, val angle: Double, val angle2: Double = 0.0, val stones: List<String> = emptyList())

/** Камінь: [mm] – товщина разом з основою, [grit] – зернистість, 0 – не вказано. */
data class Stone(val id: String, val name: String, val mm: Double, val grit: Int = 0) {
    /** «Shapton 1000». Зернистість, яка вже є в назві, не повторюємо. */
    val label get() = if (grit == 0 || Regex("\\d+").findAll(name).any { it.value == "$grit" }) name else "$name $grit"
}

/** Зернистість, яку ввів користувач: порожньо – 0, не число – null. */
fun parseGrit(text: String): Int? =
    if (text.isBlank()) 0 else text.trim().toIntOrNull()?.takeIf { it in 1..99_999 }

/** Від грубого до тонкого, без зернистості – в кінці. */
fun sortStones(list: List<Stone>) = list.sortedBy { if (it.grit == 0) Int.MAX_VALUE else it.grit }

/**
 * Які камені записати до заточки: ті, що ставили після попередньої ([used], востаннє о [usedAt]).
 * Якщо давно нічого не міняли, то камінь, який лишився на стрижні.
 */
fun stonesForRecord(used: List<String>, usedAt: Long, now: Long, mounted: String?): List<String> =
    if (used.isNotEmpty() && isFresh(usedAt, now)) used else listOfNotNull(mounted)

/** Вміст файлу. */
class Backup(val knives: List<Knife>, val stones: List<Stone>)

class MergedStones(val stones: List<Stone>, val added: Int, val skipped: Int)

/** Камені з файлу: наявних не чіпаємо, такий самий камінь удруге не додаємо. */
fun mergeStones(mine: List<Stone>, file: List<Stone>, max: Int = STONES_MAX): MergedStones {
    val out = mine.toMutableList()
    var skipped = 0
    for (s in file) {
        if (out.any { it.id == s.id || it.copy(id = s.id) == s }) continue
        if (out.size < max) out += s else skipped++
    }
    return MergedStones(sortStones(out), out.size - mine.size, skipped)
}

/**
 * [angle] – кут на сторону. У свого ножа є [name], у готового [title].
 * [angle2] – інший кут другої сторони, 0 – сторони однакові.
 * [single] – фаска лише з одного боку (янагіба, деба, стамеска): повний кут не подвоюється.
 * [history] – заточки, найновіша перша.
 */
data class Knife(
    val id: String, val angle: Double, val title: Int = 0, val name: String = "",
    val single: Boolean = false, val angle2: Double = 0.0, val note: String = "",
    val history: List<Sharpening> = emptyList(),
) {
    val own get() = title == 0
    val uneven get() = angle2 > 0 && !single

    /** Повний кут леза. */
    val full get() = if (single) angle else angle + (if (uneven) angle2 else angle)

    fun sharpened(s: Sharpening) = copy(history = (listOf(s) + history).take(HISTORY_MAX))
}

/** Що вийшло після завантаження файлу. */
class Merged(val knives: List<Knife>, val added: Int, val updated: Int, val skipped: Int)

/**
 * Додати ножі з файлу до тих, що в телефоні. Для ножа, який уже є, нічого не затираємо:
 * беремо з файлу лише заточки, яких бракує. Що не вмістилося в [max], рахуємо пропущеним.
 */
fun mergeKnives(mine: List<Knife>, file: List<Knife>, max: Int = OWN_KNIVES_MAX): Merged {
    val out = mine.toMutableList()
    var added = 0
    var updated = 0
    var skipped = 0
    for (k in file.distinctBy { it.id }) {
        val i = out.indexOfFirst { it.id == k.id }
        if (i >= 0) {
            val all = (out[i].history + k.history).distinctBy { it.at }.sortedByDescending { it.at }.take(HISTORY_MAX)
            if (all != out[i].history) { out[i] = out[i].copy(history = all); updated++ }
        } else if (out.size < max) { out += k; added++ } else skipped++
    }
    return Merged(out, added, updated, skipped)
}
