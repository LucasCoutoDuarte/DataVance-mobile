package com.datavance.mobile.core

import org.json.JSONArray
import org.json.JSONObject

class CalcException(message: String) : Exception(message)

/** One piece of a result, drawn as a card. */
sealed interface Block {
    val title: String
}

data class TextBlock(override val title: String, val lines: List<String>) : Block
data class TableBlock(override val title: String, val note: String, val head: List<String>, val rows: List<List<String>>) : Block
data class Bar(val label: String, val mean: Double, val se: Double, val group: String)
data class BarsBlock(override val title: String, val y: String, val items: List<Bar>) : Block
data class Series(val name: String, val x: List<Double>, val y: List<Double>, val err: List<Double>)

/** Lines joining the means of each series; [names] labels the x positions 0, 1, 2... when they are not numbers. */
data class LinesBlock(
    override val title: String, val x: String, val y: String, val note: String, val names: List<String>, val series: List<Series>,
) : Block

data class ScatterBlock(
    override val title: String, val x: String, val y: String, val note: String,
    val px: List<Double>, val py: List<Double>, val cx: List<Double>, val cy: List<Double>, val labels: List<String>,
) : Block

data class HeatBlock(override val title: String, val note: String, val names: List<String>, val r: List<List<Double>>, val p: List<List<Double>>) : Block
data class HistBlock(override val title: String, val values: List<Double>) : Block
data class Plot(val text: String, val color: Int)
data class FieldBlock(override val title: String, val note: String, val side: String, val cells: List<List<Plot>>) : Block

/** [data] is a table made by the section (field book, transformed values); [design], the ANOVA design it is for. */
data class Outcome(val title: String, val blocks: List<Block>, val report: String, val data: String, val design: Int)

data class Topic(
    val id: String, val group: String, val title: String, val keywords: String, val body: String,
    val hasSample: Boolean, val design: Int?,
)

data class Prompt(val system: String, val user: String, val omittedLines: Int)

/** Typed access to the C++ engine; throws [CalcException] with its message when the data do not serve. */
object Engine {
    fun compute(a: Analysis): Outcome {
        val (text, options) = EngineInput.of(a)
        return parseOutcome(call(a.section.kind, text, options))
    }

    /** Applies transformation number [kind] to the response columns and returns the new table and a note. */
    fun transform(a: Analysis, kind: Int): Pair<String, String> {
        val (text, options) = EngineInput.of(a)
        val o = parseOutcome(call("transform", text, options.filterKeys { it == "roles" } + ("kind" to "$kind")))
        return o.data.trimEnd() to (o.blocks.filterIsInstance<TableBlock>().firstOrNull()?.note ?: "")
    }

    fun sample(options: Map<String, String>): String = checked(call("sample", "", options)).getString("data").trimEnd()

    fun manual(): List<Topic> = checked(call("manual", "", emptyMap())).getJSONArray("topics").objects().map {
        Topic(
            it.getString("id"), it.getString("group"), it.getString("title"), it.getString("keywords"), it.getString("body"),
            hasSample = it.getBoolean("sample"),
            design = if (it.getBoolean("design")) it.getInt("option") else null,
        )
    }

    fun prompt(report: String, options: Map<String, String>): Prompt {
        val o = checked(call("prompt", report, options))
        return Prompt(o.getString("system"), o.getString("user"), o.getInt("omitted"))
    }

    /** Numbers of the [answer] that are not in the [sources]. */
    fun unknownNumbers(answer: String, sources: String): List<String> =
        checked(call("check", answer, mapOf("sources" to sources))).getJSONArray("numbers").strings()

    fun docx(report: String): ByteArray = native { NativeCore.docx(Lang.index, report.toByteArray()) }

    private fun call(kind: String, text: String, options: Map<String, String>): String {
        val packed = options.entries.joinToString("") { "${it.key}\u0000${it.value.replace("\u0000", "")}\u0000" }
        return native { NativeCore.run(Lang.index, kind.toByteArray(), text.toByteArray(), packed.toByteArray()) }.toString(Charsets.UTF_8)
    }

    /** The bridge turns a failure of the C++ code, such as lack of memory, into this exception. */
    private fun native(call: () -> ByteArray): ByteArray = try {
        call()
    } catch (e: IllegalStateException) {
        throw CalcException(tr("O cálculo não coube na memória do celular.", "The calculation did not fit in the memory of the phone.", "El cálculo no cupo en la memoria del teléfono."))
    }

    internal fun parseOutcome(json: String): Outcome {
        val o = checked(json)
        return Outcome(o.getString("title"), o.getJSONArray("blocks").objects().mapNotNull(::block), o.getString("report"), o.getString("data"), o.getInt("design"))
    }

    private fun block(b: JSONObject): Block? {
        val title = b.getString("title")
        return when (b.getString("type")) {
            "text" -> TextBlock(title, b.getJSONArray("lines").strings())
            "table" -> TableBlock(title, b.getString("note"), b.getJSONArray("head").strings(), b.getJSONArray("rows").arrays().map { it.strings() })
            "bars" -> BarsBlock(title, b.getString("y"), b.getJSONArray("items").objects().map { Bar(it.getString("label"), it.num("mean"), it.num("se"), it.getString("group")) })
            "lines" -> LinesBlock(
                title, b.getString("x"), b.getString("y"), b.getString("note"), b.getJSONArray("names").strings(),
                b.getJSONArray("series").objects().map { Series(it.getString("name"), it.getJSONArray("x").numbers(), it.getJSONArray("y").numbers(), it.getJSONArray("err").numbers()) },
            )
            "scatter" -> ScatterBlock(
                title, b.getString("x"), b.getString("y"), b.getString("note"), b.getJSONArray("px").numbers(), b.getJSONArray("py").numbers(),
                b.getJSONArray("cx").numbers(), b.getJSONArray("cy").numbers(), b.getJSONArray("labels").strings(),
            )
            "heat" -> HeatBlock(
                title, b.getString("note"), b.getJSONArray("names").strings(),
                b.getJSONArray("r").arrays().map { it.numbers() }, b.getJSONArray("p").arrays().map { it.numbers() },
            )
            "hist" -> HistBlock(title, b.getJSONArray("values").numbers())
            "field" -> FieldBlock(title, b.getString("note"), b.getString("side"), b.getJSONArray("cells").arrays().map { r -> r.objects().map { Plot(it.getString("t"), it.getInt("c")) } })
            else -> null
        }
    }

    private fun checked(raw: String): JSONObject {
        val o = JSONObject(raw)
        if (!o.optBoolean("ok", false)) throw CalcException(o.optString("error").ifBlank { tr("Erro no cálculo.", "Calculation error.", "Error en el cálculo.") })
        return o
    }

    private fun JSONObject.num(key: String): Double = if (isNull(key)) Double.NaN else getDouble(key)
    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }
    private fun JSONArray.arrays(): List<JSONArray> = (0 until length()).map { getJSONArray(it) }
    private fun JSONArray.strings(): List<String> = (0 until length()).map { getString(it) }
    private fun JSONArray.numbers(): List<Double> = (0 until length()).map { if (isNull(it)) Double.NaN else getDouble(it) }
}

/** Turns what was typed into the table the engine reads. */
object EngineInput {
    fun of(a: Analysis): Pair<String, Map<String, String>> = when (a.section) {
        Section.Anova -> when (a.options["design"]) {
            "0", "1" -> treatments(a)
            "2" -> latin(a)
            "3", "4" -> factorial(a)
            else -> a.input to a.options
        }
        Section.Descriptive -> descriptive(a)
        else -> a.input to a.options
    }

    private fun Analysis.with(roles: String, table: String) = table to options + ("roles" to roles)
    private fun cell(s: String) = s.replace(Regex("[\\t\\r\\n]"), " ")
    private fun number(v: Double) = if (v.isNaN()) "NA" else v.toString()

    // The block or replicate goes first: a line that began with a name such as "#1" would be read as a comment
    private fun treatments(a: Analysis): Pair<String, Map<String, String>> {
        val blocks = a.options["design"] == "1"
        val t = DataParser.parseTreatments(a.input, blocks)
        val lines = t.rows.flatMapIndexed { i, r -> r.mapIndexed { j, v -> "${j + 1}\t${cell(t.labels[i])}\t${number(v)}" } }
        return a.with(if (blocks) "Blk,Trt,-" else "Rep,Trt,-", table(listOf(if (blocks) tr("Bloco", "Block", "Bloque") else "Rep", "Trat", t.response), lines))
    }

    private fun factorial(a: Analysis): Pair<String, Map<String, String>> {
        val blocks = a.options["design"] == "4"
        val f = DataParser.parseFactorial(a.input, blocks)
        val lines = f.cells.flatMapIndexed { i, r ->
            r.mapIndexed { j, v -> "${j + 1}\t${cell(f.levelsA[i / f.levelsB.size])}\t${cell(f.levelsB[i % f.levelsB.size])}\t${number(v)}" }
        }
        return a.with(if (blocks) "Blk,A,B,-" else "Rep,A,B,-", table(listOf(if (blocks) tr("Bloco", "Block", "Bloque") else "Rep", f.factorA, f.factorB, f.response), lines))
    }

    private fun latin(a: Analysis): Pair<String, Map<String, String>> {
        val q = DataParser.parseLatin(a.input)
        val lines = q.values.flatMapIndexed { r, row -> row.mapIndexed { c, v -> "${r + 1}\t${c + 1}\t${cell(q.treatments[q.layout[r][c]])}\t${number(v)}" } }
        return a.with("Row,Col,Trt,-", table(listOf(tr("Linha", "Row", "Fila"), tr("Coluna", "Column", "Columna"), "Trat", q.response), lines))
    }

    /** Numbers without a header are one variable, in any arrangement; with a header, each column is a variable. */
    private fun descriptive(a: Analysis): Pair<String, Map<String, String>> {
        if (DataParser.hasHeader(a.input)) return a.input to a.options
        val name = cell(a.options["name"].orEmpty()).trim().ifEmpty { tr("Variável", "Variable", "Variable") }
        return a.with("-", table(listOf(name), DataParser.parseValues(a.input).map { number(it) }))
    }

    private fun table(head: List<String>, lines: List<String>) = head.joinToString("\t") { cell(it) } + "\n" + lines.joinToString("\n") + "\n"
}
