package io.github.vlgook.knifeangle

import android.content.Context
import android.media.AudioAttributes
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/**
 * Голосові підказки системним синтезатором телефона.
 * Лише голос, що працює без мережі: онлайновий надсилав би фрази на чужий сервер.
 */
class Speaker(private val context: Context) {
    private val ui = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var ready = false
    private var pending: String? = null

    /** У телефоні немає офлайнового голосу потрібною мовою. */
    var missing by mutableStateOf(false)
        private set

    fun start() {
        if (tts != null) return
        // відповідь може прийти ще до кінця конструктора, тому обробляємо її окремим кроком
        var created: TextToSpeech? = null
        created = TextToSpeech(context) { status -> ui.post { setUp(created, status) } }
        tts = created
    }

    fun stop() {
        tts?.shutdown()
        tts = null
        ready = false
        pending = null
    }

    private fun setUp(instance: TextToSpeech?, status: Int) {
        val t = tts ?: return
        if (instance !== t) return
        // тексти є українською, для решти мов телефона – англійською
        val lang = if (context.resources.configuration.locales[0].language == "uk") Locale.forLanguageTag("uk-UA") else Locale.US
        ready = status == TextToSpeech.SUCCESS && t.setLanguage(lang) >= TextToSpeech.LANG_AVAILABLE && offline(t, lang)
        missing = !ready
        Log.i("Voice", "ready=$ready lang=${lang.language}")
        if (!ready) return
        t.setAudioAttributes(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build(),
        )
        pending?.let { say(it) }
        pending = null
    }

    private fun offline(t: TextToSpeech, lang: Locale): Boolean = try {
        fun usable(v: android.speech.tts.Voice) =
            v.locale.language == lang.language && !v.isNetworkConnectionRequired &&
                TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in v.features
        val current = t.voice
        if (current != null && usable(current)) true
        else {
            val v = t.voices?.firstOrNull(::usable)
            v != null && t.setVoice(v) == TextToSpeech.SUCCESS
        }
    } catch (_: RuntimeException) { false }

    private fun say(text: String) {
        Log.i("Voice", text)
        if (ready) tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "hint") else pending = text
    }

    fun sayOn() = say(context.getString(R.string.voice_on))
    fun sayZero() = say(context.getString(R.string.voice_zero))

    /** [d] – різниця до цілі: плюс – підняти, мінус – опустити, 0 – кут виставлено. */
    fun sayShift(d: Double) {
        if (d == 0.0) return say(context.getString(R.string.voice_ok))
        val half = halfDegrees(d)
        val n = half / 2
        val amount = when {
            half == 1 -> context.getString(R.string.voice_half)
            half == 3 -> context.getString(R.string.voice_one_and_half)
            half % 2 == 0 -> context.resources.getQuantityString(R.plurals.voice_whole, n, n)
            else -> context.resources.getQuantityString(R.plurals.voice_and_half, n, n)
        }
        say(context.getString(if (d > 0) R.string.voice_up else R.string.voice_down, amount))
    }
}
