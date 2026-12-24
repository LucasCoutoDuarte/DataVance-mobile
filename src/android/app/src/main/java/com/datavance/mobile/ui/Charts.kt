package com.datavance.mobile.ui

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.sp
import com.datavance.mobile.core.BarsBlock
import com.datavance.mobile.core.FieldBlock
import com.datavance.mobile.core.Fmt
import com.datavance.mobile.core.HeatBlock
import com.datavance.mobile.core.HistBlock
import com.datavance.mobile.core.LinesBlock
import com.datavance.mobile.core.ScatterBlock
import com.datavance.mobile.core.tr
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

private data class ChartColors(val axis: Color, val grid: Color, val text: Color, val bar: Color, val accent: Color, val surface: Color)

@Composable
private fun chartColors() = ChartColors(
    axis = MaterialTheme.colorScheme.onSurfaceVariant,
    grid = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
    text = MaterialTheme.colorScheme.onSurface,
    bar = MaterialTheme.colorScheme.primary,
    accent = MaterialTheme.colorScheme.secondary,
    surface = MaterialTheme.colorScheme.surface,
)

// Categorical hues in fixed order, checked for color blindness on the app's light and dark surfaces
private val seriesLight = listOf(0xFF257DE0, 0xFFF47230, 0xFF00B894, 0xFFF2A600, 0xFFEE7FAC, 0xFF008A17, 0xFF6A4CE2, 0xFFEC4647).map { Color(it) }
private val seriesDark = listOf(0xFF338CED, 0xFFE76624, 0xFF00A888, 0xFFD28E05, 0xFFE24D8B, 0xFF0AAC23, 0xFF9887EF, 0xFFEB6263).map { Color(it) }

/**
 * Card with a chart drawn on a Canvas and a button that shares it as PNG.
 * The chart is recorded in a graphics layer so the exported image is exactly what is on screen.
 * With [widthDp] larger than the screen, the chart scrolls sideways.
 */
@Composable
private fun ChartCard(title: String, note: String = "", heightDp: Int = 260, widthDp: Int = 0, draw: DrawScope.(TextMeasurer) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    val measurer = rememberTextMeasurer()
    val bg = MaterialTheme.colorScheme.surface
    SectionCard(
        title = title,
        action = {
            IconButton(onClick = {
                scope.launch {
                    try {
                        sharePng(context, layer.toImageBitmap().asAndroidBitmap(), "datavance_" + title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').take(40))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Toast.makeText(context, tr("Não foi possível gerar a imagem.", "The image could not be created.", "No fue posible generar la imagen."), Toast.LENGTH_LONG).show()
                    }
                }
            }) { Icon(Icons.Outlined.Share, contentDescription = tr("Compartilhar gráfico em PNG", "Share chart as PNG", "Compartir gráfico en PNG")) }
        },
    ) {
        BoxWithConstraints {
            val width = max(maxWidth, widthDp.dp)
            Canvas(
                Modifier
                    .horizontalScroll(rememberScrollState())
                    .width(width)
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
        Note(note)
    }
}

/** Nice axis ticks (1, 2, 2.5, 5 x 10^k). */
internal fun niceTicks(lo: Double, hi: Double, target: Int = 5): List<Double> {
    if (!(hi > lo)) return if (lo == 0.0) listOf(-1.0, 0.0, 1.0) else listOf(lo - abs(lo) * 0.1, lo, lo + abs(lo) * 0.1)
    val raw = (hi - lo) / target
    val mag = 10.0.pow(floor(log10(raw)))
    val step = listOf(1.0, 2.0, 2.5, 5.0, 10.0).map { it * mag }.firstOrNull { it >= raw } ?: (10 * mag)
    val first = floor(lo / step + 1e-9).toLong()
    val last = ceil(hi / step - 1e-9).toLong()
    return (first..last).map { it * step }
}

/** Decimals that tell the ticks apart. */
internal fun tickDecimals(ticks: List<Double>): Int {
    val step = if (ticks.size > 1) ticks[1] - ticks[0] else 1.0
    return (0..6).first { d -> d == 6 || abs(step * 10.0.pow(d) - Math.rint(step * 10.0.pow(d))) < 1e-6 * step * 10.0.pow(d) }
}

private fun DrawScope.text(
    m: TextMeasurer, s: String, color: Color, size: Int = 11, maxWidth: Float = Float.MAX_VALUE, lines: Int = 1, bold: Boolean = false, center: Boolean = false,
): TextLayoutResult = m.measure(
    s, TextStyle(color = color, fontSize = size.sp, fontWeight = if (bold) FontWeight.SemiBold else null, textAlign = if (center) TextAlign.Center else TextAlign.Unspecified),
    overflow = TextOverflow.Ellipsis, maxLines = lines, constraints = if (maxWidth < 100000f) Constraints(maxWidth = max(1, maxWidth.toInt())) else Constraints(),
)

/** Draws with the reference point at the left (0), center (0.5) or right (1) of the text, centered on [y]; never past the edges. */
private fun DrawScope.put(t: TextLayoutResult, x: Float, y: Float, at: Float = 0f) = drawText(t, topLeft = Offset((x - t.size.width * at).coerceIn(0f, max(0f, size.width - t.size.width)), y - t.size.height / 2f))

private class Axes(val left: Float, val top: Float, val w: Float, val h: Float, val x: ClosedFloatingPointRange<Double>, val y: ClosedFloatingPointRange<Double>) {
    fun px(v: Double) = left + ((v - x.start) / (x.endInclusive - x.start) * w).toFloat()
    fun py(v: Double) = top + h - ((v - y.start) / (y.endInclusive - y.start) * h).toFloat()
}

/** Grid, ticks and axis titles. With [xNames], the x positions are 0, 1, 2... */
private fun DrawScope.axes(
    m: TextMeasurer, c: ChartColors, top: Float, xTicks: List<Double>?, yTicks: List<Double>, xNames: List<String>, xRange: ClosedFloatingPointRange<Double>, xLabel: String, yLabel: String,
): Axes {
    val yText = yTicks.map { text(m, Fmt.num(it, tickDecimals(yTicks)), c.axis) }
    val left = yText.maxOf { it.size.width } + 10.dp.toPx()
    val right = 12.dp.toPx()
    val bottom = 38.dp.toPx()
    val yTitle = text(m, yLabel, c.axis, maxWidth = size.width - 8.dp.toPx())
    val start = top + yTitle.size.height + 10.dp.toPx()
    val a = Axes(left, start, size.width - left - right, size.height - start - bottom, xRange, yTicks.first()..yTicks.last())
    put(yTitle, 0f, top + yTitle.size.height / 2f)
    yTicks.forEachIndexed { i, t ->
        drawLine(c.grid, Offset(left, a.py(t)), Offset(left + a.w, a.py(t)), 1f)
        put(yText[i], left - 6.dp.toPx(), a.py(t), 1f)
    }
    drawLine(c.axis, Offset(left, a.top + a.h), Offset(left + a.w, a.top + a.h), 1.5f)
    if (xTicks != null) xTicks.forEach { put(text(m, Fmt.num(it, tickDecimals(xTicks)), c.axis), a.px(it), a.top + a.h + 11.dp.toPx(), 0.5f) }
    else {
        // Skips names when there is no room for all of them
        val slot = a.w / ((xRange.endInclusive - xRange.start).toFloat())
        val every = max(1, ceil(34.dp.toPx() / slot).toInt())
        xNames.forEachIndexed { i, n -> if (i % every == 0) put(text(m, n, c.axis, maxWidth = slot * every - 4.dp.toPx()), a.px(i.toDouble()), a.top + a.h + 11.dp.toPx(), 0.5f) }
    }
    put(text(m, xLabel, c.axis, maxWidth = a.w), left + a.w / 2, size.height - 9.dp.toPx(), 0.5f)
    return a
}

/** Means with ± standard error and the letters of the test; long names or many bars go sideways. */
@Composable
fun BarsChart(b: BarsBlock) {
    val c = chartColors()
    val items = b.items.filter { !it.mean.isNaN() }
    if (items.isEmpty()) return
    fun se(v: Double) = if (v.isNaN()) 0.0 else v
    val ticks = niceTicks(min(0.0, items.minOf { it.mean - se(it.se) }), max(0.0, items.maxOf { it.mean + se(it.se) }))
    if (items.size <= 6 && items.all { it.label.length <= 9 && it.group.length <= 9 }) {
        ChartCard(b.title) { m ->
            val a = axes(m, c, 0f, null, ticks + (ticks.last() + ticks[1] - ticks[0]), items.map { it.label }, -0.5..(items.size - 0.5), "", b.y)
            val barW = min(a.w / items.size * 0.6f, 56.dp.toPx())
            items.forEachIndexed { i, it ->
                val x = a.px(i.toDouble())
                val y = a.py(max(it.mean, 0.0))
                drawRect(c.bar, Offset(x - barW / 2, y), Size(barW, a.py(min(it.mean, 0.0)) - y))
                if (se(it.se) > 0) errorBar(c, x, a.py(it.mean - it.se), a.py(it.mean + it.se), 5.dp.toPx())
                if (it.group.isNotBlank()) put(text(m, it.group, c.text, 13, bold = true), x, min(y, a.py(it.mean + se(it.se))) - 11.dp.toPx(), 0.5f)
            }
        }
    } else {
        ChartCard(b.title, heightDp = 46 + items.size * 34) { m ->
            val names = items.map { text(m, it.label, c.text, 12, maxWidth = size.width * 0.32f) }
            val groups = items.map { text(m, it.group, c.text, 12, bold = true) }
            val left = names.maxOf { it.size.width } + 8.dp.toPx()
            val w = size.width - left - groups.maxOf { it.size.width } - 14.dp.toPx()
            val top = 22.dp.toPx()
            val row = (size.height - top - 22.dp.toPx()) / items.size
            val lo = ticks.first()
            val hi = ticks.last()
            fun x(v: Double) = left + ((v - lo) / (hi - lo) * w).toFloat()
            put(text(m, b.y, c.axis), 0f, 8.dp.toPx())
            ticks.forEach { t ->
                drawLine(c.grid, Offset(x(t), top), Offset(x(t), size.height - 20.dp.toPx()), 1f)
                put(text(m, Fmt.num(t, tickDecimals(ticks)), c.axis), x(t), size.height - 9.dp.toPx(), 0.5f)
            }
            items.forEachIndexed { i, it ->
                val y = top + row * (i + 0.5f)
                val from = x(min(it.mean, 0.0))
                put(names[i], left - 6.dp.toPx(), y, 1f)
                drawRect(c.bar, Offset(from, y - row * 0.3f), Size(x(max(it.mean, 0.0)) - from, row * 0.6f))
                if (se(it.se) > 0) {
                    val cap = 4.dp.toPx()
                    drawLine(c.surface, Offset(x(it.mean - it.se), y), Offset(x(it.mean + it.se), y), 5f)
                    drawLine(c.axis, Offset(x(it.mean - it.se), y), Offset(x(it.mean + it.se), y), 2.5f)
                    drawLine(c.axis, Offset(x(it.mean + it.se), y - cap), Offset(x(it.mean + it.se), y + cap), 2.5f)
                }
                put(groups[i], x(max(it.mean + se(it.se), 0.0)) + 8.dp.toPx(), y)
            }
        }
    }
}

private fun DrawScope.errorBar(c: ChartColors, x: Float, y1: Float, y2: Float, cap: Float, color: Color = c.axis) {
    drawLine(c.surface, Offset(x, y1), Offset(x, y2), 5f)
    drawLine(color, Offset(x, y1), Offset(x, y2), 2.5f)
    drawLine(color, Offset(x - cap, y1), Offset(x + cap, y1), 2.5f)
    drawLine(color, Offset(x - cap, y2), Offset(x + cap, y2), 2.5f)
}

/** One line per level of a factor: interaction, time profiles; a single series is the scree plot. */
@Composable
fun LinesChart(b: LinesBlock) {
    val c = chartColors()
    val colors = if (isSystemInDarkTheme()) seriesDark else seriesLight
    val ys = b.series.flatMap { s -> s.y.mapIndexed { i, y -> listOf(y - (s.err.getOrNull(i) ?: 0.0), y + (s.err.getOrNull(i) ?: 0.0)) }.flatten() }.filter { it.isFinite() }
    val xs = b.series.flatMap { it.x }.filter { it.isFinite() }
    if (ys.isEmpty() || xs.isEmpty()) return
    if (b.series.size > colors.size) {
        SectionCard(b.title) {
            Text(tr("São linhas demais para um gráfico legível no celular. Veja as médias nos quadros.", "Too many lines for a readable chart on the phone. See the means in the tables.", "Son demasiadas líneas para un gráfico legible en el teléfono. Vea las medias en los cuadros."))
        }
        return
    }
    val names = b.names.isNotEmpty()
    ChartCard(b.title, b.note, heightDp = 280 + (if (b.series.size > 1) 20 * ((b.series.size + 1) / 2) else 0)) { m ->
        var top = 0f
        if (b.series.size > 1) {
            // Legend inside the image, two per line, so that it goes with the PNG
            b.series.forEachIndexed { i, s ->
                val x = size.width / 2 * (i % 2)
                val y = 10.dp.toPx() + 20.dp.toPx() * (i / 2)
                drawLine(colors[i], Offset(x, y), Offset(x + 18.dp.toPx(), y), 2.dp.toPx())
                drawCircle(colors[i], 4.dp.toPx(), Offset(x + 9.dp.toPx(), y))
                put(text(m, s.name, c.text, 12, maxWidth = size.width / 2 - 28.dp.toPx()), x + 24.dp.toPx(), y)
            }
            top = 20.dp.toPx() * ((b.series.size + 1) / 2) + 6.dp.toPx()
        }
        val yt = niceTicks(if (ys.min() >= 0 && ys.min() < 0.3 * ys.max()) 0.0 else ys.min(), ys.max())
        val xt = if (names) null else niceTicks(xs.min(), xs.max())
        val range = if (names) -0.3..(b.names.size - 0.7) else xt!!.first()..xt.last()
        val a = axes(m, c, top, xt, yt, b.names, range, b.x, b.y)
        b.series.forEachIndexed { i, s ->
            val pts = s.x.indices.filter { s.x[it].isFinite() && s.y.getOrElse(it) { Double.NaN }.isFinite() }
            pts.zipWithNext().forEach { (p, q) -> drawLine(colors[i], Offset(a.px(s.x[p]), a.py(s.y[p])), Offset(a.px(s.x[q]), a.py(s.y[q])), 2.dp.toPx()) }
            pts.forEach { p ->
                val e = s.err.getOrNull(p) ?: 0.0
                if (e > 0) errorBar(c, a.px(s.x[p]), a.py(s.y[p] - e), a.py(s.y[p] + e), 3.dp.toPx(), colors[i])
                drawCircle(c.surface, 6.dp.toPx(), Offset(a.px(s.x[p]), a.py(s.y[p])))
                drawCircle(colors[i], 4.dp.toPx(), Offset(a.px(s.x[p]), a.py(s.y[p])))
            }
        }
    }
}

/** Points with an optional line or curve. */
@Composable
fun ScatterChart(b: ScatterBlock) {
    val c = chartColors()
    if (b.px.isEmpty()) return
    ChartCard(b.title, b.note, heightDp = 280) { m ->
        val allX = (b.px + b.cx).filter { it.isFinite() }
        val allY = (b.py + b.cy).filter { it.isFinite() }
        val xt = niceTicks(allX.min(), allX.max())
        val yt = niceTicks(allY.min(), allY.max())
        val a = axes(m, c, 0f, xt, yt, emptyList(), xt.first()..xt.last(), b.x, b.y)
        if (b.cx.size > 1) {
            val path = Path()
            b.cx.indices.filter { b.cy[it].isFinite() }.forEachIndexed { i, k ->
                if (i == 0) path.moveTo(a.px(b.cx[k]), a.py(b.cy[k])) else path.lineTo(a.px(b.cx[k]), a.py(b.cy[k]))
            }
            drawPath(path, c.accent, style = Stroke(width = 2.dp.toPx()))
        }
        val r = (if (b.px.size > 60) 3 else 4).dp.toPx()
        b.px.indices.forEach { i ->
            val p = Offset(a.px(b.px[i]), a.py(b.py[i]))
            drawCircle(c.surface, r + 1.dp.toPx(), p)
            drawCircle(c.bar, r, p)
            b.labels.getOrNull(i)?.let { l ->
                val t = text(m, l, c.text, 10, maxWidth = 80.dp.toPx())
                val right = p.x + 7.dp.toPx() + t.size.width < size.width
                put(t, if (right) p.x + 7.dp.toPx() else p.x - 7.dp.toPx(), p.y, if (right) 0f else 1f)
            }
        }
    }
}

/** Histogram with Sturges' number of classes. */
@Composable
fun HistogramChart(b: HistBlock) {
    val c = chartColors()
    val lo = b.values.minOrNull() ?: return
    val hi = b.values.max()
    ChartCard(b.title, heightDp = 220) { m ->
        val k = if (hi > lo) max(3, ceil(1 + 3.322 * log10(b.values.size.toDouble())).toInt()) else 1
        val from = if (hi > lo) lo else lo - 0.5
        val width = if (hi > lo) (hi - lo) / k else 1.0
        val counts = IntArray(k)
        b.values.forEach { v -> counts[min(k - 1, ((v - from) / width).toInt().coerceAtLeast(0))]++ }
        val yt = niceTicks(0.0, counts.max().toDouble(), 4).filter { it == floor(it) }
        val ends = listOf(from, from + k * width)
        val a = axes(m, c, 0f, emptyList(), yt, emptyList(), ends[0]..ends[1], "", tr("Frequência", "Frequency", "Frecuencia"))
        counts.forEachIndexed { i, n ->
            val x = a.px(from + i * width)
            drawRect(c.bar, Offset(x + 1.dp.toPx(), a.py(n.toDouble())), Size(a.px(from + (i + 1) * width) - x - 2.dp.toPx(), a.py(0.0) - a.py(n.toDouble())))
        }
        val every = max(1, ceil(k / 5.0).toInt())
        for (i in 0..k step every) put(text(m, Fmt.num(from + i * width, if (hi - lo < 10) 2 else if (hi - lo < 100) 1 else 0), c.axis), a.px(from + i * width), a.top + a.h + 11.dp.toPx(), 0.5f)
    }
}

/** Correlation matrix: blue for positive, red for negative, neutral at zero, with the value in each cell. */
@Composable
fun HeatChart(b: HeatBlock) {
    val c = chartColors()
    val dark = isSystemInDarkTheme()
    val mid = if (dark) Color(0xFF3A3C42) else Color(0xFFF0F1F3)
    val plus = if (dark) Color(0xFF3D8BE6) else Color(0xFF1F62B8)
    val minus = if (dark) Color(0xFFE05C5C) else Color(0xFFC23B3B)
    val n = b.names.size
    ChartCard(b.title, b.note, heightDp = 28 + n * 42, widthDp = 110 + n * 46) { m ->
        val left = 104.dp.toPx()
        val top = 26.dp.toPx()
        val w = min((size.width - left) / n, 64.dp.toPx())
        val h = (size.height - top) / n
        b.names.forEachIndexed { i, name ->
            put(text(m, "${i + 1}  $name", c.text, 11, maxWidth = left - 8.dp.toPx()), 0f, top + h * (i + 0.5f))
            put(text(m, "${i + 1}", c.axis, 11), left + w * (i + 0.5f), top / 2, 0.5f)
            for (j in 0 until n) {
                val r = b.r[i][j]
                val color = if (r.isNaN()) mid else lerp(mid, if (r >= 0) plus else minus, abs(r).toFloat().coerceIn(0f, 1f))
                drawRect(color, Offset(left + w * j + 1.dp.toPx(), top + h * i + 1.dp.toPx()), Size(w - 2.dp.toPx(), h - 2.dp.toPx()))
                val p = b.p[i][j]
                val stars = if (i == j || p.isNaN()) "" else if (p < 0.01) "**" else if (p < 0.05) "*" else ""
                val ink = if (color.luminance() > 0.18f) Color(0xFF16181D) else Color.White
                put(text(m, Fmt.num(r, 2) + stars, ink, 11), left + w * (j + 0.5f), top + h * (i + 0.5f), 0.5f)
            }
        }
    }
}

/** Field map. With up to 8 treatments each one has its tint; the name is always written in the plot. */
@Composable
fun FieldChart(b: FieldBlock) {
    val c = chartColors()
    val rows = b.cells.size
    val cols = b.cells.firstOrNull()?.size ?: return
    if (rows * cols > 800) {
        SectionCard(b.title) {
            Note(b.note)
            Text(tr("O croqui é grande demais para desenhar no celular. O sorteio completo está no relatório.", "The layout is too large to draw on the phone. The complete draw is in the report.", "El croquis es demasiado grande para dibujarlo en el teléfono. El sorteo completo está en el informe."))
        }
        return
    }
    val colors = if (isSystemInDarkTheme()) seriesDark else seriesLight
    val tinted = b.cells.flatten().maxOf { it.color } < colors.size
    val lines = b.cells.flatten().maxOf { it.text.count { ch -> ch == '\n' } + 1 }
    val rowDp = 14 + 16 * lines
    val side = if (b.side.isEmpty()) 0 else 58
    ChartCard(b.title, b.note, heightDp = rows * rowDp + 4, widthDp = side + cols * 84) { m ->
        val left = side.dp.toPx()
        val w = (size.width - left) / cols
        val h = rowDp.dp.toPx()
        val gap = 1.5.dp.toPx()
        b.cells.forEachIndexed { i, row ->
            if (side > 0) put(text(m, "${b.side} ${i + 1}", c.axis, 11, maxWidth = left - 4.dp.toPx()), 0f, h * (i + 0.5f))
            row.forEachIndexed { j, plot ->
                if (plot.color < 0) return@forEachIndexed
                val fill = if (tinted) lerp(c.surface, colors[plot.color], 0.28f) else lerp(c.surface, c.axis, 0.12f)
                drawRect(fill, Offset(left + w * j + gap, h * i + gap), Size(w - 2 * gap, h - 2 * gap))
                put(text(m, plot.text, c.text, 11, maxWidth = w - 6 * gap, lines = lines, center = true), left + w * (j + 0.5f), h * (i + 0.5f), 0.5f)
            }
        }
    }
}
