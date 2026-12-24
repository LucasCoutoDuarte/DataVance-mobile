package com.datavance.mobile.core

/**
 * Reads data typed or pasted from a spreadsheet (Excel, Google Sheets, Calc).
 *
 * - Separators: tab, semicolon or spaces. When a line has none of them, commas separate values.
 * - Decimal comma (pt-BR) is accepted whenever commas are not the separator.
 * - Missing values: empty cell, "-", ".", "NA", "NaN" -> NaN.
 */
object DataParser {

    data class Table(val labels: List<String>, val rows: List<List<Double>>, val response: String = defaultResponse)

    private val missing = setOf("", "-", ".", "na", "nan", "n/a", "*")

    /** Factorial A x B: cells[i * levelsB.size + j] has the replicates (or blocks) of level i of A with level j of B. */
    data class Factorial(
        val factorA: String, val factorB: String,
        val levelsA: List<String>, val levelsB: List<String>,
        val cells: List<List<Double>>,
        val response: String = defaultResponse,
    )

    /** Latin square: value and treatment index of each row x column. */
    data class Latin(val treatments: List<String>, val values: List<List<Double>>, val layout: List<List<Int>>, val response: String = defaultResponse)

    /**
     * One treatment per line, the name in the first column when it is not a number.
     * A header line is accepted, and with it also the long layout (Tratamento, Bloco or Repetição, Valor).
     */
    fun parseTreatments(text: String, blocks: Boolean = false): Table {
        val grid = grid(text)
        if (grid.isEmpty()) throw CalcException(tr("Informe os dados: um tratamento por linha.", "Enter the data: one treatment per row.", "Informe los datos: un tratamiento por fila."))
        val header = header(grid)
        val first = if (header == null) 0 else 1
        val body = grid.drop(first)

        if (header != null) longLayout(header, body, factors = 1, blocks)?.let { (keys, cells) ->
            return Table(keys.map { it[0] }, cells, responseName(header))
        }
        if (header != null && treatmentsInColumns(header, body))
            return Table(header, header.indices.map { c -> body.mapIndexed { i, r -> value(r.getOrElse(c) { "" }, i + 2) } })

        // With a header, or when every line has the same size, one text cell makes the first column the names
        val uniform = body.all { it.size == body[0].size }
        val named = body.any { isText(it[0]) } && uniform || header != null && repColumns(header).none { it == 0 } && !isNumberedRep(header[0])
        val labels = mutableListOf<String>()
        val rows = mutableListOf<List<Double>>()
        body.forEachIndexed { i, cells ->
            val hasLabel = named || isText(cells[0])
            val values = (if (hasLabel) cells.drop(1) else cells).map { value(it, i + first + 1) }
            if (values.isEmpty()) throw CalcException(tr("A linha ${i + first + 1} não tem valores.", "Row ${i + first + 1} has no values.", "La fila ${i + first + 1} no tiene valores."))
            labels += (if (hasLabel) cells[0] else "").ifBlank { "T${rows.size + 1}" }
            rows += values
        }
        return Table(labels, rows)
    }

    /**
     * Factor A, factor B and the replicates (or blocks) of each combination on one line; or, with a
     * header, the long layout (A, B, Bloco or Repetição, Valor). A blank level of A repeats the one above.
     */
    fun parseFactorial(text: String, blocks: Boolean): Factorial {
        val grid = grid(text)
        if (grid.isEmpty()) throw CalcException(tr("Informe os dados: fator A, fator B e as repetições em cada linha.", "Enter the data: factor A, factor B and the replications in each row.", "Informe los datos: factor A, factor B y las repeticiones en cada fila."))
        val header = header(grid)
        val first = if (header == null) 0 else 1
        var last = ""
        val body = grid.drop(first).mapIndexed { i, r ->
            if (r.size < 3) throw CalcException(tr("Linha ${i + first + 1}: informe o nível de A, o nível de B e os valores.", "Row ${i + first + 1}: enter the level of A, the level of B and the values.", "Fila ${i + first + 1}: informe el nivel de A, el nivel de B y los valores."))
            last = r[0].ifBlank { last }
            if (last.isEmpty() || r[1].isBlank()) throw CalcException(tr("Linha ${i + first + 1}: falta o nível do fator.", "Row ${i + first + 1}: the level of the factor is missing.", "Fila ${i + first + 1}: falta el nivel del factor."))
            listOf(last) + r.drop(1)
        }
        val nameA = header?.getOrNull(0)?.ifBlank { null } ?: tr("Fator A", "Factor A", "Factor A")
        val nameB = header?.getOrNull(1)?.ifBlank { null } ?: tr("Fator B", "Factor B", "Factor B")
        val (keys, rows) = header?.let { longLayout(it, body, factors = 2, blocks) } ?: run {
            val keys = body.map { it.take(2) }
            if (keys.toSet().size < keys.size) {
                val k = keys.groupBy { it }.values.first { it.size > 1 }.first()
                throw CalcException(
                    tr(
                        "A combinação ${k[0]} × ${k[1]} aparece em mais de uma linha. Ponha as repetições na mesma linha ou, com um valor por linha, use um cabeçalho com as colunas A, B, ${if (blocks) "Bloco" else "Repetição"} e Valor.",
                        "The combination ${k[0]} × ${k[1]} appears in more than one row. Put the replications in the same row or, with one value per row, use a header with the columns A, B, ${if (blocks) "Block" else "Rep"} and Value.",
                        "La combinación ${k[0]} × ${k[1]} aparece en más de una fila. Ponga las repeticiones en la misma fila o, con un valor por fila, use un encabezado con las columnas A, B, ${if (blocks) "Bloque" else "Rep"} y Valor.",
                    ),
                )
            }
            keys to body.mapIndexed { i, r -> r.drop(2).map { value(it, i + first + 1) } }
        }
        val a = keys.map { it[0] }.distinct()
        val b = keys.map { it[1] }.distinct()
        if (a.size < 2 || b.size < 2) throw CalcException(tr("São necessários pelo menos 2 níveis de cada fator.", "At least 2 levels of each factor are needed.", "Se necesitan al menos 2 niveles de cada factor."))
        val byKey = keys.zip(rows).toMap()
        val cells = a.flatMap { la ->
            b.map { lb ->
                val v = byKey[listOf(la, lb)] ?: throw CalcException(tr("Falta a combinação $la × $lb.", "The combination $la × $lb is missing.", "Falta la combinación $la × $lb."))
                if (blocks) v else v.filterNot { it.isNaN() }
            }
        }
        return Factorial(nameA, nameB, a, b, cells, if (header != null && header.size - repColumns(header).size == 3) responseName(header) else defaultResponse)
    }

    /**
     * Latin square, either as the field map with "treatment:value" in each cell ("A:432"), or as four
     * columns: row, column, treatment and value (in any order when the header names them).
     */
    fun parseLatin(text: String): Latin {
        val grid = grid(text)
        if (grid.isEmpty()) throw CalcException(tr("Informe os dados do quadrado latino.", "Enter the data of the Latin square.", "Informe los datos del cuadrado latino."))
        val (plots, response) = if (grid.any { r -> r.any { ':' in it || '=' in it } }) latinMap(grid) to null else latinColumns(grid)
        val rows = plots.map { it.row }.distinct()
        val cols = plots.map { it.col }.distinct()
        val trts = plots.map { it.trt }.distinct()
        val n = trts.size
        if (n < 3 || rows.size != n || cols.size != n)
            throw CalcException(
                tr(
                    "No quadrado latino, linhas, colunas e tratamentos precisam ser iguais em número (pelo menos 3). Encontrei ${rows.size} linhas, ${cols.size} colunas e $n tratamentos.",
                    "In a Latin square, rows, columns and treatments must be equal in number (at least 3). Found ${rows.size} rows, ${cols.size} columns and $n treatments.",
                    "En el cuadrado latino, filas, columnas y tratamientos deben ser iguales en número (al menos 3). Encontré ${rows.size} filas, ${cols.size} columnas y $n tratamientos.",
                ),
            )
        val values = List(n) { MutableList(n) { Double.NaN } }
        val layout = List(n) { MutableList(n) { -1 } }
        plots.forEach { p ->
            val r = rows.indexOf(p.row)
            val c = cols.indexOf(p.col)
            if (layout[r][c] >= 0) throw CalcException(tr("A parcela da linha ${p.row}, coluna ${p.col} aparece mais de uma vez.", "The plot in row ${p.row}, column ${p.col} appears more than once.", "La parcela de la fila ${p.row}, columna ${p.col} aparece más de una vez."))
            layout[r][c] = trts.indexOf(p.trt)
            values[r][c] = p.value
        }
        layout.forEachIndexed { r, line ->
            val c = line.indexOf(-1)
            if (c >= 0) throw CalcException(tr(
                "Falta a parcela da linha ${rows[r]}, coluna ${cols[c]}. Se ela foi perdida, informe o tratamento e use \"-\" no valor.",
                "The plot in row ${rows[r]}, column ${cols[c]} is missing. If it was lost, enter the treatment and use \"-\" as the value.",
                "Falta la parcela de la fila ${rows[r]}, columna ${cols[c]}. Si se perdió, informe el tratamiento y use \"-\" en el valor.",
            ))
        }
        return Latin(trts, values, layout, response ?: defaultResponse)
    }

    private fun responseName(header: List<String>) = header[header.indices.last { it !in repColumns(header) }].ifBlank { defaultResponse }

    /** The wide layout of the desktop program: one treatment per column, its name on top. */
    private fun treatmentsInColumns(header: List<String>, body: List<List<String>>): Boolean =
        header.none { it.isBlank() || isNumberedRep(it) || plain(it) in repNames || plain(it) in treatmentNames } &&
            body.all { r -> r.size <= header.size && r.none(::isText) }

    private class Plot(val row: String, val col: String, val trt: String, val value: Double)

    private fun latinMap(grid: List<List<String>>): List<Plot> = grid.flatMapIndexed { r, cells ->
        cells.mapIndexed { c, cell ->
            val at = cell.indexOfFirst { it == ':' || it == '=' }
            if (at <= 0) throw CalcException(tr("Linha ${r + 1}: escreva cada parcela como tratamento:valor, por exemplo A:432.", "Row ${r + 1}: write each plot as treatment:value, for example A:432.", "Fila ${r + 1}: escriba cada parcela como tratamiento:valor, por ejemplo A:432."))
            Plot("${r + 1}", "${c + 1}", cell.take(at).trim(), value(cell.drop(at + 1).trim(), r + 1))
        }
    }

    private fun latinColumns(grid: List<List<String>>): Pair<List<Plot>, String?> {
        val header = header(grid)
        val names = header?.map(::plain)
        fun find(vararg options: String) = names?.indexOfFirst { n -> options.any { n == it || n.startsWith("$it ") } } ?: -1
        var order = listOf(find("linha", "lin", "row", "fila", "rows"), find("coluna", "col", "column", "columna"), find("tratamento", "tratamentos", "trat", "trt", "treat", "treatment", "tratamiento"))
        if (order.any { it < 0 } || order.toSet().size < 3) order = listOf(0, 1, 2)
        if (grid.any { it.size != 4 })
            throw CalcException(
                tr(
                    "Não sei qual tratamento está em cada parcela. Escreva cada uma como tratamento:valor (A:432) ou use quatro colunas: Linha, Coluna, Tratamento e Valor.",
                    "The treatment of each plot is unknown. Write each one as treatment:value (A:432) or use four columns: Row, Column, Treatment and Value.",
                    "No sé qué tratamiento hay en cada parcela. Escriba cada una como tratamiento:valor (A:432) o use cuatro columnas: Fila, Columna, Tratamiento y Valor.",
                ),
            )
        val v = (0..3).first { it !in order }
        val first = if (header == null) 0 else 1
        return grid.drop(first).mapIndexed { i, r ->
            if (order.any { r[it].isBlank() }) throw CalcException(tr("Linha ${i + first + 1}: informe linha, coluna e tratamento.", "Row ${i + first + 1}: enter row, column and treatment.", "Fila ${i + first + 1}: informe fila, columna y tratamiento."))
            Plot(r[order[0]], r[order[1]], r[order[2]], value(r[v], i + first + 1))
        } to header?.get(v)?.ifBlank { null }
    }

    /**
     * One observation per line. Returns the distinct factor levels with their values, or null when the
     * table is not in this layout. In blocks, each block is a column (NaN when the plot is missing).
     */
    private fun longLayout(header: List<String>, body: List<List<String>>, factors: Int, blocks: Boolean): Pair<List<List<String>>, List<List<Double>>>? {
        val rep = repColumns(header).singleOrNull()
        val columns = header.indices.filter { it != rep }
        if (rep == null) {
            // Without a replicate column it is only long when some combination repeats
            if (header.size != factors + 1 || body.any { it.size != header.size }) return null
            val keys = body.map { it.take(factors) }
            if (keys.toSet().size == keys.size) return null
            if (blocks) throw CalcException(tr("Para o delineamento em blocos, inclua uma coluna \"Bloco\".", "For the design in blocks, include a \"Block\" column.", "Para el diseño en bloques, incluya una columna \"Bloque\"."))
        } else {
            if (header.size < factors + 2) return null
            if (header.size > factors + 2)
                throw CalcException(columns.drop(factors).joinToString { header[it] }.let {
                    tr("Há mais de uma coluna de resposta ($it). Deixe só uma.", "There is more than one response column ($it). Keep only one.", "Hay más de una columna de respuesta ($it). Deje solo una.")
                })
        }
        val values = LinkedHashMap<List<String>, LinkedHashMap<String, Double>>()
        body.forEachIndexed { i, r ->
            if (r.size != header.size) throw CalcException(tr("A linha ${i + 2} tem ${r.size} colunas; o cabeçalho tem ${header.size}.", "Row ${i + 2} has ${r.size} columns; the header has ${header.size}.", "La fila ${i + 2} tiene ${r.size} columnas; el encabezado tiene ${header.size}."))
            val key = columns.take(factors).map { r[it] }
            if (key.any { it.isBlank() }) throw CalcException(tr("Linha ${i + 2}: falta o nome do tratamento ou do nível.", "Row ${i + 2}: the name of the treatment or level is missing.", "Fila ${i + 2}: falta el nombre del tratamiento o del nivel."))
            val cell = values.getOrPut(key) { LinkedHashMap() }
            // In DIC the replicate number does not matter, only that every observation enters
            val slot = if (blocks) r[rep!!] else "$i"
            if (cell.put(slot, value(r[columns.last()], i + 2)) != null)
                throw CalcException(key.joinToString(" × ").let { tr("$it aparece mais de uma vez no bloco $slot.", "$it appears more than once in block $slot.", "$it aparece más de una vez en el bloque $slot.") })
        }
        val slots = values.values.flatMap { it.keys }.distinct()
        return values.keys.toList() to values.values.map { c -> if (blocks) slots.map { c[it] ?: Double.NaN } else c.values.toList() }
    }

    // ------------------------------------------------------------ cells and headers

    /** Cells of every non-empty line. Tab or semicolon tables keep their columns aligned, blanks included. */
    private fun grid(text: String): List<List<String>> {
        val lines = lines(text)
        val delimiter = if (lines.any { '\t' in it }) '\t' else if (lines.any { ';' in it }) ';' else null
        if (delimiter == null) return lines.map { splitLine(it.trim()) }
        val rows = lines.map { l -> l.split(delimiter).map { it.trim() } }.filter { r -> r.any { it.isNotEmpty() } }
        val width = rows.maxOfOrNull { it.size } ?: 0
        val used = (0 until width).filter { c -> rows.any { !it.getOrNull(c).isNullOrEmpty() } }
        return rows.map { r -> used.map { r.getOrNull(it).orEmpty() } }
    }

    private fun isText(cell: String) = !isMissing(cell) && toNumber(cell) == null

    /** First line without numbers and with at least two texts, or one that starts with "Tratamento" (blocks named 1, 2, 3...). */
    private fun header(grid: List<List<String>>): List<String>? {
        val h = grid[0]
        if (grid.size < 2) return null
        val onlyText = h.none { toNumber(it) != null } && h.count(::isText) >= 2 && h.none { ':' in it }
        return h.takeIf { onlyText || plain(h[0]) in treatmentNames }
    }

    private val treatmentNames = setOf(
        "trat", "trats", "trt", "tratamento", "tratamentos", "treat", "treatment", "treatments", "tratamiento", "tratamientos",
        "dose", "doses", "dosis", "rate", "nivel", "niveis", "level", "levels",
    )

    private fun plain(s: String): String =
        java.text.Normalizer.normalize(s.trim().lowercase(), java.text.Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").trimEnd('.')

    private val repNames = setOf("r", "rep", "reps", "repeticao", "repeticoes", "replicate", "bloco", "blocos", "bl", "block", "blocks", "bloque", "bloques", "replication", "repeticion", "repeticiones")

    private fun repColumns(header: List<String>): List<Int> = header.indices.filter { plain(header[it]) in repNames }

    /** "R1", "Rep 2", "Bloco 3" */
    private fun isNumberedRep(name: String) = Regex("(r|rep|repeticao|repeticion|bl|b|bloco|block|bloque) ?\\d+").matches(plain(name))

    private fun value(cell: String, line: Int): Double =
        toNumber(cell) ?: if (isMissing(cell)) Double.NaN else throw CalcException(tr("Valor inválido \"$cell\" na linha $line.", "Invalid value \"$cell\" in row $line.", "Valor inválido \"$cell\" en la fila $line."))

    /** Every number of the text, in order (one variable). */
    fun parseValues(text: String): List<Double> =
        lines(text).asSequence().flatMap { splitLine(it.trim()).asSequence() }
            .filterNot { isMissing(it) }
            .map { toNumber(it) ?: throw CalcException(tr("Valor inválido \"$it\".", "Invalid value \"$it\".", "Valor inválido \"$it\".")) }
            .toList()

    /** Whether the first line names the columns. */
    fun hasHeader(text: String): Boolean {
        val first = lines(text).firstOrNull() ?: return false
        return splitLine(first.trim()).any(::isText)
    }

    private val defaultResponse: String get() = tr("Valor", "Value", "Valor")

    /** Lines with something in them; the ones that start with # are comments, as in the desktop program. */
    private fun lines(text: String) = text.lines().filter { it.isNotBlank() && !it.trimStart().startsWith("#") }

    internal fun splitLine(line: String): List<String> = when {
        line.contains('\t') -> line.split('\t').map { it.trim() }
        line.contains(';') -> line.split(';').map { it.trim() }
        line.contains(Regex("\\s")) -> line.split(Regex("\\s+"))
        line.contains(',') && !looksLikeDecimalComma(line) -> line.split(',').map { it.trim() }
        else -> listOf(line)
    }

    /** "12,5" alone on a line is a decimal number, not two values. */
    private fun looksLikeDecimalComma(line: String) = Regex("^-?\\d+,\\d+$").matches(line)

    internal fun toNumber(cell: String): Double? {
        if (isMissing(cell)) return null
        var s = cell.replace("\u00A0", "")
        // 1.234,56 -> 1234.56 ; 12,5 -> 12.5
        if (s.contains(',') && s.contains('.')) s = s.replace(".", "")
        s = s.replace(',', '.')
        return s.toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    internal fun isMissing(cell: String) = cell.trim().lowercase() in missing
}
