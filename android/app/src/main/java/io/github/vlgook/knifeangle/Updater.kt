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

private const val LATEST = "https://api.github.com/repos/vlgook/knife-angle/releases/latest"
private const val DOWNLOADS = "https://github.com/vlgook/knife-angle/releases/download/"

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
        try {
            val c = open(LATEST)
            val json = try {
                if (c.responseCode != 200) return@thread
                JSONObject(c.inputStream.bufferedReader().readText())
            } finally { c.disconnect() }
            val version = json.getString("tag_name").removePrefix("v")
            if (!isNewer(version, BuildConfig.VERSION_NAME)) return@thread
            val assets = json.getJSONArray("assets")
            val apk = (0 until assets.length()).map { assets.getJSONObject(it) }
                .firstOrNull { it.getString("name").endsWith(".apk") } ?: return@thread
            val url = apk.getString("browser_download_url")
            if (!url.startsWith(DOWNLOADS)) return@thread
            val r = Release(version, plain(json.optString("body")), url, apk.optLong("size"))
            ui.post { release = r }
        } catch (e: Exception) {
            Log.i("Updater", "check skipped: $e")
        }
    }

    fun dismiss() {
        cancelled = true
        release = null
        progress = null
        failed = false
    }

    fun download() {
        val r = release ?: return
        cancelled = false
        failed = false
        progress = 0f
        thread(name = "update-download") {
            try {
                val dir = File(context.cacheDir, "updates").apply { deleteRecursively(); mkdirs() }
                val file = File(dir, "Knife-Angle-${r.version}.apk")
                val c = open(r.apk)
                try {
                    if (c.responseCode != 200) throw IOException("HTTP ${c.responseCode}")
                    c.inputStream.use { input ->
                        file.outputStream().use { out ->
                            val buf = ByteArray(64 * 1024)
                            var done = 0L
                            while (true) {
                                val n = input.read(buf)
                                if (n < 0) break
                                if (cancelled) return@thread
                                out.write(buf, 0, n)
                                done += n
                                val p = if (r.size > 0) (done.toFloat() / r.size).coerceAtMost(1f) else 0f
                                ui.post { if (!cancelled) progress = p }
                            }
                        }
                    }
                } finally { c.disconnect() }
                if (r.size > 0 && file.length() != r.size) throw IOException("size ${file.length()} of ${r.size}")
                ui.post { if (!cancelled) { progress = null; install(file) } }
            } catch (e: Exception) {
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
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(release?.apk ?: return)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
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
