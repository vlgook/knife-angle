package io.github.vlgook.knifeangle

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

private const val REPO = "https://github.com/vlgook/knife-angle"
private const val API = "https://api.github.com/repos/vlgook/knife-angle/releases/latest"

/**
 * Перевірка нової версії на GitHub під час кожного запуску.
 * Без інтернету мовчить. APK качається в кеш, далі працює системний інсталятор:
 * він сам звіряє підпис з уже встановленим застосунком.
 */
class Updater(private val context: Context) {
    class Release(val version: String, val notes: String, val apk: String, val size: Long)

    private val ui = Handler(Looper.getMainLooper())
    @Volatile private var cancelled = false

    var release by mutableStateOf<Release?>(null)
        private set
    /** Частка завантаженого 0..1 або null, коли нічого не качається. */
    var progress by mutableStateOf<Float?>(null)
        private set
    var failed by mutableStateOf(false)
        private set

    fun check() = thread(name = "update-check") {
        val r = attempt { fromApi() } ?: attempt { fromPage() } ?: return@thread
        if (isNewer(r.version, BuildConfig.VERSION_NAME)) ui.post { release = r }
    }

    private fun attempt(find: () -> Release): Release? = try { find() } catch (e: Exception) {
        Log.i("Updater", "check: $e")
        null
    }

    private fun fromApi(): Release {
        val c = open(API)
        val json = try {
            if (c.responseCode != 200) throw IOException("API HTTP ${c.responseCode}")
            JSONObject(c.inputStream.bufferedReader().readText())
        } finally { c.disconnect() }
        val assets = json.getJSONArray("assets")
        val apk = (0 until assets.length()).map { assets.getJSONObject(it) }.first { it.getString("name").endsWith(".apk") }
        val url = apk.getString("browser_download_url")
        if (!url.startsWith("$REPO/releases/download/")) throw IOException("unexpected address")
        return Release(json.getString("tag_name").removePrefix("v"), plain(json.optString("body")), url, apk.optLong("size"))
    }

    /**
     * API дає 60 запитів на годину на одну IP-адресу, а в мобільного оператора її ділять тисячі абонентів.
     * Сторінка останнього релізу такого ліміту не має: вона переспрямовує на адресу з номером версії.
     */
    private fun fromPage(): Release {
        val c = open("$REPO/releases/latest")
        val to = try {
            c.instanceFollowRedirects = false
            c.requestMethod = "HEAD"
            c.responseCode
            c.getHeaderField("Location") ?: throw IOException("no redirect")
        } finally { c.disconnect() }
        val v = Regex("/releases/tag/v([0-9.]+)$").find(to)?.groupValues?.get(1) ?: throw IOException("no version in $to")
        return Release(v, "", "$REPO/releases/download/v$v/Knife-Angle.apk", 0)
    }

    fun dismiss() {
        cancelled = true
        release = null
        progress = null
        failed = false
    }

    fun download() {
        val r = release ?: return
        if (progress != null) return
        cancelled = false
        failed = false
        progress = 0f
        thread(name = "update-download") {
            var file: File? = null
            try {
                val dir = File(context.cacheDir, "updates").apply { deleteRecursively(); mkdirs() }
                val target = File(dir, "Knife-Angle-${r.version}.apk")
                file = target
                val c = open(r.apk)
                val size: Long
                try {
                    if (c.responseCode != 200) throw IOException("HTTP ${c.responseCode}")
                    size = if (r.size > 0) r.size else c.contentLengthLong
                    c.inputStream.use { input ->
                        target.outputStream().use { out ->
                            val buf = ByteArray(64 * 1024)
                            var done = 0L
                            while (true) {
                                val n = input.read(buf)
                                if (n < 0) break
                                if (cancelled) {
                                    target.delete()
                                    return@thread
                                }
                                out.write(buf, 0, n)
                                done += n
                                val p = if (size > 0) (done.toFloat() / size).coerceAtMost(1f) else 0f
                                ui.post { if (!cancelled) progress = p }
                            }
                        }
                    }
                } finally { c.disconnect() }
                if (size > 0 && target.length() != size) throw IOException("size ${target.length()} of $size")
                ui.post { if (!cancelled) { progress = null; install(target) } }
            } catch (e: Exception) {
                file?.delete()
                Log.w("Updater", "download failed", e)
                ui.post { if (!cancelled) { progress = null; failed = true } }
            }
        }
    }

    private fun install(file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val i = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(i)
        } catch (_: ActivityNotFoundException) {
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(release?.apk ?: return)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: ActivityNotFoundException) {
                failed = true
            }
        }
    }

    private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 8000
        readTimeout = 15000
        setRequestProperty("User-Agent", "KnifeAngle/${BuildConfig.VERSION_NAME}")
    }

    /** Нотатки релізу без розмітки Markdown. */
    private fun plain(md: String) = md.replace("\r", "").replace(Regex("(?m)^- "), "• ").replace(Regex("[*`]"), "").trim()
}
