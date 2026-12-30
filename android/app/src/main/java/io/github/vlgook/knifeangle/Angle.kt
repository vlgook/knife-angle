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
 * Телефон розвернули іншим кінцем: нахили мають різні знаки, і кути додаються замість відніматися.
 * Малі нахили площадки не рахуємо: там знак може змінити звичайний шум.
 */
fun looksReversed(rod: Double, table: Double): Boolean =
    abs(rod) > 5.0 && abs(table) > 3.0 && rod * table < 0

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

    /** Не зважати на датчик до [untilMs]: власна вібрація телефона псує вимір. */
    fun mute(untilMs: Long) { mutedUntil = untilMs }

    fun clear() { q.clear(); stable = false }

    fun add(tMs: Long, x: Double, y: Double, z: Double) {
        if (tMs < mutedUntil) return
        // розрив у даних (вібрація, згорнутий застосунок): старі виміри не змішуємо з новими
        if (q.isNotEmpty() && tMs - q.last().t > 300) q.clear()
        q.addLast(S(tMs, x, y, z, elevation(x, y, z)))
        while (tMs - q.first().t > windowMs) q.removeFirst()

        value = mean(q)
        stable = isStable()
    }

    private fun mean(s: List<S>): Double =
        elevation(s.sumOf { it.x } / s.size, s.sumOf { it.y } / s.size, s.sumOf { it.z } / s.size)

    private fun isStable(): Boolean {
        val n = q.size
        if (n < 10 || q.last().t - q.first().t < windowMs * 8 / 10) return false
        val m = q.sumOf { it.e } / n
        val sd = sqrt(q.sumOf { (it.e - m) * (it.e - m) } / n)
        val drift = abs(mean(q.subList(0, n / 2)) - mean(q.subList(n / 2, n)))
        val g = q.sumOf { sqrt(it.x * it.x + it.y * it.y + it.z * it.z) } / n
        return sd < 0.6 && drift < 0.25 && abs(g - G) < 1.0
    }
}

/**
 * Сигнал лунає один раз, коли згладжений кут протримався в допуску [holdMs], і знову – лише після
 * виходу з нього. Повної нерухомості не вимагаємо: телефон тримають у руці, він завжди тремтить.
 */
class TargetSignal(private val tolerance: Double = TOLERANCE, private val holdMs: Long = 250) {
    private var armed = true
    private var since = -1L

    fun update(tMs: Long, angle: Double, target: Double): Boolean {
        val d = abs(angle - target)
        val moving = if (armed) d <= tolerance else d > tolerance + 0.3
        if (!moving) { since = -1L; return false }
        if (since < 0) since = tMs
        if (tMs - since < holdMs) return false
        since = -1L
        armed = !armed
        return !armed
    }

    fun rearm() { armed = true; since = -1L }
}

const val TOLERANCE = 0.5
const val TARGET_MIN = 8.0
const val TARGET_MAX = 40.0

fun stepTarget(v: Double, step: Double): Double =
    ((v + step) * 2).roundToInt().div(2.0).coerceIn(TARGET_MIN, TARGET_MAX)
