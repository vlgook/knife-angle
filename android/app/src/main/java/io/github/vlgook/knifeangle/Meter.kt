package io.github.vlgook.knifeangle

import android.content.Context
import android.content.SharedPreferences
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt

/** Датчик, обнулення, ціль і сигнал. Поля читає екран. */
class Meter(context: Context) : SensorEventListener {
    private val prefs = context.getSharedPreferences("knife", Context.MODE_PRIVATE)
    private val sensors = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val accel: Sensor? = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    @Suppress("DEPRECATION")
    private val vibrator: Vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
    } else {
        context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    }
    private var tone: ToneGenerator? = null

    private fun hasDouble(key: String): Boolean = prefs.contains("${key}_bits") || prefs.contains(key)

    private fun getDouble(key: String, default: Double, legacyRound100: Boolean = false): Double = when {
        prefs.contains("${key}_bits") -> Double.fromBits(prefs.getLong("${key}_bits", 0L))
        prefs.contains(key) -> prefs.getFloat(key, default.toFloat()).let {
            if (legacyRound100) (it * 100).roundToInt() / 100.0 else it.toDouble()
        }
        else -> default
    }

    private fun SharedPreferences.Editor.putDouble(key: String, v: Double) =
        putLong("${key}_bits", v.toRawBits()).putFloat(key, v.toFloat())

    private fun SharedPreferences.Editor.removeDouble(key: String) =
        remove("${key}_bits").remove(key)

    private val level = Level()
    private val signal = TargetSignal()
    private val guide = VoiceGuide()
    private val pacer = Pacer()
    private val posture = Posture()

    /** Відкрито вимірювання (горизонтально), а не головний екран. */
    var measuring by mutableStateOf(false)
        private set
    private var pins = 0

    fun openMeter() { measuring = true }
    fun closeMeter() { cancel(); measuring = false }

    /** Доки відкрито вікно чи довідку, положення телефона екрана не перемикає. */
    fun pin() { pins++ }
    fun unpin() { pins = (pins - 1).coerceAtLeast(0) }
    val speaker = Speaker(context)

    val hasSensor = accel != null

    /** Поточний нахил ребра до горизонту. */
    var tilt by mutableStateOf<Double?>(null)
        private set
    var zeroing by mutableStateOf(false)
        private set

    /** Нахил площадки до горизонту: точка відліку. */
    var table by mutableStateOf<Double?>(null)
        private set
    var tableAt by mutableLongStateOf(0L)
        private set

    var target by mutableDoubleStateOf(getDouble("target", 20.0))
        private set
    var ownKnives by mutableStateOf(loadOwnKnives(prefs))
        private set
    var knife by mutableStateOf((ownKnives + STANDARD_KNIVES).find { it.id == prefs.getString("knife", "EUROPEAN") })
        private set
    var sound by mutableStateOf(prefs.getBoolean("sound", true))
        private set
    var vibration by mutableStateOf(prefs.getBoolean("vibration", true))
        private set

    var voice by mutableStateOf(prefs.getBoolean("voice", false))
        private set

    /** Звук, що пришвидшується біля цілі. */
    var pacing by mutableStateOf(prefs.getBoolean("pacing", false))
        private set
    var tolerance by mutableDoubleStateOf(getDouble("tolerance", TOLERANCE))
        private set

    fun togglePacing() { pacing = !pacing; prefs.edit().putBoolean("pacing", pacing).apply() }

    fun chooseTolerance(v: Double) {
        tolerance = v
        prefs.edit().putDouble("tolerance", v).apply()
        useTolerance()
    }

    private fun useTolerance() {
        signal.tolerance = tolerance
        guide.tolerance = tolerance
        signal.rearm()
        guide.reset()
    }

    /** Товщина каменя, який зараз на стрижні, мм; 0 – ще не вказано. */
    var stone by mutableDoubleStateOf(getDouble("stone", 0.0, legacyRound100 = true))
        private set
    var stones by mutableStateOf(loadStones(prefs))
        private set
    private var stoneId by mutableStateOf(prefs.getString("stoneId", null))

    /** Камінь зі списку, який зараз на стрижні. */
    val mounted get() = stones.find { it.id == stoneId }

    /** Камені, які ставили після останнього запису заточки. */
    private var used = prefs.getString("usedStones", "").orEmpty().split("\n").filter { it.isNotEmpty() }

    /** Камінь лише з товщиною, без списку. */
    fun saveStone(mm: Double) = putMounted(mm, null)

    fun mount(s: Stone) {
        val now = System.currentTimeMillis()
        val before = if (isFresh(prefs.getLong("usedAt", 0L), now)) used else emptyList()
        putMounted(s.mm, s.id)
        putUsed((before + s.id).distinct(), now)
    }

    private fun putMounted(mm: Double, id: String?) {
        stone = mm
        stoneId = id
        prefs.edit().putDouble("stone", mm).putString("stoneId", id).apply()
    }

    private fun putUsed(ids: List<String>, at: Long) {
        used = ids
        prefs.edit().putString("usedStones", ids.joinToString("\n")).putLong("usedAt", at).apply()
    }

    /** Назви каменів, які потраплять до запису заточки. */
    fun recordStones(): List<String> =
        stonesForRecord(used, prefs.getLong("usedAt", 0L), System.currentTimeMillis(), stoneId)
            .mapNotNull { id -> stones.find { it.id == id }?.label }

    /** Додати камінь або змінити наявний із тим самим номером. */
    fun saveStone(s: Stone) {
        val known = stones.any { it.id == s.id }
        if (!known && stones.size >= STONES_MAX) return
        putStones(if (known) stones.map { if (it.id == s.id) s else it } else stones + s)
        if (s.id == stoneId) putMounted(s.mm, s.id)
    }

    /** Товщина лишається: поправку для наступного каменя ще можна порахувати. */
    fun deleteStone(id: String) {
        putStones(stones.filter { it.id != id })
        if (id == stoneId) putMounted(stone, null)
        if (id in used) putUsed(used.filter { it != id }, prefs.getLong("usedAt", 0L))
    }

    fun importStones(file: List<Stone>): MergedStones = mergeStones(stones, file).also { putStones(it.stones) }

    private fun putStones(list: List<Stone>) {
        stones = sortStones(list)
        saveStones(prefs, stones)
    }

    /** Йде фіксація кута, і вже зафіксований кут, про який питаємо, що з ним робити. */
    var capturing by mutableStateOf(false)
        private set
    var captured by mutableStateOf<Double?>(null)
        private set

    /** Кут першої сторони леза, доки міряємо другу. */
    var side1 by mutableStateOf<Double?>(null)
        private set

    val single get() = knife?.single == true

    /** Ніж із різними кутами сторін: зараз точимо другу. */
    var second by mutableStateOf(false)
        private set

    /** Повний кут: сума двох сторін, а доки другу не виміряно, беремо її ціль. Одна фаска – лише сам кут. */
    fun full(angle: Double): Double {
        val k = knife
        return when {
            single -> angle
            side1 != null -> angle + (side1 ?: 0.0)
            k != null && k.uneven -> angle + (if (second) k.angle else k.angle2)
            else -> angle * 2
        }
    }

    val fullTarget get() = knife?.full ?: (target * 2)

    /** Перейти на іншу сторону ножа з різними кутами. */
    fun chooseSide(two: Boolean) {
        val k = knife?.takeIf { it.uneven } ?: return
        second = two
        target = if (two) k.angle2 else k.angle
        saveTarget()
    }

    val angle: Double?
        get() {
            val z = table ?: return null
            val t = tilt ?: return null
            return edgeAngle(t, z)
        }

    /** Ребро, на якому обнуляли, і чи стоїть телефон зараз на іншому. */
    private var tableEdge = prefs.getInt("tableEdge", 0)
    var reversed by mutableStateOf(false)
        private set

    init {
        // готовий кут могли змінити в новій версії: беремо чинний, а не збережене число
        knife?.let { target = it.angle }
        useTolerance()
        if (hasDouble("table")) {
            table = getDouble("table", 0.0)
            tableAt = prefs.getLong("tableAt", 0L)
        }
        if (hasDouble("side1")) { side1 = getDouble("side1", 0.0); chooseSide(true) }
        forgetOld()
    }

    /** Точка відліку переживає перезапуск застосунку, але не ночівлю. Сторона 1 має свій відлік часу. */
    private fun forgetOld() {
        val now = System.currentTimeMillis()
        if (table != null && !isFresh(tableAt, now)) {
            table = null
            prefs.edit().removeDouble("table").apply()
        }
        if (side1 != null && !isFresh(prefs.getLong("side1At", 0L), now)) rememberSide(null)
    }

    fun start() {
        forgetOld()
        if (voice) speaker.start()
        level.clear()
        accel?.let { sensors.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        // канал будильника: сигнал чути, навіть коли гучність медіа на нулі або телефон без звуку
        tone?.release()
        tone = try { ToneGenerator(AudioManager.STREAM_ALARM, 100) } catch (_: RuntimeException) { null }
    }

    fun stop() {
        sensors.unregisterListener(this)
        zeroing = false
        capturing = false
        tone?.release()
        tone = null
        speaker.stop()
    }

    /** Натискання кнопки хитає телефон, тому відлік береться після паузи, коли він завмер. */
    fun zero() {
        capturing = false
        zeroing = true
        settle()
    }

    /** Зафіксувати кут на стрижні. Телефон тримають рукою, тому чекаємо лише, доки кут перестане повзти. */
    fun capture() {
        zeroing = false
        capturing = true
        settle()
    }

    fun cancel() { zeroing = false; capturing = false }

    private fun settle() {
        level.clear()
        level.mute(SystemClock.elapsedRealtime() + 400)
    }

    fun closeCaptured() { captured = null }

    fun rememberSide(v: Double?) {
        side1 = v
        prefs.edit().apply {
            if (v != null) putDouble("side1", v).putLong("side1At", System.currentTimeMillis()) else removeDouble("side1")
        }.apply()
        chooseSide(v != null)
    }

    fun changeTarget(step: Double) {
        target = stepTarget(target, step)
        knife = null
        saveTarget()
    }

    fun choose(k: Knife) {
        // перша сторона була від іншого ножа
        if (k.id != knife?.id && side1 != null) rememberSide(null)
        target = k.angle
        second = false
        knife = k
        saveTarget()
        // картку могли змінити посеред роботи з другою стороною
        if (side1 != null) chooseSide(true)
    }

    /** Додати свій ніж або змінити наявний із тим самим номером; він одразу стає вибраним. */
    fun saveOwn(k: Knife) {
        val known = ownKnives.any { it.id == k.id }
        if (!known && ownKnives.size >= OWN_KNIVES_MAX) return
        putOwn(if (known) ownKnives.map { if (it.id == k.id) k else it } else ownKnives + k)
        choose(k)
    }

    private fun putOwn(list: List<Knife>) {
        ownKnives = list
        saveOwnKnives(prefs, list)
    }

    /** Записати заточку вибраного свого ножа: сьогодні, під кутом [v]; якщо виміряно обидві сторони, то з обома. */
    fun recordSharpening(v: Double) {
        val first = if (single) null else side1
        val now = System.currentTimeMillis()
        val k = knife?.takeIf { it.own }
            ?.sharpened(Sharpening(now, first ?: v, if (first != null) v else 0.0, recordStones())) ?: return
        putUsed(emptyList(), 0L) // наступний ніж починає свій перелік
        putOwn(ownKnives.map { if (it.id == k.id) k else it })
        knife = k
    }

    fun importKnives(file: List<Knife>): Merged {
        val r = mergeKnives(ownKnives, file)
        putOwn(r.knives)
        knife?.let { k -> if (k.own) knife = r.knives.find { it.id == k.id } }
        return r
    }

    /** Ціль лишається, але вже як «Свій кут». */
    fun deleteOwn(id: String) {
        putOwn(ownKnives.filter { it.id != id })
        if (knife?.id == id) { knife = null; saveTarget() }
    }

    private fun saveTarget() {
        signal.rearm()
        guide.reset()
        prefs.edit().putDouble("target", target).putString("knife", knife?.id ?: "").apply()
    }

    // увімкнення одразу дає зразок сигналу
    fun toggleSound() { sound = !sound; if (sound) playTone(); prefs.edit().putBoolean("sound", sound).apply() }
    fun toggleVibration() { vibration = !vibration; if (vibration) vibrate(SystemClock.elapsedRealtime()); prefs.edit().putBoolean("vibration", vibration).apply() }

    fun toggleVoice() {
        voice = !voice
        prefs.edit().putBoolean("voice", voice).apply()
        if (voice) { guide.reset(); speaker.start(); speaker.sayOn() } else speaker.stop()
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    override fun onSensorChanged(e: SensorEvent) {
        val now = SystemClock.elapsedRealtime()
        if (pins == 0 && !zeroing && !capturing && captured == null)
            posture.update(now, e.values[0].toDouble(), e.values[1].toDouble(), e.values[2].toDouble())?.let { measuring = it }
        level.add(now, e.values[0].toDouble(), e.values[1].toDouble(), e.values[2].toDouble())
        val v = level.value ?: return
        if (zeroing) {
            if (level.stable) {
                zeroing = false
                table = v
                tableEdge = level.edge
                tableAt = System.currentTimeMillis()
                prefs.edit().putDouble("table", v).putLong("tableAt", tableAt).putInt("tableEdge", tableEdge).apply()
                signal.rearm()
                guide.reset()
                beep(now)
                if (voice) speaker.sayZero()
            } else return
        }
        // крок 0,05°, щоб не перемальовувати екран через непомітні зміни
        tilt = (v * 20).roundToInt() / 20.0
        val z = table ?: return
        if (!measuring) return // у руці телефон проходить через будь-які кути
        reversed = otherEdge(level.edge, tableEdge)
        if (capturing) {
            if (level.settled) {
                capturing = false
                if (!reversed) {
                    captured = (edgeAngle(v, z) * 10).roundToInt() / 10.0
                    beep(now)
                }
            }
            return
        }
        if (reversed) return
        val a = edgeAngle(v, z)
        if (signal.update(now, a, target)) beep(now)
        if (pacing && captured == null && pacer.update(now, a, target, tolerance)) tone?.startTone(ToneGenerator.TONE_PROP_BEEP, 50)
        if (voice && captured == null && level.edge != 0) guide.update(now, a, target, level.settled)?.let { speaker.sayShift(it) }
    }

    private fun beep(now: Long) {
        if (sound) playTone()
        if (vibration) vibrate(now)
    }

    private fun playTone() { tone?.startTone(ToneGenerator.TONE_PROP_BEEP2, 400) }

    /** Позначено як будильник: інакше прошивка глушить її разом із віддачею клавіатури. */
    @Suppress("DEPRECATION")
    private fun vibrate(now: Long) {
        if (!vibrator.hasVibrator()) return
        level.mute(now + 600)
        vibrator.vibrate(
            VibrationEffect.createWaveform(longArrayOf(0, 150, 100, 250), -1),
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build(),
        )
    }
}
