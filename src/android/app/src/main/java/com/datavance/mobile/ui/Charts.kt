package com.datavance.mobile.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.datavance.mobile.core.FactorialOutcome
import com.datavance.mobile.core.Fmt
import com.datavance.mobile.core.MeanRow
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

private data class ChartColors(val axis: Color, val grid: Color, val text: Color, val bar: Color, val accent: Color, val bg: Color)

@Composable
private fun chartColors() = ChartColors(
    axis = MaterialTheme.colorScheme.onSurfaceVariant,
    grid = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
    text = MaterialTheme.colorScheme.onSurface,
    bar = MaterialTheme.colorScheme.primary,
    accent = MaterialTheme.colorScheme.secondary,
    bg = MaterialTheme.colorScheme.surface,
)

/**
 * Card with a chart drawn on a Canvas and a button that shares it as PNG.
 * The chart is recorded in a graphics layer so the exported image is exactly what is on screen.
 */
@Composable
fun ChartCard(title: String, fileName: String, heightDp: Int = 260, draw: DrawScope.(TextMeasurer) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    val measurer = rememberTextMeasurer()
    val bg = MaterialTheme.colorScheme.surface
    SectionCard(
        title = title,
        action = {
            IconButton(onClick = {
                scope.launch { sharePng(context, layer.toImageBitmap().asAndroidBitmap(), fileName) }
            }) { Icon(Icons.Outlined.Share, contentDescription = "Compartilhar gráfico em PNG") }
        },
    ) {
        Column {
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(heightDp.dp)
                    .drawWithContent {
                        layer.record {
                            drawRect(bg)
                            this@drawWithContent.drawContent()
                        }
                        drawLayer(layer)
                    },
            ) { draw(measurer) }
        }
    }
}

/** Nice axis ticks (1, 2, 2.5, 5 x 10^k). */
private fun niceTicks(lo: Double, hi: Double, target: Int = 5): List<Double> {
    if (!(hi > lo)) return listOf(lo)
    val raw = (hi - lo) / target
    val mag = 10.0.pow(floor(log10(raw)))
    val step = listOf(1.0, 2.0, 2.5, 5.0, 10.0).map { it * mag }.first { it >= raw }
    val start = floor(lo / step) * step
    val end = ceil(hi / step) * step
    val out = mutableListOf<Double>()
    var v = start
    while (v <= end + step * 1e-6) { out += v; v += step }
    return out
}

private fun DrawScope.label(m: TextMeasurer, text: String, x: Float, y: Float, color: Color, size: Int = 11, alignRight: Boolean = false, center: Boolean = false) {
    val layout = m.measure(text, TextStyle(color = color, fontSize = size.sp))
    val dx = when {
        alignRight -> -layout.size.width.toFloat()
        center -> -layout.size.width / 2f
        else -> 0f
    }
    drawText(layout, topLeft = Offset(x + dx, y - layout.size.height / 2f))
}

/** Bar chart of the treatment means with ± standard error and the letters of the mean test. */
@Composable
fun MeansChart(means: List<MeanRow>, yLabel: String = "Média") {
    val c = chartColors()
    ChartCard(title = "Médias ± erro padrão", fileName = "datavance_medias") { m ->
        if (means.isEmpty()) return@ChartCard
        val left = 52.dp.toPx(); val right = 8.dp.toPx(); val top = 24.dp.toPx(); val bottom = 36.dp.toPx()
        val w = size.width - left - right; val h = size.height - top - bottom
        val maxV = means.maxOf { it.mean + (if (it.se.isNaN()) 0.0 else it.se) }
        val minV = min(0.0, means.minOf { it.mean })
        val ticks = niceTicks(minV, maxV * 1.12)
        val yLo = ticks.first(); val yHi = ticks.last()
        fun y(v: Double) = top + h - ((v - yLo) / (yHi - yLo) * h).toFloat()

        ticks.forEach { t ->
            drawLine(c.grid, Offset(left, y(t)), Offset(left + w, y(t)), 1f)
            label(m, Fmt.num(t, if (yHi - yLo < 10) 1 else 0), left - 6.dp.toPx(), y(t), c.axis, alignRight = true)
        }
        drawLine(c.axis, Offset(left, top), Offset(left, top + h), 1.5f)
        drawLine(c.axis, Offset(left, y(0.0).coerceIn(top, top + h)), Offset(left + w, y(0.0).coerceIn(top, top + h)), 1.5f)

        val slot = w / means.size
        val barW = min(slot * 0.62f, 56.dp.toPx())
        means.forEachIndexed { i, mr ->
            val cx = left + slot * (i + 0.5f)
            drawRect(c.bar, Offset(cx - barW / 2, y(mr.mean)), Size(barW, y(0.0) - y(mr.mean)))
            if (!mr.se.isNaN() && mr.se > 0) {
                val cap = barW * 0.18f
                drawLine(c.axis, Offset(cx, y(mr.mean - mr.se)), Offset(cx, y(mr.mean + mr.se)), 2f)
                drawLine(c.axis, Offset(cx - cap, y(mr.mean + mr.se)), Offset(cx + cap, y(mr.mean + mr.se)), 2f)
            }
            val top0 = y(mr.mean + (if (mr.se.isNaN()) 0.0 else mr.se))
            if (mr.group.isNotBlank()) label(m, mr.group, cx, top0 - 10.dp.toPx(), c.text, size = 13, center = true)
            label(m, mr.label, cx, top + h + 14.dp.toPx(), c.axis, size = 10, center = true)
        }
        label(m, yLabel, 4.dp.toPx(), 8.dp.toPx(), c.axis, size = 10)
    }
}

// Categorical hues in fixed order, checked for color blindness on the app's light and dark surfaces
private val seriesLight = listOf(0xFF257DE0, 0xFFF47230, 0xFF00B894, 0xFFF2A600, 0xFFEE7FAC, 0xFF008A17, 0xFF6A4CE2, 0xFFEC4647).map { Color(it) }
private val seriesDark = listOf(0xFF338CED, 0xFFE76624, 0xFF00A888, 0xFFD28E05, 0xFFE24D8B, 0xFF0AAC23, 0xFF9887EF, 0xFFEB6263).map { Color(it) }

/**
 * Interaction plot: one factor on the X axis and one line per level of the other, named at its end.
 * The factor with fewer levels becomes the lines; beyond 8 lines the plot is unreadable and is left out.
 */
@Composable
fun InteractionChart(f: FactorialOutcome) {
    val swap = f.levelsA.size > f.levelsB.size
    val lines = if (swap) f.levelsB else f.levelsA
    val xs = if (swap) f.levelsA else f.levelsB
    if (lines.size > seriesLight.size) return
    fun mean(line: Int, x: Int) = if (swap) f.cellMeans[x][line] else f.cellMeans[line][x]
    val c = chartColors()
    val colors = if (isSystemInDarkTheme()) seriesDark else seriesLight
    val xName = if (swap) f.factorA else f.factorB
    val lineName = if (swap) f.factorB else f.factorA

    ChartCard(title = "Interação: $lineName × $xName", fileName = "datavance_interacao", heightDp = 290) { m ->
        val style = TextStyle(color = c.text, fontSize = 11.sp)
        val names = lines.map { m.measure(it, style, overflow = TextOverflow.Ellipsis, maxLines = 1, constraints = Constraints(maxWidth = 84.dp.roundToPx())) }
        val left = 52.dp.toPx(); val top = 20.dp.toPx(); val bottom = 44.dp.toPx()
        val right = names.maxOf { it.size.width } + 22.dp.toPx()
        val w = size.width - left - right; val h = size.height - top - bottom
        val all = lines.indices.flatMap { l -> xs.indices.map { mean(l, it) } }
        val ticks = if (all.max() > all.min()) niceTicks(all.min(), all.max()) else listOf(all.min() - 1, all.min(), all.min() + 1)
        val yLo = ticks.first(); val yHi = ticks.last()
        fun py(v: Double) = top + h - ((v - yLo) / (yHi - yLo) * h).toFloat()
        val slot = w / xs.size
        fun px(i: Int) = left + slot * (i + 0.5f)

        ticks.forEach { t ->
            drawLine(c.grid, Offset(left, py(t)), Offset(left + w, py(t)), 1f)
            label(m, Fmt.num(t, if (yHi - yLo < 10) 1 else 0), left - 6.dp.toPx(), py(t), c.axis, alignRight = true)
        }
        drawLine(c.axis, Offset(left, top + h), Offset(left + w, top + h), 1.5f)
        val every = ceil(xs.size / 8.0).toInt()
        xs.forEachIndexed { i, name ->
            if (i % every != 0) return@forEachIndexed
            val t = m.measure(name, TextStyle(color = c.axis, fontSize = 10.sp), overflow = TextOverflow.Ellipsis, maxLines = 1,
                constraints = Constraints(maxWidth = max(1, (slot * every).toInt() - 4)))
            drawText(t, topLeft = Offset(px(i) - t.size.width / 2f, top + h + 6.dp.toPx()))
        }
        label(m, xName, left + w / 2, top + h + 34.dp.toPx(), c.axis, center = true)
        label(m, "Média", 4.dp.toPx(), 8.dp.toPx(), c.axis, size = 10)

        lines.indices.forEach { l ->
            val path = Path()
            xs.indices.forEach { i -> if (i == 0) path.moveTo(px(i), py(mean(l, i))) else path.lineTo(px(i), py(mean(l, i))) }
            drawPath(path, colors[l], style = Stroke(width = 2.dp.toPx()))
            xs.indices.forEach { i ->
                val o = Offset(px(i), py(mean(l, i)))
                drawCircle(c.bg, radius = 6.dp.toPx(), center = o)
                drawCircle(colors[l], radius = 4.dp.toPx(), center = o)
            }
        }
        // Names at the end of the lines, pushed apart so they never overlap
        val order = lines.indices.sortedBy { py(mean(it, xs.lastIndex)) }
        val gap = names.maxOf { it.size.height }.toFloat()
        val ys = order.map { py(mean(it, xs.lastIndex)) }.toMutableList()
        for (i in 1 until ys.size) ys[i] = max(ys[i], ys[i - 1] + gap)
        val over = ys.last() - (top + h)
        if (over > 0) {
            ys[ys.lastIndex] -= over
            for (i in ys.lastIndex - 1 downTo 0) ys[i] = min(ys[i], ys[i + 1] - gap)
        }
        order.forEachIndexed { i, l ->
            drawCircle(colors[l], radius = 3.5.dp.toPx(), center = Offset(left + w + 8.dp.toPx(), ys[i]))
            drawText(names[l], topLeft = Offset(left + w + 15.dp.toPx(), ys[i] - names[l].size.height / 2f))
        }
    }
}

/** Scatter of (x, y) with the fitted curve and, when present, the critical point. */
@Composable
fun RegressionChart(x: List<Double>, y: List<Double>, curve: List<Pair<Double, Double>>, critical: Pair<Double, Double>?) {
    val c = chartColors()
    ChartCard(title = "Dispersão e curva ajustada", fileName = "datavance_regressao") { m ->
        if (x.isEmpty()) return@ChartCard
        val left = 52.dp.toPx(); val right = 12.dp.toPx(); val top = 16.dp.toPx(); val bottom = 30.dp.toPx()
        val w = size.width - left - right; val h = size.height - top - bottom
        val allY = y + curve.map { it.second }
        val xt = niceTicks(x.min(), x.max()); val yt = niceTicks(allY.min(), allY.max())
        val xLo = xt.first(); val xHi = xt.last(); val yLo = yt.first(); val yHi = yt.last()
        fun px(v: Double) = left + ((v - xLo) / max(xHi - xLo, 1e-12) * w).toFloat()
        fun py(v: Double) = top + h - ((v - yLo) / max(yHi - yLo, 1e-12) * h).toFloat()

        yt.forEach { t ->
            drawLine(c.grid, Offset(left, py(t)), Offset(left + w, py(t)), 1f)
            label(m, Fmt.num(t, if (yHi - yLo < 10) 1 else 0), left - 6.dp.toPx(), py(t), c.axis, alignRight = true)
        }
        xt.forEach { t -> label(m, Fmt.num(t, if (xHi - xLo < 10) 1 else 0), px(t), top + h + 12.dp.toPx(), c.axis, center = true) }
        drawLine(c.axis, Offset(left, top), Offset(left, top + h), 1.5f)
        drawLine(c.axis, Offset(left, top + h), Offset(left + w, top + h), 1.5f)

        if (curve.size > 1) {
            val path = Path()
            curve.forEachIndexed { i, (cx, cy) -> if (i == 0) path.moveTo(px(cx), py(cy)) else path.lineTo(px(cx), py(cy)) }
            drawPath(path, c.accent, style = Stroke(width = 2.5.dp.toPx()))
        }
        x.indices.forEach { i ->
            drawCircle(c.bar, radius = 4.dp.toPx(), center = Offset(px(x[i]), py(y[i])))
        }
        critical?.let { (cx, cy) ->
            if (cx in xLo..xHi) {
                drawCircle(c.accent, radius = 6.dp.toPx(), center = Offset(px(cx), py(cy)), style = Stroke(2.dp.toPx()))
            }
        }
    }
}

/** Histogram with Sturges' number of classes. */
@Composable
fun HistogramChart(values: List<Double>) {
    val c = chartColors()
    ChartCard(title = "Histograma", fileName = "datavance_histograma", heightDp = 220) { m ->
        if (values.size < 2) return@ChartCard
        val lo = values.min(); val hi = values.max()
        val k = max(3, ceil(1 + 3.322 * log10(values.size.toDouble())).toInt())
        val width = if (hi > lo) (hi - lo) / k else 1.0
        val counts = IntArray(k)
        values.forEach { v -> counts[min(k - 1, ((v - lo) / width).toInt().coerceAtLeast(0))]++ }

        val left = 36.dp.toPx(); val right = 8.dp.toPx(); val top = 12.dp.toPx(); val bottom = 30.dp.toPx()
        val w = size.width - left - right; val h = size.height - top - bottom
        val maxC = counts.max().coerceAtLeast(1)
        val yt = niceTicks(0.0, maxC.toDouble(), 4).filter { it == floor(it) }
        val yHi = yt.last()
        fun py(v: Double) = top + h - (v / yHi * h).toFloat()
        yt.forEach { t ->
            drawLine(c.grid, Offset(left, py(t)), Offset(left + w, py(t)), 1f)
            label(m, t.toInt().toString(), left - 6.dp.toPx(), py(t), c.axis, alignRight = true)
        }
        val bw = w / k
        counts.forEachIndexed { i, n ->
            drawRect(c.bar, Offset(left + i * bw + 1f, py(n.toDouble())), Size(bw - 2f, py(0.0) - py(n.toDouble())))
        }
        drawLine(c.axis, Offset(left, top + h), Offset(left + w, top + h), 1.5f)
        label(m, Fmt.num(lo, 2), left, top + h + 12.dp.toPx(), c.axis)
        label(m, Fmt.num(hi, 2), left + w, top + h + 12.dp.toPx(), c.axis, alignRight = true)
    }
}
