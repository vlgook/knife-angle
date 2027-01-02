package io.github.vlgook.knifeangle

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.abs

/** Кут зафіксовано: запам'ятати як першу сторону, порівняти з нею або зберегти як свій ніж. */
@Composable
fun CapturedDialog(m: Meter, v: Double) {
    var saving by rememberSaveable { mutableStateOf(false) }
    val first = if (m.single) null else m.side1
    val record = { m.recordSharpening(v); m.rememberSide(null); m.closeCaptured(); m.closeMeter() }
    if (saving) {
        // дві помітно різні сторони зберігаємо як різні кути, інакше – їхнє середнє
        val even = first == null || within(first - v, TOLERANCE)
        KnifeEditor(m, null, if (even) ((first ?: v) + v) / 2 else first ?: v, if (even) 0.0 else v) { saving = false; m.closeCaptured() }
        return
    }
    Dialog({ m.closeCaptured() }, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            Modifier.padding(16.dp).widthIn(max = 520.dp),
            shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (first == null) {
                    Text(stringResource(R.string.cap_title, deg(v)), style = MaterialTheme.typography.titleLarge)
                    Text(when {
                        m.single -> stringResource(R.string.cap_single)
                        m.knife?.uneven == true -> stringResource(R.string.cap_uneven)
                        else -> stringResource(R.string.cap_text, deg(m.full(v)))
                    }, style = MaterialTheme.typography.bodyMedium)
                } else {
                    Text(stringResource(R.string.cmp_title, deg(abs(first - v))), style = MaterialTheme.typography.titleLarge)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        Value(R.string.cmp_side1, first)
                        Value(R.string.cmp_side2, v)
                        Value(R.string.cmp_full, first + v)
                    }
                    // у ножа з різними сторонами другу звіряємо з її власною ціллю, а не з першою
                    val uneven = m.knife?.takeIf { it.uneven }
                    val goal = uneven?.angle2 ?: first
                    Text(
                        when {
                            within(goal - v, TOLERANCE) -> stringResource(if (uneven != null) R.string.cmp_goal else R.string.cmp_same)
                            uneven != null -> stringResource(if (v < goal) R.string.cmp_goal_up else R.string.cmp_goal_down, deg(goal), deg(abs(goal - v)))
                            else -> stringResource(if (v < goal) R.string.cmp_up else R.string.cmp_down, deg(abs(goal - v)))
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                // видно до запису: камінь могли поміняти й не сказати застосунку
                val stones = if (m.knife?.own == true) m.recordStones() else emptyList()
                if (stones.isNotEmpty()) Text(
                    stringResource(R.string.cap_stones, stones.joinToString()),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val room = m.ownKnives.size < OWN_KNIVES_MAX
                if (!room) Text(stringResource(R.string.own_limit), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton({ saving = true }, Modifier.weight(1f), enabled = room) { Text(stringResource(R.string.cap_save), maxLines = 1) }
                    // в одній фасці порівнювати нема з чим
                    if (m.single) Button({ record() }, Modifier.weight(1f)) {
                        Text(stringResource(R.string.cap_record, m.knife?.name.orEmpty()), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    } else if (first == null) Button({ m.rememberSide(v); m.closeCaptured() }, Modifier.weight(1f)) { Text(stringResource(R.string.cap_side), maxLines = 1) }
                    else Button({ m.rememberSide(null); m.closeCaptured() }, Modifier.weight(1f)) { Text(stringResource(R.string.cmp_done), maxLines = 1) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton({ m.closeCaptured() }, Modifier.weight(1f)) {
                        Text(stringResource(if (first == null) R.string.cancel else R.string.cmp_again), maxLines = 1)
                    }
                    // заточку записуємо лише до вибраного свого ножа
                    m.knife?.takeIf { it.own && !it.single }?.let { k ->
                        TextButton({ record() }, Modifier.weight(1f)) {
                            Text(stringResource(R.string.cap_record, k.name), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Value(title: Int, v: Double) = Column {
    Text(stringResource(title), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(deg(v), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Medium)
}
