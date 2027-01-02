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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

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
    val thin = narrow()
    if (thin) {
        Toggle(R.string.sound, m.sound, Modifier.fillMaxWidth()) { m.toggleSound() }
        Toggle(R.string.vibration, m.vibration, Modifier.fillMaxWidth()) { m.toggleVibration() }
        Toggle(R.string.pacing, m.pacing, Modifier.fillMaxWidth()) { m.togglePacing() }
        Toggle(R.string.voice, m.voice, Modifier.fillMaxWidth()) { m.toggleVoice() }
    } else Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
        Toggle(R.string.sound, m.sound, Modifier.weight(1f)) { m.toggleSound() }
        Toggle(R.string.vibration, m.vibration, Modifier.weight(1f)) { m.toggleVibration() }
    }
    if (!thin) Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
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
        if (!thin) TextButton(onClose) { Text(stringResource(R.string.cmp_done)) }
    }
    if (thin) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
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
