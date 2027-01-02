package io.github.vlgook.knifeangle

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Підготовка: ніж і ціль, камінь, остання заточка. Телефон тримають вертикально. */
@Composable
fun HomeScreen(m: Meter) {
    var help by rememberSaveable { mutableStateOf(false) }
    var signals by rememberSaveable { mutableStateOf(false) }
    var stone by rememberSaveable { mutableStateOf(false) }
    var card by rememberSaveable { mutableStateOf(false) }
    if (help || signals || stone || card) Pin(m)
    if (help) {
        HelpScreen { help = false }
        return
    }
    if (signals) SignalsDialog(m) { signals = false }
    if (stone) StoneDialog(m) { stone = false }
    val own = m.knife?.takeIf { it.own }
    if (card) KnifeEditor(m, own) { card = false }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(Modifier.padding(start = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.app_name), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, maxLines = 1)
                val loud = m.sound || m.vibration || m.pacing || m.voice
                IconButton({ signals = true }) {
                    Icon(painterResource(if (loud) R.drawable.ic_sound else R.drawable.ic_sound_off), stringResource(R.string.signals))
                }
                IconButton({ help = true }) { Icon(painterResource(R.drawable.ic_help), stringResource(R.string.help)) }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                KnifeCard(m)
                InfoCard(R.string.home_stone, { stone = true }) {
                    Main(when {
                        m.mounted != null -> "${m.mounted?.label}, ${mm(m.stone)}"
                        m.stone > 0 -> mm(m.stone)
                        else -> stringResource(R.string.stone_none)
                    })
                }
                // журнал є лише у своїх ножів
                if (own != null) InfoCard(R.string.home_last, { card = true }) {
                    val h = own.history.firstOrNull()
                    Main(if (h != null) "${date(h.at)}, ${angles(h)}" else stringResource(R.string.home_none))
                    if (h != null && h.stones.isNotEmpty()) Extra(h.stones.joinToString())
                    if (own.note.isNotEmpty()) Extra(own.note)
                }
            }
            Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (m.table != null || m.side1 != null) TableLine(m)
                else Text(
                    stringResource(if (m.hasSensor) R.string.home_hint else R.string.no_sensor), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Button({ m.openMeter() }, Modifier.fillMaxWidth().heightIn(min = 60.dp)) {
                Text(stringResource(R.string.measure), style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}

@Composable
private fun KnifeCard(m: Meter) = Surface(
    Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge,
    color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
        KnifeList(m)
        SideSwitch(m)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                deg(m.target), Modifier.weight(1f), maxLines = 1, softWrap = false, fontWeight = FontWeight.Medium,
                style = MaterialTheme.typography.displayMedium.copy(fontFeatureSettings = "tnum"),
            )
            // звичайне тло цієї кнопки збігається з кольором картки
            val colors = IconButtonDefaults.filledTonalIconButtonColors(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.onSurface)
            FilledTonalIconButton({ m.changeTarget(-0.5) }, colors = colors) { Icon(painterResource(R.drawable.ic_minus), stringResource(R.string.less)) }
            FilledTonalIconButton({ m.changeTarget(0.5) }, colors = colors) { Icon(painterResource(R.drawable.ic_plus), stringResource(R.string.more)) }
        }
        Text(stringResource(R.string.home_full, deg(m.fullTarget)), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun InfoCard(label: Int, onClick: () -> Unit, content: @Composable ColumnScope.() -> Unit) = Surface(
    onClick, Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer,
) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
        Text(stringResource(label), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    }
}

@Composable
private fun Main(text: String) = Text(text, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)

@Composable
private fun Extra(text: String) = Text(
    text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    maxLines = 2, overflow = TextOverflow.Ellipsis,
)
