package io.github.vlgook.knifeangle

import android.text.format.DateFormat
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private const val FAN = 45f

@Composable
internal fun deg(v: Double): String {
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    return String.format(locale, "%.1f°", v)
}

@Composable
fun MeterScreen(m: Meter) {
    var help by rememberSaveable { mutableStateOf(false) }
    if (help) {
        HelpScreen { help = false }
        return
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Row(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GaugeCard(m, Modifier.weight(1f).fillMaxHeight())
            Controls(m, Modifier.weight(1.12f).fillMaxHeight()) { help = true }
        }
    }
}

@Composable
private fun GaugeCard(m: Meter, modifier: Modifier) {
    val angle = m.angle
    val hit = angle != null && !m.zeroing && !m.reversed && abs(angle - m.target) <= TOLERANCE
    val scheme = MaterialTheme.colorScheme
    val bg by animateColorAsState(if (hit) scheme.primaryContainer else scheme.surfaceContainer, label = "bg")
    val fg = if (hit) scheme.onPrimaryContainer else scheme.onSurface

    Surface(modifier, shape = MaterialTheme.shapes.extraLarge, color = bg, contentColor = fg) {
        Box(Modifier.fillMaxSize().padding(20.dp)) {
            Fan(angle, m.target, hit, Modifier.fillMaxSize())
            Column {
                Text(
                    if (angle != null) deg(angle) else "–",
                    fontSize = 60.sp, lineHeight = 62.sp, fontWeight = FontWeight.Medium,
                    style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"),
                )
                if (angle != null) {
                    Text(stringResource(R.string.per_side), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        stringResource(R.string.full_angle, deg(angle * 2)),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
    }
}

/** Віяло 0–45°: горизонталь – площадка, товста лінія – стрижень, сектор – ціль із допуском. */
@Composable
private fun Fan(angle: Double?, target: Double, hit: Boolean, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val label = MaterialTheme.typography.labelMedium.copy(color = LocalContentColor.current)
    val zone = if (hit) c.primary.copy(alpha = 0.45f) else c.tertiary.copy(alpha = 0.45f)
    val base = LocalContentColor.current
    Canvas(modifier) {
        val labelH = 18.dp.toPx()
        val pivot = Offset(6.dp.toPx(), size.height - labelH - 6.dp.toPx())
        val s45 = sin(Math.toRadians(FAN.toDouble())).toFloat()
        val r = min(size.width - pivot.x - 30.dp.toPx(), (pivot.y - labelH) / s45)
        fun at(deg: Float, k: Float): Offset {
            val a = Math.toRadians(deg.toDouble())
            return Offset(pivot.x + r * k * cos(a).toFloat(), pivot.y - r * k * sin(a).toFloat())
        }
        val box = Offset(pivot.x - r, pivot.y - r)
        val d = Size(2 * r, 2 * r)

        drawArc(base.copy(alpha = 0.25f), -FAN, FAN, false, box, d, style = Stroke(2.dp.toPx()))
        // сектор допуску малюємо не вужчим за 2°, інакше його не видно
        val half = maxOf(TOLERANCE.toFloat(), 1f)
        drawArc(zone, -(target.toFloat() + half), 2 * half, true, box, d)
        for (t in 0..FAN.toInt() step 5) {
            val major = t % 10 == 0
            drawLine(base.copy(alpha = 0.5f), at(t.toFloat(), if (major) 0.95f else 0.975f), at(t.toFloat(), 1f), 2.dp.toPx())
            if (major && t > 0) {
                val txt = measurer.measure("$t", label)
                val p = at(t.toFloat(), 1f)
                drawText(txt, topLeft = Offset(p.x + 5.dp.toPx(), p.y - txt.size.height / 2f))
            }
        }
        drawLine(base.copy(alpha = 0.6f), pivot, at(0f, 1f), 4.dp.toPx(), StrokeCap.Round)
        if (angle != null) {
            val a = angle.toFloat().coerceIn(0f, FAN)
            drawLine(c.primary, pivot, at(a, 0.93f), 8.dp.toPx(), StrokeCap.Round)
        }
        drawCircle(base, 5.dp.toPx(), pivot)
    }
}

@Composable
private fun Controls(m: Meter, modifier: Modifier, onHelp: () -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.app_name),
                Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, maxLines = 1,
            )
            FilledTonalIconToggleButton(m.sound, { m.toggleSound() }) {
                Icon(painterResource(if (m.sound) R.drawable.ic_sound else R.drawable.ic_sound_off), stringResource(R.string.sound))
            }
            FilledTonalIconToggleButton(m.vibration, { m.toggleVibration() }) {
                Icon(painterResource(R.drawable.ic_vibration), stringResource(R.string.vibration))
            }
            IconButton(onHelp) { Icon(painterResource(R.drawable.ic_help), stringResource(R.string.help)) }
        }

        // підказка поза прокруткою: її має бути видно на будь-якому екрані
        Column {
            Text(advice(m), style = MaterialTheme.typography.bodyLarge,
                // місце на два рядки, щоб розкладка не стрибала; зі збільшеним шрифтом його бракує
                minLines = if (LocalConfiguration.current.fontScale > 1.15f) 1 else 2)
            TableLine(m)
        }

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.target), style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringResource(R.string.target_full, deg(m.target * 2)),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FilledTonalIconButton({ m.changeTarget(-0.5) }) {
                    Icon(painterResource(R.drawable.ic_minus), stringResource(R.string.less))
                }
                Text(
                    deg(m.target), Modifier.widthIn(min = 76.dp),
                    style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, maxLines = 1,
                )
                FilledTonalIconButton({ m.changeTarget(0.5) }) {
                    Icon(painterResource(R.drawable.ic_plus), stringResource(R.string.more))
                }
            }
            KnifeList(m)
        }

        if (m.table == null || m.zeroing) Button({ m.zero() }, Modifier.fillMaxWidth().height(52.dp), enabled = m.hasSensor) {
            ZeroLabel(m)
        } else FilledTonalButton({ m.zero() }, Modifier.fillMaxWidth().height(52.dp)) { ZeroLabel(m) }
    }
}

/**
 * Вибір ножа. Список відкривається вікном посеред екрана: випадному меню в горизонтальному
 * положенні бракує висоти, видно лише два рядки. Після «−» і «+» тут стоїть «Свій кут».
 */
@Composable
private fun KnifeList(m: Meter) {
    var open by rememberSaveable { mutableStateOf(false) }
    val k = m.knife
    OutlinedButton(
        { open = true }, Modifier.fillMaxWidth().height(48.dp),
        shape = MaterialTheme.shapes.large, contentPadding = PaddingValues(start = 16.dp, end = 12.dp),
    ) {
        Text(
            if (k != null) "${stringResource(k.title)} ${k.full}°" else stringResource(R.string.knife_custom),
            Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1,
        )
        Icon(painterResource(R.drawable.ic_drop_down), stringResource(R.string.knife_list))
    }
    if (open) Dialog({ open = false }) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.width(320.dp).verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
                Text(
                    stringResource(R.string.knife_list), Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                for (x in Knife.entries) Row(
                    Modifier
                        .fillMaxWidth()
                        .background(if (x == k) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                        .selectable(x == k, role = Role.RadioButton) { m.choose(x); open = false }
                        .heightIn(min = 44.dp)
                        .padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(x.title), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Text("${x.full}°", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun ZeroLabel(m: Meter) {
    if (m.zeroing) CircularProgressIndicator(
        Modifier.padding(end = 12.dp).size(20.dp), color = LocalContentColor.current, strokeWidth = 2.dp,
    )
    Text(
        stringResource(if (m.zeroing) R.string.hold_still else R.string.zero),
        style = MaterialTheme.typography.titleMedium,
    )
}

@Composable
private fun advice(m: Meter): String {
    val tilt = m.tilt
    val table = m.table
    val a = m.angle
    return when {
        !m.hasSensor -> stringResource(R.string.no_sensor)
        m.zeroing -> stringResource(R.string.advice_zeroing)
        a == null || tilt == null || table == null -> stringResource(R.string.advice_zero)
        m.reversed -> stringResource(R.string.advice_reversed)
        a < 2.0 -> stringResource(R.string.advice_move)
        abs(a - m.target) <= TOLERANCE -> stringResource(R.string.advice_ok)
        a < m.target -> stringResource(R.string.advice_up, deg(m.target - a))
        else -> stringResource(R.string.advice_down, deg(a - m.target))
    }
}

@Composable
private fun TableLine(m: Meter) {
    val table = m.table
    val tilt = m.tilt
    val text = if (table != null) {
        val time = DateFormat.getTimeFormat(LocalContext.current).format(Date(m.tableAt))
        stringResource(R.string.table_line, deg(abs(table)), time)
    } else if (tilt != null) stringResource(R.string.tilt_line, deg(abs(tilt)))
    else return
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Під час запуску: нова версія є на GitHub. */
@Composable
fun UpdateDialog(u: Updater) {
    val r = u.release ?: return
    val p = u.progress
    AlertDialog(
        onDismissRequest = {},
        confirmButton = {
            TextButton({ u.download() }, enabled = p == null) {
                Text(stringResource(if (u.failed) R.string.retry else R.string.update))
            }
        },
        dismissButton = { TextButton({ u.dismiss() }) { Text(stringResource(if (p == null) R.string.later else R.string.cancel)) } },
        title = { Text(stringResource(R.string.update_title, r.version)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (p != null) {
                    Text(stringResource(R.string.downloading))
                    LinearProgressIndicator({ p }, Modifier.fillMaxWidth())
                } else if (u.failed) Text(stringResource(R.string.update_failed), color = MaterialTheme.colorScheme.error)
                Text(stringResource(R.string.installed, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.bodySmall)
                if (p == null && r.notes.isNotEmpty()) Text(r.notes)
            }
        },
    )
}
