package io.github.vlgook.knifeangle

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.roundToInt
import kotlin.math.sqrt

/*
 * Уся математика без імпортів Android, щоб її перевіряли звичайні тести.
 *
 * Телефон торкається деталі довгим боковим ребром, тобто віссю Y акселерометра.
 * Нахил цієї осі до горизонту = asin(gy / |g|). Він не змінюється, коли телефон
 * завалюється на бік навколо самого ребра, тому тримати екран вертикально не обов'язково.
 *
 * Кут заточки = |нахил на стрижні − нахил на площадці|.
 * Постійна похибка датчика входить в обидва виміри й майже повністю віднімається.
 */

const val G = 9.80665

/** Нахил довгого ребра до горизонту, градуси зі знаком (плюс – верх телефона вище). */
fun elevation(x: Double, y: Double, z: Double): Double {
    val m = sqrt(x * x + y * y + z * z)
    if (m < 1e-6) return 0.0
    return asin((y / m).coerceIn(-1.0, 1.0)) * 180.0 / PI
}

fun edgeAngle(rod: Double, table: Double): Double = abs(rod - table)

/**
 * Яке бокове ребро внизу: 1 або -1, 0 – телефон лежить майже плазом.
 * Нахили площадки й стрижня можуть мати різні знаки (площадка часто нахилена до стійки на 5–7°),
 * тому розворот телефона за знаком кута не визначити. А друге ребро внизу видно завжди.
 */
fun edgeDown(x: Double, y: Double, z: Double): Int {
    val k = x / sqrt(x * x + y * y + z * z).coerceAtLeast(1e-6)
    return if (k > 0.3) 1 else if (k < -0.3) -1 else 0
}

fun otherEdge(rod: Int, table: Int): Boolean = rod * table < 0

/**
 * Телефон узяли вертикально чи поставили на ребро. Повертає true (на ребрі) або false (вертикально)
 * один раз, коли нове положення протрималося [holdMs], інакше null. Телефон плазом нічого не змінює.
 * Саме зміна, а не положення: після кнопки «Міряти» телефон ще в руці, і екран не має стрибати назад.
 */
class Posture(private val holdMs: Long = 600) {
    private var known: Boolean? = null
    private var next: Boolean? = null
    private var since = 0L

    fun update(tMs: Long, x: Double, y: Double, z: Double): Boolean? {
        val p = onEdge(x, y, z)
        if (p == null || p == known) { next = null; return null }
        if (p != next) { next = p; since = tMs }
        if (tMs - since < holdMs) return null
        known = p
        next = null
        return p
    }
}

/** На стрижні ребро нахилене щонайбільше на 40° плюс площадка, тому до 49° вважаємо, що телефон на ребрі. */
private fun onEdge(x: Double, y: Double, z: Double): Boolean? {
    val g = sqrt(x * x + y * y + z * z).coerceAtLeast(1e-6)
    return if (abs(x) > 0.65 * g) true else if (y > 0.4 * g && y > 2 * abs(x)) false else null
}

/** Згладжування датчика: середнє за останні [windowMs] і ознака, що телефон лежить нерухомо. */
class Level(private val windowMs: Long = 800) {
    private class S(val t: Long, val x: Double, val y: Double, val z: Double, val e: Double)

    private val q = ArrayDeque<S>()
    private var mutedUntil = Long.MIN_VALUE

    /** Середній нахил або null, доки даних немає. */
    var value: Double? = null
        private set
    var stable = false
        private set
    var edge = 0
        private set

    /** Середнє вже не повзе. Тремтіння руки не заважає, на відміну від [stable]. */
    var settled = false
        private set

    /** Не зважати на датчик до [untilMs]: власна вібрація телефона псує вимір. */
    fun mute(untilMs: Long) { mutedUntil = untilMs }

    fun clear() { q.clear(); stable = false; settled = false }

    fun add(tMs: Long, x: Double, y: Double, z: Double) {
        if (tMs < mutedUntil) return
        // розрив у даних (вібрація, згорнутий застосунок): старі виміри не змішуємо з новими
        if (q.isNotEmpty() && tMs - q.last().t > 300) q.clear()
        q.addLast(S(tMs, x, y, z, elevation(x, y, z)))
        while (tMs - q.first().t > windowMs) q.removeFirst()

        value = mean(q)
        edge = edgeDown(q.sumOf { it.x }, q.sumOf { it.y }, q.sumOf { it.z })
        stable = isStable()
    }

    private fun mean(s: List<S>): Double =
        elevation(s.sumOf { it.x } / s.size, s.sumOf { it.y } / s.size, s.sumOf { it.z } / s.size)

    private fun isStable(): Boolean {
        val n = q.size
        settled = false
        if (n < 10 || q.last().t - q.first().t < windowMs * 8 / 10) return false
        val m = q.sumOf { it.e } / n
        val sd = sqrt(q.sumOf { (it.e - m) * (it.e - m) } / n)
        val drift = abs(mean(q.subList(0, n / 2)) - mean(q.subList(n / 2, n)))
        settled = drift < 0.5
        val g = q.sumOf { sqrt(it.x * it.x + it.y * it.y + it.z * it.z) } / n
        return sd < 0.6 && drift < 0.25 && abs(g - G) < 1.0
    }
}

/**
 * Сигнал лунає один раз, коли згладжений кут протримався в допуску [holdMs], і знову – лише після
 * виходу з нього. Повної нерухомості не вимагаємо: телефон тримають у руці, він завжди тремтить.
 */
class TargetSignal(var tolerance: Double = TOLERANCE, private val holdMs: Long = 250) {
    private var armed = true
    private var since = -1L

    fun update(tMs: Long, angle: Double, target: Double): Boolean {
        val d = abs(angle - target)
        val moving = if (armed) within(d, tolerance) else d > tolerance + 0.3
        if (!moving) { since = -1L; return false }
        if (since < 0) since = tMs
        if (tMs - since < holdMs) return false
        since = -1L
        armed = !armed
        return !armed
    }

    fun rearm() { armed = true; since = -1L }
}

/** Допуск сигналу за замовчуванням; він же – межа, коли дві сторони леза вважаємо однаковими. */
const val TOLERANCE = 0.5
val TOLERANCES = listOf(0.5, 1.0, 2.0)

/** Різниця [d] у допуску. Рахуємо з точністю екрана: якщо написано «2,0°», то для ±2° це вже ціль. */
fun within(d: Double, tolerance: Double): Boolean = abs(d) < tolerance + 0.05
const val TARGET_MIN = 7.5
const val TARGET_MAX = 40.0

fun stepTarget(v: Double, step: Double): Double =
    ((v + step) * 2).roundToInt().div(2.0).coerceIn(TARGET_MIN, TARGET_MAX)

/** Кут на сторону, який увів користувач: «17», «17,5», «17.5°». Поза межами цілі – null. */
fun parseAngle(text: String): Double? {
    val v = text.trim().removeSuffix("°").trim().replace(',', '.').toDoubleOrNull() ?: return null
    val r = (v * 10).let { if (it.isFinite()) kotlin.math.round(it) / 10 else return null }
    return if (r in TARGET_MIN..TARGET_MAX) r else null
}

/** Обнулення й перша сторона дійсні 12 годин: далі точилку могли переставити, а ніж узяти інший. */
fun isFresh(at: Long, now: Long): Boolean = now - at in 0..12 * 3600_000L

/** Товщина каменя в міліметрах, яку ввів користувач, або null. */
fun parseMm(text: String): Double? =
    text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it in 0.1..60.0 }

/**
 * На скільки міліметрів посунути напрямну по стійці після заміни каменя (плюс – вгору), щоб кут лишився.
 *
 * Робоча поверхня каменя паралельна стрижню. Новий камінь товщий на d, отже й стрижень біля леза має
 * стояти на d далі від кромки, упоперек себе. По вертикальній стійці це d / cos(нахилу стрижня).
 * Нахил беремо рівним цілі: площадка додає чи віднімає 5–7°, а це менше ніж 0,1 мм на міліметр різниці.
 */
fun guideShift(oldMm: Double, newMm: Double, angle: Double): Double =
    (newMm - oldMm) / kotlin.math.cos(angle * PI / 180.0)

/**
 * Коли й що казати вголос. Повертає різницю до цілі (плюс – підняти, 0 – кут виставлено) або null, якщо мовчати.
 * Говорить лише про зміни: телефон, покладений на стіл, не повторює те саме.
 */
class VoiceGuide(private val pauseMs: Long = 2500) {
    private var last: Double? = null
    private var lastAt = Long.MIN_VALUE / 2

    var tolerance = TOLERANCE

    fun reset() { last = null }

    fun update(tMs: Long, angle: Double, target: Double, settled: Boolean): Double? {
        val d = target - angle
        // менше 2° – телефон ще на площадці; понад 25° від цілі – його взяли в руки
        if (!settled || angle < 2 || abs(d) > 25) return null
        val ok = within(d, tolerance)
        val l = last
        if (ok) { if (l == 0.0) return null } else {
            if (tMs - lastAt < pauseMs) return null
            if (l == 0.0 && abs(d) <= tolerance + 0.3) return null
            if (l != null && l != 0.0 && abs(d - l) < 0.4) return null
        }
        last = if (ok) 0.0 else d
        lastAt = tMs
        return last
    }
}

/** Різниця в половинах градуса для голосу, щонайменше одна. */
fun halfDegrees(d: Double): Int = (abs(d) * 2).roundToInt().coerceAtLeast(1)

/**
 * Парктронік: що ближче до цілі, то частіше сигнал. У допуску мовчить, там звучить звичайний сигнал цілі.
 * Якщо кут не міняється [idleMs], теж замовкає: телефон просто стоїть.
 */
class Pacer(private val range: Double = 6.0, private val idleMs: Long = 4000) {
    private var lastTick = Long.MIN_VALUE / 2
    private var movedAt = Long.MIN_VALUE / 2
    private var anchor = Double.NaN

    fun update(tMs: Long, angle: Double, target: Double, tolerance: Double): Boolean {
        if (anchor.isNaN() || abs(angle - anchor) > 0.3) { anchor = angle; movedAt = tMs }
        val off = abs(angle - target) - tolerance
        // менше 2° – телефон ще на площадці
        if (angle < 2 || within(angle - target, tolerance) || off > range || tMs - movedAt > idleMs) return false
        if (tMs - lastTick < interval(off)) return false
        lastTick = tMs
        return true
    }

    /** 120 мс біля самого допуску, 900 мс на краю [range]. */
    fun interval(off: Double): Long = (120 + 780 * (off / range).coerceIn(0.0, 1.0)).toLong()
}

/** Розмір стрілки «вище-нижче», 0.4..1: що далі від цілі, то більша. */
fun arrowSize(d: Double): Float = (0.4 + 0.6 * (abs(d) / 10).coerceAtMost(1.0)).toFloat()
