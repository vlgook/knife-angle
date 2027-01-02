package io.github.vlgook.knifeangle

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val FILE_MAX = 1_000_000

/** Ножі й камені у файл і назад. Місце вибирає системне вікно, тому дозвіл на файли не потрібен. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FileDialog(m: Meter, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by rememberSaveable { mutableStateOf<String?>(null) }

    val save = rememberLauncherForActivityResult(CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val b = Backup(m.ownKnives, m.stones)
            val ok = withContext(Dispatchers.IO) { write(context, uri, backupToFile(b)) }
            message = if (ok) context.getString(R.string.file_saved, b.knives.size) +
                (if (b.stones.isNotEmpty()) " " + context.getString(R.string.file_stones_saved, b.stones.size) else "") else context.getString(R.string.file_error)
        }
    }
    val load = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val loaded = withContext(Dispatchers.IO) { read(context, uri) }
            message = when (loaded) {
                is ReadResult.Error -> context.getString(R.string.file_error)
                is ReadResult.TooLarge -> context.getString(R.string.file_foreign)
                is ReadResult.Text -> {
                    val b = backupFromFile(loaded.value)
                    if (b == null) context.getString(R.string.file_foreign) else {
                        val r = m.importKnives(b.knives)
                        val s = m.importStones(b.stones)
                        val skipped = r.skipped + s.skipped
                        val limit = if (r.skipped > 0) OWN_KNIVES_MAX else STONES_MAX
                        context.getString(R.string.file_loaded, r.added, r.updated) +
                            (if (b.stones.isNotEmpty()) " " + context.getString(R.string.file_stones_loaded, s.added) else "") +
                            if (skipped > 0) " " + context.getString(R.string.file_skipped, skipped, limit) else ""
                    }
                }
            }
        }
    }
    val noPicker = stringResource(R.string.file_error)
    Window(onClose) {
        Text(stringResource(R.string.file_title), style = MaterialTheme.typography.titleLarge)
        Text(
            message ?: stringResource(R.string.file_about), Modifier.padding(vertical = 8.dp),
            style = if (message != null) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium,
        )
        // на вузькому екрані довгі підписи поруч не вміщаються
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            maxItemsInEachRow = if (narrow()) 1 else 2,
        ) {
            FilledTonalButton(
                { try { load.launch(arrayOf("*/*")) } catch (_: ActivityNotFoundException) { message = noPicker } },
                Modifier.weight(1f),
            ) { Text(stringResource(R.string.file_load), maxLines = 1) }
            Button(
                {
                    val day = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                    try { save.launch("nozhi-$day.json") } catch (_: ActivityNotFoundException) { message = noPicker }
                },
                Modifier.weight(1f), enabled = m.ownKnives.isNotEmpty() || m.stones.isNotEmpty(),
            ) { Text(stringResource(R.string.file_save), maxLines = 1) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClose) { Text(stringResource(R.string.cmp_done)) }
        }
    }
}

private sealed interface ReadResult {
    class Text(val value: String) : ReadResult
    data object TooLarge : ReadResult
    data object Error : ReadResult
}

private fun write(context: Context, uri: Uri, text: String): Boolean = try {
    val out = context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("no stream")
    out.use { it.write(text.toByteArray(Charsets.UTF_8)) }
    true
} catch (e: Exception) {
    Log.w("KnifeFile", "write failed", e)
    false
}

/** Більше мегабайта не читаємо: 30 ножів із повною історією займають менше 200 КБ. */
private fun read(context: Context, uri: Uri): ReadResult = try {
    val input = context.contentResolver.openInputStream(uri) ?: return ReadResult.Error
    input.use { stream ->
        val buf = ByteArray(FILE_MAX)
        var n = 0
        while (n < buf.size) {
            val r = stream.read(buf, n, buf.size - n)
            if (r < 0) break
            n += r
        }
        if (n == buf.size) ReadResult.TooLarge else ReadResult.Text(String(buf, 0, n, Charsets.UTF_8))
    }
} catch (e: Exception) {
    Log.w("KnifeFile", "read failed", e)
    ReadResult.Error
}
