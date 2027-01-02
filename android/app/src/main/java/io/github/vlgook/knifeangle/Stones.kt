package io.github.vlgook.knifeangle

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.util.UUID
import kotlin.math.abs

/** «7» або «5,1» з десятковим знаком мови застосунку. */
@Composable
private fun plain(v: Double): String {
    val s = "$v".removeSuffix(".0")
    return if (',' in number(0.5)) s.replace('.', ',') else s
}

@Composable
internal fun mm(v: Double) = "${plain(v)} ${stringResource(R.string.mm)}"

/** Інший камінь: на скільки посунути напрямну. Доки список каменів порожній, товщину вписують руками. */
@Composable
fun StoneDialog(m: Meter, onClose: () -> Unit) {
    var editing by rememberSaveable { mutableStateOf(false) }
    var editedId by rememberSaveable { mutableStateOf<String?>(null) }
    val edit = { id: String? -> editedId = id; editing = true }
    when {
        editing -> StoneEditor(m, m.stones.find { it.id == editedId }) { editing = false }
        m.stones.isEmpty() -> StoneForm(m, onAdd = { edit(null) }, onClose)
        else -> StoneList(m, edit, onClose)
    }
}

@Composable
private fun Shift(shift: Double) {
    Text(
        if (abs(shift) < 0.05) stringResource(R.string.stone_same)
        else stringResource(if (shift > 0) R.string.stone_up else R.string.stone_down, number(abs(shift))),
        Modifier.padding(top = 10.dp), style = MaterialTheme.typography.titleLarge,
    )
    Text(
        stringResource(R.string.stone_check), style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Після другого числа клавіатура ховається й відкриває «Готово». */
@Composable
private fun StoneForm(m: Meter, onAdd: () -> Unit, onClose: () -> Unit) {
    val start = if (m.stone > 0) plain(m.stone) else ""
    var old by rememberSaveable { mutableStateOf(start) }
    var new by rememberSaveable { mutableStateOf("") }
    val a = parseMm(old)
    val b = parseMm(new)
    Window(onClose) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MmField(R.string.stone_old, old, old.isNotEmpty() && a == null, Modifier.weight(1f), ImeAction.Next) { old = it }
            MmField(R.string.stone_new, new, new.isNotEmpty() && b == null, Modifier.weight(1f), ImeAction.Done) { new = it }
        }
        if (a != null && b != null) Shift(guideShift(a, b, m.target))
        else Text(stringResource(R.string.stone_hint), Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodyMedium)
        val thin = narrow()
        if (thin) TextButton(onAdd) { Text(stringResource(R.string.stone_add), maxLines = 1) }
        Row(Modifier.fillMaxWidth()) {
            if (!thin) TextButton(onAdd) { Text(stringResource(R.string.stone_add), maxLines = 1) }
            Spacer(Modifier.weight(1f))
            TextButton(onClose) { Text(stringResource(R.string.cancel), maxLines = 1) }
            // новий камінь уже на стрижні: наступного разу він буде старим
            TextButton({ b?.let { m.saveStone(it) }; onClose() }, enabled = a != null && b != null) { Text(stringResource(R.string.cmp_done), maxLines = 1) }
        }
    }
}

/** Вертикально поправка під списком, на широкому екрані – праворуч від нього. */
@Composable
private fun StoneList(m: Meter, onEdit: (String?) -> Unit, onClose: () -> Unit) {
    var pickedId by rememberSaveable { mutableStateOf<String?>(null) }
    val mounted = m.mounted
    val picked = m.stones.find { it.id == pickedId }
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp).widthIn(max = 640.dp),
            shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            val list = @Composable { mod: Modifier -> Column(mod) {
                Row(Modifier.padding(start = 24.dp, end = 8.dp).heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.stones), Modifier.weight(1f),
                        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (m.stones.size < STONES_MAX) TextButton({ onEdit(null) }) {
                        Icon(painterResource(R.drawable.ic_plus), null)
                        Text(stringResource(R.string.stone_add), Modifier.padding(start = 4.dp), maxLines = 1)
                    }
                }
                val scroll = rememberScrollState()
                Column(Modifier.scrollbar(scroll, MaterialTheme.colorScheme.primary).verticalScroll(scroll)) {
                    for (s in m.stones) StoneRow(s, s.id == (picked ?: mounted)?.id, { pickedId = s.id }) { onEdit(s.id) }
                }
            } }
            val result = @Composable { mod: Modifier -> Column(mod.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 10.dp)) {
                if (m.stone > 0) Text(
                    stringResource(R.string.stone_now, mounted?.label ?: mm(m.stone)),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                when {
                    picked != null && m.stone > 0 -> Shift(guideShift(m.stone, picked.mm, m.target))
                    else -> Text(
                        stringResource(when {
                            picked != null -> R.string.stone_base
                            m.stone > 0 -> R.string.stone_pick
                            else -> R.string.stone_first
                        }),
                        Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodyLarge,
                    )
                }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
                    TextButton(onClose) { Text(stringResource(R.string.cancel), maxLines = 1) }
                    TextButton({ picked?.let { m.mount(it) }; onClose() }, enabled = picked != null) { Text(stringResource(R.string.cmp_done), maxLines = 1) }
                }
            } }
            if (narrow()) Column(Modifier.padding(vertical = 8.dp)) {
                list(Modifier.weight(1f, fill = false))
                result(Modifier.fillMaxWidth().padding(start = 8.dp))
            } else Row(Modifier.padding(vertical = 8.dp)) {
                list(Modifier.weight(1.2f))
                result(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StoneRow(s: Stone, selected: Boolean, onPick: () -> Unit, onEdit: () -> Unit) = Row(
    Modifier
        .fillMaxWidth()
        .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
        .selectable(selected, role = Role.RadioButton, onClick = onPick)
        .heightIn(min = 48.dp)
        .padding(start = 24.dp, end = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Text(s.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
    Text(mm(s.mm), style = MaterialTheme.typography.bodyLarge)
    IconButton(onEdit) { Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.own_edit, s.label)) }
}

/** Картка каменя. Усе в одному рядку вгорі, щоб клавіатура нічого не закривала. */
@Composable
private fun StoneEditor(m: Meter, s: Stone?, onClose: () -> Unit) {
    val startMm = s?.let { plain(it.mm) } ?: ""
    var name by rememberSaveable { mutableStateOf(s?.name ?: "") }
    var grit by rememberSaveable { mutableStateOf(s?.grit?.takeIf { it > 0 }?.toString() ?: "") }
    var thick by rememberSaveable { mutableStateOf(startMm) }
    var sure by rememberSaveable { mutableStateOf(false) }
    val g = parseGrit(grit)
    val t = parseMm(thick)
    val bad = g == null || (t == null && thick.isNotEmpty())
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            Modifier.padding(horizontal = 16.dp, vertical = 4.dp).widthIn(max = 600.dp),
            shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(if (bad) R.string.stone_bad else R.string.stone_title), Modifier.weight(1f),
                        style = if (bad) MaterialTheme.typography.bodySmall else MaterialTheme.typography.titleMedium,
                        color = if (bad) MaterialTheme.colorScheme.error else Color.Unspecified,
                    )
                    TextButton(onClose) { Text(stringResource(R.string.cancel), maxLines = 1) }
                    TextButton({
                        if (g != null && t != null) m.saveStone(Stone(s?.id ?: "stone-${UUID.randomUUID()}", name.trim(), t, g))
                        onClose()
                    }, enabled = g != null && t != null && name.isNotBlank()) { Text(stringResource(R.string.own_save), maxLines = 1) }
                }
                val thin = narrow()
                val nameField = @Composable { mod: Modifier ->
                    OutlinedTextField(
                        name, { name = it.take(KNIFE_NAME_MAX) }, mod, singleLine = true,
                        label = { Text(stringResource(R.string.stone_name), maxLines = 1) },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
                    )
                }
                if (thin) nameField(Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (!thin) nameField(Modifier.weight(1f))
                    val w = if (thin) Modifier.weight(1f) else Modifier.width(130.dp)
                    OutlinedTextField(
                        grit, { grit = it.take(5) }, w, singleLine = true, isError = g == null,
                        label = { Text(stringResource(R.string.stone_grit), maxLines = 1) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                    )
                    MmField(R.string.stone_mm, thick, thick.isNotEmpty() && t == null, w, ImeAction.Done) { thick = it }
                }
                if (s != null) TextButton(
                    // видалення не скасувати, тому другий дотик – підтвердження
                    { if (sure) { m.deleteStone(s.id); onClose() } else sure = true }, Modifier.align(Alignment.End),
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(if (sure) R.string.own_delete_sure else R.string.own_delete), maxLines = 1) }
            }
        }
    }
}

@Composable
private fun MmField(label: Int, value: String, bad: Boolean, modifier: Modifier, action: ImeAction, onChange: (String) -> Unit) = OutlinedTextField(
    value, { onChange(it.take(5)) }, modifier, singleLine = true, isError = bad,
    label = { Text(stringResource(label), maxLines = 1) }, suffix = { Text(stringResource(R.string.mm)) },
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = action),
)
