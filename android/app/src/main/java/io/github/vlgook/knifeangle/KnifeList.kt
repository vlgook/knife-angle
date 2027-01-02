package io.github.vlgook.knifeangle

import android.text.format.DateFormat
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.util.Date
import java.util.UUID

/** «12°» або «12° / 17°», якщо сторони різні. */
@Composable
private fun angles(k: Knife) = if (k.uneven) "${short(k.angle)} / ${short(k.angle2)}" else short(k.angle)

@Composable
internal fun angles(h: Sharpening) = if (h.angle2 > 0) "${deg(h.angle)} / ${deg(h.angle2)}" else deg(h.angle)

@Composable
internal fun date(at: Long) = DateFormat.getDateFormat(LocalContext.current).format(Date(at))

@Composable
internal fun title(k: Knife) = if (k.own) k.name else stringResource(k.title)

/** «20°», але «17,5°». */
@Composable
private fun short(v: Double) = if (v % 1.0 == 0.0) "${v.toInt()}°" else deg(v)

/**
 * Вибір ножа. Список відкривається вікном посеред екрана: випадному меню в горизонтальному
 * положенні бракує висоти, видно лише два рядки. Після «−» і «+» тут стоїть «Свій кут».
 */
@Composable
fun KnifeList(m: Meter) {
    var open by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var files by rememberSaveable { mutableStateOf(false) }
    var editedId by rememberSaveable { mutableStateOf<String?>(null) }
    val k = m.knife
    Row(Modifier.fillMaxWidth().clickable { open = true }.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            if (k != null) title(k) else stringResource(R.string.knife_custom),
            Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        if (k?.uneven == true) Text(angles(k), Modifier.padding(horizontal = 8.dp), style = MaterialTheme.typography.titleMedium)
        Icon(painterResource(R.drawable.ic_drop_down), stringResource(R.string.knife_list))
    }
    if (open || files || editing) Pin(m)
    if (open) Dialog({ open = false }, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.widthIn(max = 420.dp).padding(vertical = 8.dp)) {
                Row(Modifier.padding(start = 24.dp, end = 12.dp).heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.knife_list), Modifier.weight(1f),
                        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (m.ownKnives.size < OWN_KNIVES_MAX) TextButton({ editedId = null; editing = true; open = false }) {
                        Icon(painterResource(R.drawable.ic_plus), null)
                        Text(stringResource(R.string.own_add), Modifier.padding(start = 4.dp), maxLines = 1)
                    }
                    IconButton({ files = true; open = false }) { Icon(painterResource(R.drawable.ic_file), stringResource(R.string.file_title)) }
                }
                // свої ножі вгорі: заради них список і відкривають
                val scroll = rememberScrollState()
                Column(Modifier.scrollbar(scroll, MaterialTheme.colorScheme.primary).verticalScroll(scroll)) {
                    for (x in m.ownKnives + STANDARD_KNIVES) KnifeRow(
                        x, x.id == k?.id,
                        onChoose = { m.choose(x); open = false },
                        onEdit = { editedId = x.id; editing = true; open = false },
                    )
                }
            }
        }
    }
    if (files) FileDialog(m) { files = false }
    if (editing) KnifeEditor(m, m.ownKnives.find { it.id == editedId }) { editing = false }
}

/** Смуга прокрутки. Видно весь час, доки вміст не вміщується: інакше нижні рядки легко не помітити. */
internal fun Modifier.scrollbar(state: ScrollState, color: Color) = drawWithContent {
    drawContent()
    val hidden = state.maxValue
    if (hidden == 0 || hidden == Int.MAX_VALUE) return@drawWithContent
    val w = 4.dp.toPx()
    val x = size.width - w - 6.dp.toPx()
    val thumb = (size.height * size.height / (size.height + hidden)).coerceAtLeast(24.dp.toPx())
    val y = (size.height - thumb) * state.value / hidden
    val round = CornerRadius(w / 2)
    drawRoundRect(color.copy(alpha = 0.2f), Offset(x, 0f), Size(w, size.height), round)
    drawRoundRect(color, Offset(x, y), Size(w, thumb), round)
}

@Composable
private fun KnifeRow(k: Knife, selected: Boolean, onChoose: () -> Unit, onEdit: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .selectable(selected, role = Role.RadioButton, onClick = onChoose)
            .heightIn(min = 44.dp)
            .padding(start = 24.dp, end = if (k.own) 8.dp else 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title(k), style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            k.history.firstOrNull()?.let {
                Text(
                    stringResource(R.string.done_line, date(it.at), angles(it)),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (k.note.isNotEmpty()) Text(
                k.note, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(angles(k), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        if (k.own) IconButton(onEdit, Modifier.padding(start = 4.dp)) {
            Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.own_edit, k.name))
        }
    }
}

/**
 * Картка свого ножа. «Зберегти» вгорі: у горизонтальному положенні клавіатура закриває нижню половину екрана.
 * [prefill] і [prefill2] – кути для нового ножа; [prefill2] = 0, якщо сторони однакові.
 */
@Composable
internal fun KnifeEditor(m: Meter, k: Knife?, prefill: Double = m.target, prefill2: Double = 0.0, onClose: () -> Unit) {
    val start = short(k?.angle ?: prefill).removeSuffix("°")
    val start2 = (k?.angle2 ?: prefill2).let { if (it > 0) short(it).removeSuffix("°") else start }
    var name by rememberSaveable { mutableStateOf(k?.name ?: "") }
    var angle by rememberSaveable { mutableStateOf(start) }
    var angle2 by rememberSaveable { mutableStateOf(start2) }
    var note by rememberSaveable { mutableStateOf(k?.note ?: "") }
    var single by rememberSaveable { mutableStateOf(k?.single ?: false) }
    var uneven by rememberSaveable { mutableStateOf(k?.uneven ?: (prefill2 > 0)) }
    var sure by rememberSaveable { mutableStateOf(false) }
    // помилкові записи прибираємо лише разом зі збереженням картки
    var removed by rememberSaveable { mutableStateOf(longArrayOf()) }
    val a = parseAngle(angle)
    val b = if (uneven) parseAngle(angle2) else 0.0
    val ok = a != null && b != null && name.isNotBlank()
    val save = {
        if (a != null && b != null && ok) {
            m.saveOwn((k ?: Knife("own-${UUID.randomUUID()}", a)).copy(
                name = name.trim(), angle = a, angle2 = b, single = single, note = note.trim(),
                history = k?.history.orEmpty().filter { it.at !in removed },
            ))
            onClose()
        }
    }
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            Modifier.padding(horizontal = 16.dp, vertical = 4.dp).widthIn(max = 600.dp),
            shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(Modifier.padding(top = 4.dp, bottom = 12.dp)) {
                Row(Modifier.padding(start = 20.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (a == null || b == null) Text(
                        stringResource(R.string.own_range), Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
                    ) else Text(stringResource(R.string.own_title), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 1)
                    TextButton(onClose) { Text(stringResource(R.string.cancel), maxLines = 1) }
                    TextButton({ save() }, enabled = ok) { Text(stringResource(R.string.own_save), maxLines = 1) }
                }
                val scroll = rememberScrollState()
                Column(Modifier.scrollbar(scroll, MaterialTheme.colorScheme.primary).verticalScroll(scroll).padding(horizontal = 20.dp)) {
                    val thin = narrow()
                    val nameField = @Composable { mod: Modifier ->
                        OutlinedTextField(
                            name, { name = it.take(KNIFE_NAME_MAX) }, mod, singleLine = true,
                            label = { Text(stringResource(R.string.own_name), maxLines = 1) },
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
                        )
                    }
                    if (thin) nameField(Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (!thin) nameField(Modifier.weight(1f))
                        val w = if (thin) Modifier.weight(1f) else Modifier.width(if (uneven) 120.dp else 150.dp)
                        AngleField(if (uneven) R.string.cmp_side1 else R.string.own_angle, angle, a == null, w) { angle = it }
                        if (uneven) AngleField(R.string.cmp_side2, angle2, b == null, w) { angle2 = it }
                    }
                    val remove = @Composable {
                        if (k != null) TextButton(
                            // видалення не скасувати, тому другий дотик – підтвердження
                            { if (sure) { m.deleteOwn(k.id); onClose() } else sure = true },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        ) { Text(stringResource(if (sure) R.string.own_delete_sure else R.string.own_delete), maxLines = 1) }
                    }
                    Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(single, { single = !single; if (single) uneven = false }, { Text(stringResource(R.string.own_single), maxLines = 1) })
                        FilterChip(uneven, { uneven = !uneven; if (uneven) single = false }, { Text(stringResource(R.string.own_uneven), maxLines = 1) })
                        Spacer(Modifier.weight(1f))
                        if (!thin) remove()
                    }
                    OutlinedTextField(
                        note, { note = it.take(NOTE_MAX) }, Modifier.fillMaxWidth(), maxLines = 3,
                        label = { Text(stringResource(R.string.own_note), maxLines = 1) },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    )
                    val history = k?.history.orEmpty().filter { it.at !in removed }
                    if (history.isNotEmpty()) Text(
                        stringResource(R.string.own_history), Modifier.padding(top = 12.dp),
                        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    for (h in history) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(date(h.at), Modifier.width(110.dp), style = MaterialTheme.typography.bodyMedium)
                        Column(Modifier.weight(1f)) {
                            Text(angles(h), style = MaterialTheme.typography.bodyMedium)
                            if (h.stones.isNotEmpty()) Text(
                                h.stones.joinToString(), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton({ removed += h.at }) {
                            Icon(painterResource(R.drawable.ic_close), stringResource(R.string.own_forget, date(h.at)), Modifier.size(18.dp))
                        }
                    }
                    if (thin) remove()
                }
            }
        }
    }
}

@Composable
private fun AngleField(label: Int, value: String, bad: Boolean, modifier: Modifier, onChange: (String) -> Unit) = OutlinedTextField(
    value, { onChange(it.take(5)) }, modifier, singleLine = true, isError = bad,
    label = { Text(stringResource(label), maxLines = 1) }, suffix = { Text("°") },
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
)
