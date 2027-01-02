package io.github.vlgook.knifeangle

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp

private const val AUTHOR_URL = "https://www.linkedin.com/in/vladimirguk/"

@Composable
fun HelpScreen(onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val uri = LocalUriHandler.current
    val art = rememberArt()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClose) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back)) }
                Text(stringResource(R.string.help), style = MaterialTheme.typography.titleLarge)
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                HelpCard(R.string.help_what_title, R.string.help_what) { parts(art) }
                HelpCard(R.string.help_fit_title, R.string.help_fit)
                HelpCard(R.string.help_zero_title, R.string.help_zero) { zeroStep(art) }
                HelpCard(R.string.help_rod_title, R.string.help_rod) { rodStep(art) }
                HelpCard(R.string.help_square_title, R.string.help_square) { fromAbove(art) }
                HelpCard(R.string.help_edge_title, R.string.help_edge) { blade(art, "20°", 20f, "40°") }
                HelpCard(R.string.help_marker_title, R.string.help_marker) { marker(art) }
                HelpCard(R.string.help_sides_title, R.string.help_sides) { blade(art, "18°", 18f, "39°", "21°", 21f) }
                HelpCard(R.string.help_more_title, R.string.help_more)
                HelpCard(R.string.help_privacy_title, R.string.help_privacy)
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.version, BuildConfig.VERSION_NAME),
                        Modifier.weight(1f).padding(start = 8.dp), style = MaterialTheme.typography.bodyMedium,
                    )
                    TextButton({ try { uri.openUri(AUTHOR_URL) } catch (_: Exception) {} }) { Text(stringResource(R.string.author)) }
                }
            }
        }
    }
}

@Composable
private fun HelpCard(title: Int, text: Int, picture: (DrawScope.() -> Unit)? = null) {
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer) {
        if (narrow()) Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (picture != null) Canvas(Modifier.fillMaxWidth().aspectRatio(W / H)) {
                scale(size.width / W, Offset.Zero) { picture() }
            }
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(text), style = MaterialTheme.typography.bodyMedium)
        } else Row(Modifier.padding(20.dp), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
            if (picture != null) Canvas(Modifier.weight(0.42f).aspectRatio(W / H)) {
                scale(size.width / W, Offset.Zero) { picture() }
            }
            Column(Modifier.weight(0.58f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(text), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

// Малюнки: поле 300×210 умовних одиниць, кольори з теми. Площадка нахилена до стійки на 6°, стрижень від неї на 14°: разом 20°.
private const val W = 300f
private const val H = 210f
private const val TABLE = -6f
private const val ROD = 14f
private val HINGE = Offset(40f, 160f)
private val EDGE = Offset(224f, 140.7f)

private class Art(
    val m: TextMeasurer, val ink: Color, val metal: Color, val knife: Color, val stone: Color,
    val phone: Color, val accent: Color, val bad: Color,
    val zero: String, val twenty: String, val higher: String, val lower: String,
    val rod: String, val guide: String, val stoneName: String, val table: String, val knifeName: String, val post: String,
)

@Composable
private fun rememberArt(): Art {
    val c = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val zero = deg(0.0)
    val higher = stringResource(R.string.pic_higher)
    val lower = stringResource(R.string.pic_lower)
    val rod = stringResource(R.string.part_rod)
    val guide = stringResource(R.string.part_guide)
    val stoneName = stringResource(R.string.part_stone)
    val table = stringResource(R.string.part_table)
    val knifeName = stringResource(R.string.part_knife)
    val post = stringResource(R.string.part_post)
    return remember(c, measurer, zero, higher, lower, rod, guide, stoneName, table, knifeName, post) {
        Art(
            measurer, c.onSurface, c.outline, c.onSurfaceVariant, c.tertiary, c.primaryContainer, c.primary, c.error,
            zero, "20°", higher, lower, rod, guide, stoneName, table, knifeName, post,
        )
    }
}

private fun DrawScope.label(a: Art, s: String, center: Offset, color: Color = a.ink, px: Float = 12f, bold: Boolean = false) {
    val t = a.m.measure(s, TextStyle(color = color, fontSize = px.toSp(), fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium), softWrap = false)
    drawText(t, topLeft = Offset(center.x - t.size.width / 2f, center.y - t.size.height / 2f))
}

/** Стійка з напрямною і похила площадка, вигляд збоку. */
private fun DrawScope.stand(a: Art) {
    drawLine(a.metal, Offset(12f, 200f), Offset(150f, 200f), 7f, StrokeCap.Round)
    drawLine(a.metal, Offset(HINGE.x, 200f), Offset(HINGE.x, 45f), 6f, StrokeCap.Round)
    rotate(TABLE, HINGE) { drawLine(a.metal, HINGE + Offset(0f, 4f), HINGE + Offset(150f, 4f), 8f, StrokeCap.Round) }
    drawCircle(a.accent, 8f, Offset(HINGE.x, 84.5f))
}

private fun DrawScope.knife(a: Art) = rotate(TABLE, HINGE) {
    val p = Path().apply {
        moveTo(HINGE.x + 90f, HINGE.y); lineTo(HINGE.x + 90f, HINGE.y - 8f); lineTo(HINGE.x + 150f, HINGE.y - 8f)
        lineTo(HINGE.x + 185f, HINGE.y); close()
    }
    drawPath(p, a.knife)
}

private fun DrawScope.rod(a: Art) = rotate(ROD, EDGE) {
    drawRect(a.stone, EDGE + Offset(-38f, -8f), Size(70f, 8f))
    drawLine(a.metal, EDGE + Offset(-200f, -10f), EDGE + Offset(44f, -10f), 4f, StrokeCap.Round)
    drawLine(a.ink, EDGE + Offset(44f, -10f), EDGE + Offset(66f, -10f), 11f, StrokeCap.Round)
}

/** Телефон на довгому ребрі: [at] – лівий нижній кут, екран до глядача. */
private fun DrawScope.phone(a: Art, at: Offset, text: String) {
    val o = Offset(at.x, at.y - 52f)
    drawRoundRect(a.phone, o, Size(110f, 52f), CornerRadius(8f))
    drawRoundRect(a.accent, o, Size(110f, 52f), CornerRadius(8f), Stroke(3f))
    label(a, text, Offset(at.x + 55f, at.y - 26f), a.accent, 24f, true)
}

private fun DrawScope.parts(a: Art) {
    stand(a); knife(a); rod(a)
    label(a, a.guide, Offset(84f, 74f))
    label(a, a.rod, Offset(158f, 96f))
    label(a, a.stoneName, Offset(258f, 116f))
    label(a, a.knifeName, Offset(212f, 166f))
    label(a, a.table, Offset(134f, 172f))
    label(a, a.post, Offset(70f, 184f))
}

private fun DrawScope.zeroStep(a: Art) {
    stand(a)
    rotate(TABLE, HINGE) {
        phone(a, HINGE + Offset(22f, -1f), a.zero)
        drawLine(a.accent, HINGE + Offset(22f, 0f), HINGE + Offset(132f, 0f), 4f)
    }
}

private fun DrawScope.rodStep(a: Art) {
    stand(a); knife(a); rod(a)
    rotate(ROD, EDGE) { phone(a, EDGE + Offset(-178f, -13f), a.twenty) }
    drawArc(a.accent, 180f + TABLE, ROD - TABLE, false, EDGE - Offset(88f, 88f), Size(176f, 176f), style = Stroke(3f))
    label(a, a.twenty, Offset(121f, 131f), a.accent, 14f, true)
}

/** Вигляд згори: стрижень навпроти стійки дає правильний кут, збоку – менший. */
private fun DrawScope.fromAbove(a: Art) {
    val pivot = Offset(130f, 20f)
    val p = Path().apply {
        moveTo(20f, 105f); lineTo(250f, 105f); quadraticTo(282f, 122f, 292f, 150f); lineTo(20f, 150f); close()
    }
    drawPath(p, a.knife.copy(alpha = 0.55f))
    drawLine(a.bad, pivot, Offset(256f, 186f), 5f, StrokeCap.Round, PathEffect.dashPathEffect(floatArrayOf(10f, 9f)))
    drawLine(a.accent, pivot, Offset(130f, 186f), 6f, StrokeCap.Round)
    drawCircle(a.metal, 11f, pivot)
    drawPath(Path().apply { moveTo(130f, 136f); lineTo(116f, 136f); lineTo(116f, 150f) }, a.ink, style = Stroke(2.5f))
    drawPath(Path().apply { moveTo(98f, 180f); lineTo(105f, 188f); lineTo(118f, 170f) }, a.accent, style = Stroke(4.5f, cap = StrokeCap.Round))
    drawLine(a.bad, Offset(268f, 172f), Offset(283f, 188f), 4.5f, StrokeCap.Round)
    drawLine(a.bad, Offset(283f, 172f), Offset(268f, 188f), 4.5f, StrokeCap.Round)
    label(a, a.post, Offset(172f, 18f))
    label(a, a.knifeName, Offset(62f, 128f))
}

/** Переріз леза: кут на сторону [right] і повний; якщо сторони різні, ще й [left]. */
private fun DrawScope.blade(a: Art, rightText: String, right: Float, fullText: String, leftText: String? = null, left: Float = right) {
    val tip = Offset(150f, 198f)
    val h = 170f
    fun dx(deg: Float) = h * kotlin.math.tan(Math.toRadians(deg.toDouble())).toFloat()
    val body = Path().apply { moveTo(tip.x, tip.y); lineTo(tip.x - dx(left), tip.y - h); lineTo(tip.x + dx(right), tip.y - h); close() }
    drawPath(body, a.knife.copy(alpha = 0.35f))
    drawLine(a.ink, tip, Offset(tip.x, 12f), 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 6f)))
    drawArc(a.accent, -90f, right, false, tip - Offset(95f, 95f), Size(190f, 190f), style = Stroke(4f))
    label(a, rightText, Offset(167f, 88f), a.accent, 15f, true)
    if (leftText != null) {
        drawArc(a.accent, -90f - left, left, false, tip - Offset(85f, 85f), Size(170f, 170f), style = Stroke(4f))
        label(a, leftText, Offset(132f, 98f), a.accent, 15f, true)
    }
    drawArc(a.stone, -90f - left, left + right, false, tip - Offset(150f, 150f), Size(300f, 300f), style = Stroke(4f))
    label(a, fullText, Offset(228f, 58f), a.stone, 18f, true)
}

/** Фаска, зафарбована маркером: стерто лише вгорі, по всій ширині, лише біля кромки. */
private fun DrawScope.marker(a: Art) {
    for (i in 0..2) {
        val x = 8f + i * 98f
        drawRect(a.knife.copy(alpha = 0.35f), Offset(x, 14f), Size(88f, 76f))
        drawRect(a.bad, Offset(x, 90f), Size(88f, 60f))
        val (y, h) = when (i) { 0 -> 90f to 24f; 1 -> 90f to 60f; else -> 126f to 24f }
        drawRect(a.metal, Offset(x, y), Size(88f, h))
        drawLine(a.ink, Offset(x, 150f), Offset(x + 88f, 150f), 3f)
        val c = x + 44f
        if (i == 1) drawPath(Path().apply { moveTo(c - 11f, 178f); lineTo(c - 3f, 187f); lineTo(c + 12f, 167f) }, a.accent, style = Stroke(5f, cap = StrokeCap.Round))
        else label(a, if (i == 0) a.higher else a.lower, Offset(c, 176f), a.ink, 13f)
    }
}
