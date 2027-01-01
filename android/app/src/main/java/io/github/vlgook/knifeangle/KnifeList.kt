package io.github.vlgook.knifeangle

import android.text.format.DateFormat
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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

@Composable
private fun title(k: Knife) = if (k.own) k.name else stringResource(k.title)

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
    var editedId by rememberSaveable { mutableStateOf<String?>(null) }
    val k = m.knife
    OutlinedButton(
        { open = true }, Modifier.fillMaxWidth().height(48.dp),
        shape = MaterialTheme.shapes.large, contentPadding = PaddingValues(start = 16.dp, end = 12.dp),
    ) {
        Text(
            if (k != null) title(k) else stringResource(R.string.knife_custom),
            Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        // окремо від назви: довга назва обрізається, кут видно завжди
        if (k != null) Text(
            short(k.angle), Modifier.padding(horizontal = 8.dp),
            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface,
        )
        Icon(painterResource(R.drawable.ic_drop_down), stringResource(R.string.knife_list))
    }
    if (open) Dialog({ open = false }) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.width(380.dp).padding(vertical = 8.dp)) {
                Row(Modifier.padding(start = 24.dp, end = 12.dp).heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.knife_list), Modifier.weight(1f),
                        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (m.ownKnives.size < OWN_KNIVES_MAX) TextButton({ editedId = null; editing = true; open = false }) {
                        Icon(painterResource(R.drawable.ic_plus), null)
                        Text(stringResource(R.string.own_add), Modifier.padding(start = 4.dp))
                    }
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
    if (editing) KnifeEditor(m, m.ownKnives.find { it.id == editedId }) { editing = false }
}

/** Смуга прокрутки. Видно весь час, доки вміст не вміщується: інакше нижні рядки легко не помітити. */
private fun Modifier.scrollbar(state: ScrollState, color: Color) = drawWithContent {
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
            if (k.doneAt > 0) Text(
                stringResource(R.string.done_line, DateFormat.getDateFormat(LocalContext.current).format(Date(k.doneAt)), deg(k.doneAngle)),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(short(k.angle), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        if (k.own) IconButton(onEdit, Modifier.padding(start = 4.dp)) {
            Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.own_edit, k.name))
        }
    }
}

/** Назва й кут в один рядок: у горизонтальному положенні клавіатура лишає мало місця. */
@Composable
internal fun KnifeEditor(m: Meter, k: Knife?, prefill: Double = m.target, onClose: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(k?.name ?: "") }
    val start = short(k?.angle ?: prefill).removeSuffix("°")
    var angle by rememberSaveable { mutableStateOf(start) }
    var sure by rememberSaveable { mutableStateOf(false) }
    var single by rememberSaveable { mutableStateOf(k?.single ?: false) }
    val parsed = parseAngle(angle)
    val ok = parsed != null && name.isNotBlank()
    val save = { if (parsed != null && ok) { m.saveOwn(k?.id, name.trim(), parsed, single); onClose() } }
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            Modifier.padding(horizontal = 16.dp, vertical = 4.dp).widthIn(max = 560.dp),
            shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        name, { name = it.take(KNIFE_NAME_MAX) }, Modifier.weight(1f), singleLine = true,
                        label = { Text(stringResource(R.string.own_name)) },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
                    )
                    OutlinedTextField(
                        angle, { angle = it.take(5) }, Modifier.width(150.dp), singleLine = true, isError = parsed == null,
                        label = { Text(stringResource(R.string.own_angle), maxLines = 1) }, suffix = { Text("°") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { save() }),
                    )
                }
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (k != null) TextButton(
                        // видалення не скасувати, тому другий дотик – підтвердження
                        { if (sure) { m.deleteOwn(k.id); onClose() } else sure = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) { Text(stringResource(if (sure) R.string.own_delete_sure else R.string.own_delete), maxLines = 1) }
                    if (parsed == null) Text(
                        stringResource(R.string.own_range), Modifier.weight(1f).padding(horizontal = 8.dp),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
                    ) else {
                        // місця в рядку мало: під час підтвердження видалення позначку ховаємо
                        if (!sure) FilterChip(single, { single = !single }, { Text(stringResource(R.string.own_single), maxLines = 1) })
                        Spacer(Modifier.weight(1f))
                    }
                    TextButton(onClose) { Text(stringResource(R.string.cancel)) }
                    TextButton({ save() }, enabled = ok) { Text(stringResource(R.string.own_save)) }
                }
            }
        }
    }
}
