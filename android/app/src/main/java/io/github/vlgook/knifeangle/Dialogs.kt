package io.github.vlgook.knifeangle

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.abs

@Composable
internal fun Window(onClose: () -> Unit, content: @Composable () -> Unit) {
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            Modifier.padding(16.dp).widthIn(max = 520.dp),
            shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 8.dp)) { content() }
        }
    }
}

/** Як застосунок подає сигнал і з яким допуском. По два перемикачі в рядок, щоб усе вміщувалося на малому екрані. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SignalsDialog(m: Meter, onClose: () -> Unit) = Window(onClose) {
    Text(stringResource(R.string.signals), style = MaterialTheme.typography.titleLarge)
    Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
        Toggle(R.string.sound, m.sound, Modifier.weight(1f)) { m.toggleSound() }
        Toggle(R.string.vibration, m.vibration, Modifier.weight(1f)) { m.toggleVibration() }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
        Toggle(R.string.pacing, m.pacing, Modifier.weight(1f)) { m.togglePacing() }
        Toggle(R.string.voice, m.voice, Modifier.weight(1f)) { m.toggleVoice() }
    }
    Text(
        stringResource(if (m.voice && m.speaker.missing) R.string.voice_missing else R.string.voice_about),
        style = MaterialTheme.typography.bodySmall,
        color = if (m.voice && m.speaker.missing) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.Center) {
            Text(stringResource(R.string.tolerance), Modifier.align(Alignment.CenterVertically), style = MaterialTheme.typography.bodyLarge)
            for (t in TOLERANCES) FilterChip(
                selected = m.tolerance == t, onClick = { m.chooseTolerance(t) },
                label = { Text(if (t % 1.0 == 0.0) "±${t.toInt()}°" else "±${deg(t)}", maxLines = 1) },
            )
        }
        TextButton(onClose) { Text(stringResource(R.string.cmp_done)) }
    }
}

@Composable
private fun Toggle(title: Int, on: Boolean, modifier: Modifier, flip: () -> Unit) {
    // TalkBack читає «увімкнено»/«вимкнено» мовою застосунку
    val state = stringResource(if (on) R.string.state_on else R.string.state_off)
    Row(
        modifier.toggleable(on, role = Role.Switch) { flip() }
            .semantics { stateDescription = state }.heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(title), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(on, null)
    }
}

/** Інший камінь: на скільки посунути напрямну. Після другого числа клавіатура ховається й відкриває «Готово». */
@Composable
fun StoneDialog(m: Meter, onClose: () -> Unit) {
    var old by rememberSaveable { mutableStateOf(if (m.stone > 0) "${m.stone}".removeSuffix(".0").replace('.', ',') else "") }
    var new by rememberSaveable { mutableStateOf("") }
    val a = parseMm(old)
    val b = parseMm(new)
    Window(onClose) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Field(R.string.stone_old, old, old.isNotEmpty() && a == null, Modifier.weight(1f)) { old = it }
            Field(R.string.stone_new, new, new.isNotEmpty() && b == null, Modifier.weight(1f), ImeAction.Done) { new = it }
        }
        val shift = if (a != null && b != null) guideShift(a, b, m.target) else null
        Text(
            when {
                shift == null -> stringResource(R.string.stone_hint)
                abs(shift) < 0.05 -> stringResource(R.string.stone_same)
                else -> stringResource(if (shift > 0) R.string.stone_up else R.string.stone_down, number(abs(shift)))
            },
            Modifier.padding(top = 10.dp),
            style = if (shift == null) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleLarge,
        )
        if (shift != null) Text(
            stringResource(R.string.stone_check), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClose) { Text(stringResource(R.string.cancel)) }
            // новий камінь уже на стрижні: наступного разу він буде старим
            TextButton({ b?.let { m.saveStone(it) }; onClose() }, enabled = shift != null) { Text(stringResource(R.string.cmp_done)) }
        }
    }
}

@Composable
private fun Field(
    label: Int, value: String, bad: Boolean, modifier: Modifier,
    action: ImeAction = ImeAction.Next, onChange: (String) -> Unit,
) = OutlinedTextField(
    value, { onChange(it.take(5)) }, modifier, singleLine = true, isError = bad,
    label = { Text(stringResource(label), maxLines = 1) }, suffix = { Text(stringResource(R.string.mm)) },
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = action),
)
