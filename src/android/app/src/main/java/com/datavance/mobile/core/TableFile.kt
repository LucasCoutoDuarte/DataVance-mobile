package com.datavance.mobile.core

import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.ext.DefaultHandler2
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.math.BigDecimal
import java.math.MathContext
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import javax.xml.parsers.SAXParserFactory

/** One sheet (or the whole text file) as a rectangle of cells, without empty rows and columns around it. */
data class Sheet(val name: String, val rows: List<List<String>>) {
    val columns: Int get() = rows.firstOrNull()?.size ?: 0

    /** The first row is a header when it has text and none of its cells is a number. */
    val hasHeader: Boolean
        get() = rows.size > 1 && rows[0].none { DataParser.toNumber(it) != null } && rows[0].count { it.isNotBlank() } > columns / 2

    fun columnName(i: Int): String = if (hasHeader && rows[0][i].isNotBlank()) rows[0][i] else tr("Coluna ${i + 1}", "Column ${i + 1}", "Columna ${i + 1}")

    /** Every cell below the header is a number or a missing value, and there is at least one number. */
    fun isNumeric(i: Int): Boolean {
        val cells = dataRows.map { it[i] }
        return cells.any { DataParser.toNumber(it) != null } && cells.all { DataParser.toNumber(it) != null || DataParser.isMissing(it) }
    }

    val dataRows: List<List<String>> get() = if (hasHeader) rows.drop(1) else rows

    val numericColumns: List<Int> get() = (0 until columns).filter(::isNumeric)

    /** X and Y for the regression, with their names when there are any, leaving out the lines where either is missing. */
    fun pairsText(x: Int, y: Int): String =
        (if (hasHeader) "${columnName(x)}\t${columnName(y)}\n" else "") + dataRows.filter { DataParser.toNumber(it[x]) != null && DataParser.toNumber(it[y]) != null }.joinToString("\n") { "${it[x]}\t${it[y]}" }

    /** Text for the data field: the chosen columns, separated by tabs. */
    fun toText(cols: List<Int>, withHeader: Boolean = true): String =
        (if (withHeader) rows else dataRows)
            .map { r -> cols.map { r[it] } }
            .filter { r -> r.any { it.isNotBlank() } }
            .joinToString("\n") { it.joinToString("\t") }
}

/** Reads .xlsx, .csv and .txt files into [Sheet]s. Plain JVM code, so it is tested without a phone. */
object TableFile {
    const val MAX_BYTES = 10 * 1024 * 1024
    private const val MAX_XML = 60 * 1024 * 1024
    private const val MAX_IGNORED = 300L * 1024 * 1024      // images and other parts, only unpacked to get past them
    private const val MAX_CELL = 32_767                     // the limit of Excel itself
    private const val MAX_TEXT = 20_000_000                 // a long shared text can be repeated in every cell
    private const val MAX_DIGITS = 100                      // reading a number takes quadratic time in its digits
    private const val MAX_ROWS = 5000
    private const val MAX_COLUMNS = 200

    fun read(input: InputStream): List<Sheet> {
        val bytes = readLimited(input, MAX_BYTES, tr("O arquivo é grande demais (limite de 10 MB).", "The file is too large (limit of 10 MB).", "El archivo es demasiado grande (límite de 10 MB)."))
        if (bytes.isEmpty()) throw CalcException(tr("O arquivo está vazio.", "The file is empty.", "El archivo está vacío."))
        val sheets = when {
            bytes.startsWith(0x50, 0x4B) -> readXlsx(bytes)
            bytes.startsWith(0xD0, 0xCF, 0x11, 0xE0) ->
                throw CalcException(tr("Este é um Excel antigo (.xls) ou protegido por senha. Salve como .xlsx sem senha e tente de novo.", "This is an old Excel file (.xls) or a password-protected one. Save it as .xlsx without a password and try again.", "Este es un Excel antiguo (.xls) o protegido con contraseña. Guárdelo como .xlsx sin contraseña e intente de nuevo."))
            else -> listOf(Sheet("", readText(decode(bytes))))
        }
        val clean = sheets.map { it.copy(rows = trimEmpty(it.rows)) }.filter { it.rows.isNotEmpty() }
        if (clean.isEmpty()) throw CalcException(tr("Não encontrei dados neste arquivo.", "No data found in this file.", "No encontré datos en este archivo."))
        return clean
    }

    // ------------------------------------------------------------ text files

    private fun decode(bytes: ByteArray): String {
        if (bytes.startsWith(0xFF, 0xFE)) return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
        if (bytes.startsWith(0xFE, 0xFF)) return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        if (bytes.any { it.toInt() == 0 }) throw CalcException(tr("Tipo de arquivo não aceito. Use .xlsx, .csv ou .txt.", "File type not accepted. Use .xlsx, .csv or .txt.", "Tipo de archivo no aceptado. Use .xlsx, .csv o .txt."))
        val text = try {
            Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
        } catch (e: CharacterCodingException) {
            String(bytes, Charset.forName("windows-1252"))   // Excel's CSV on a Brazilian Windows
        }
        return text.removePrefix("\uFEFF")
    }

    internal fun readText(text: String): List<List<String>> {
        val lines = text.lines().filter { it.isNotBlank() }
        val delimiter = when {
            lines.any { '\t' in it } -> '\t'
            lines.any { ';' in it } -> ';'
            // A single column with decimal commas ("12,5") is not a comma separated file
            lines.any { ',' in it } && !lines.all { ',' !in it || Regex("\\s*-?\\d+,\\d+\\s*").matches(it) } &&
                !lines.all { looksSpaceSeparated(it) } -> ','
            else -> null
        }
        if (delimiter == null) return lines.map { DataParser.splitLine(it.trim()) }
        return splitQuoted(text, delimiter)
    }

    /** "T1 12,5 13,1": commas only inside numbers and more than one cell. */
    private fun looksSpaceSeparated(line: String): Boolean {
        val cells = line.trim().split(Regex("\\s+"))
        return cells.size > 1 && cells.all { ',' !in it || Regex("-?\\d+,\\d+").matches(it) }
    }

    /** CSV with quotes: "a;b" is one cell, "" is a quote, and a quoted cell may span lines. */
    private fun splitQuoted(text: String, delimiter: Char): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        fun endCell() { row += cleanCell(cell.toString()); cell.clear() }
        fun endRow() { endCell(); rows += row; row = mutableListOf() }
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                quoted && c == '"' && text.getOrNull(i + 1) == '"' -> { cell.append('"'); i++ }
                quoted && c == '"' -> quoted = false
                quoted -> cell.append(c)
                c == '"' && cell.isBlank() -> { cell.clear(); quoted = true }
                c == delimiter -> endCell()
                c == '\n' -> endRow()
                c != '\r' -> cell.append(c)
            }
            i++
        }
        endRow()
        return rows
    }

    private fun cleanCell(s: String) = s.replace(Regex("\\s+"), " ").trim()

    // ------------------------------------------------------------ xlsx

    private fun readXlsx(bytes: ByteArray): List<Sheet> {
        val parts = HashMap<String, ByteArray>()
        try {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
                var budget = MAX_XML
                var ignored = 0L
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val e = zip.nextEntry ?: break
                    val name = e.name.trimStart('/')
                    val wanted = name == "xl/workbook.xml" || name == "xl/_rels/workbook.xml.rels" ||
                        name == "xl/sharedStrings.xml" || (name.startsWith("xl/worksheets/") && name.endsWith(".xml"))
                    if (!wanted) {
                        while (true) {
                            val n = zip.read(buf)
                            if (n < 0) break
                            ignored += n
                            if (ignored > MAX_IGNORED) throw tooLarge()
                        }
                        continue
                    }
                    val data = readLimited(zip, budget, tooLarge().message!!)
                    budget -= data.size
                    parts[name] = data
                }
            }
        } catch (e: ZipException) {
            throw CalcException(tr("O arquivo está danificado ou não é uma planilha .xlsx.", "The file is damaged or is not an .xlsx spreadsheet.", "El archivo está dañado o no es una hoja .xlsx."))
        }
        val workbook = parts["xl/workbook.xml"] ?: throw CalcException(tr("Este arquivo não é uma planilha do Excel (.xlsx). Use .xlsx, .csv ou .txt.", "This file is not an Excel spreadsheet (.xlsx). Use .xlsx, .csv or .txt.", "Este archivo no es una hoja de Excel (.xlsx). Use .xlsx, .csv o .txt."))
        try {
            val targets = HashMap<String, String>()
            parts["xl/_rels/workbook.xml.rels"]?.let {
                parse(it, onStart = { name, a -> if (name == "Relationship") targets[a.value("Id")] = a.value("Target") })
            }
            val sheets = mutableListOf<Pair<String, String>>()
            parse(workbook, onStart = { name, a ->
                if (name == "sheet") {
                    val target = targets[a.value("id")].orEmpty()
                    sheets += a.value("name") to if (target.startsWith("/")) target.drop(1) else "xl/$target"
                }
            })
            val strings = parts["xl/sharedStrings.xml"]?.let(::sharedStrings).orEmpty()
            return sheets.mapNotNull { (name, path) -> parts[path]?.let { Sheet(name, sheetRows(it, strings)) } }
        } catch (e: SAXException) {
            // The handlers' own messages travel inside the SAX exception
            throw (e.exception as? CalcException) ?: CalcException(tr("Não consegui ler esta planilha: o conteúdo está danificado.", "This spreadsheet could not be read: its content is damaged.", "No pude leer esta hoja: el contenido está dañado."))
        }
    }

    private fun tooLarge() = CalcException(tr("A planilha é grande demais para abrir no celular.", "The spreadsheet is too large to open on the phone.", "La hoja es demasiado grande para abrirla en el teléfono."))

    private fun sharedStrings(xml: ByteArray): List<String> {
        val out = mutableListOf<String>()
        val text = StringBuilder()
        var inText = false
        var phonetic = false
        parse(
            xml,
            onStart = { name, _ ->
                when (name) {
                    "si" -> text.clear()
                    "rPh" -> phonetic = true
                    "t" -> inText = !phonetic
                }
            },
            onText = { if (inText) text.append(it) },
            onEnd = { name ->
                when (name) {
                    "si" -> out += cleanCell(text.toString())
                    "rPh" -> phonetic = false
                    "t" -> inText = false
                }
            },
        )
        return out
    }

    private fun sheetRows(xml: ByteArray, strings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        var col = 0
        var total = 0L
        var type = ""
        val text = StringBuilder()
        var inValue = false
        parse(
            xml,
            onStart = { name, a ->
                when (name) {
                    "row" -> { row = mutableListOf(); col = 0 }
                    "c" -> {
                        columnIndex(a.value("r"))?.let { col = it }
                        type = a.value("t")
                        text.clear()
                    }
                    "v", "t" -> inValue = true
                }
            },
            onText = { if (inValue) text.append(it) },
            onEnd = { name ->
                when (name) {
                    "v", "t" -> inValue = false
                    "c" -> {
                        val value = cellValue(type, text.toString(), strings)
                        total += value.length
                        if (value.length > MAX_CELL || total > MAX_TEXT) throw tooLarge()
                        if (value.isNotEmpty()) {
                            if (col >= MAX_COLUMNS) throw CalcException(tr("A planilha tem colunas demais (limite de $MAX_COLUMNS).", "The spreadsheet has too many columns (limit of $MAX_COLUMNS).", "La hoja tiene demasiadas columnas (límite de $MAX_COLUMNS)."))
                            while (row.size <= col) row += ""
                            row[col] = value
                        }
                        col++
                    }
                    "row" -> if (row.isNotEmpty()) {
                        if (rows.size >= MAX_ROWS) throw CalcException(tr("O arquivo tem linhas demais (limite de $MAX_ROWS).", "The file has too many rows (limit of $MAX_ROWS).", "El archivo tiene demasiadas filas (límite de $MAX_ROWS)."))
                        rows += row
                    }
                }
            },
        )
        return rows
    }

    private fun cellValue(type: String, raw: String, strings: List<String>): String = when (type) {
        "s" -> raw.trim().toIntOrNull()?.let { strings.getOrNull(it) }.orEmpty()
        "str", "inlineStr", "d" -> cleanCell(raw)
        "e" -> "NA"
        "b" -> raw.trim()
        else -> number(raw.trim())
    }

    /** Excel stores 12.3 as 12.300000000000001: keep the 15 digits it shows, with decimal comma. */
    private fun number(raw: String): String {
        if (raw.isEmpty()) return ""
        if (raw.length > MAX_DIGITS) return raw
        val v = raw.toBigDecimalOrNull() ?: return raw
        val r = v.round(MathContext(15)).stripTrailingZeros()
        return (if (r.signum() == 0) BigDecimal.ZERO else r).let { if (it.scale() in -20..20) it.toPlainString() else it.toString() }.replace('.', ',')
    }

    /** "C7" -> 2 */
    private fun columnIndex(ref: String): Int? {
        val letters = ref.takeWhile { it in 'A'..'Z' }
        if (letters.isEmpty() || letters.length > 3) return null
        return letters.fold(0) { acc, c -> acc * 26 + (c - 'A' + 1) } - 1
    }

    // ------------------------------------------------------------ helpers

    private fun Attributes.value(local: String): String {
        for (i in 0 until length) if (getLocalName(i) == local || getQName(i) == local) return getValue(i)
        return ""
    }

    private fun parse(
        xml: ByteArray,
        onStart: (String, Attributes) -> Unit,
        onText: (String) -> Unit = {},
        onEnd: (String) -> Unit = {},
    ) {
        // Office never writes a DTD; refusing it rules out entity expansion attacks. The bytes are searched and the parser is asked too
        if (hasDoctype(xml)) throw notAllowed()
        val handler =
            object : DefaultHandler2() {
                override fun startDTD(name: String?, publicId: String?, systemId: String?): Unit = throw SAXException(notAllowed())
                override fun startElement(uri: String?, localName: String, qName: String?, attributes: Attributes) = onStart(localName, attributes)
                override fun characters(ch: CharArray, start: Int, length: Int) = onText(String(ch, start, length))
                override fun endElement(uri: String?, localName: String, qName: String?) = onEnd(localName)
                override fun resolveEntity(publicId: String?, systemId: String?) = InputSource(ByteArrayInputStream(ByteArray(0)))
            }
        val parser = SAXParserFactory.newInstance().apply { isNamespaceAware = true }.newSAXParser()
        try {
            parser.setProperty("http://xml.org/sax/properties/lexical-handler", handler)
        } catch (e: SAXException) {
            // A parser without this property: the search in the bytes remains
        }
        parser.parse(ByteArrayInputStream(xml), handler)
    }

    private fun notAllowed() = CalcException(tr("Não consegui ler esta planilha: conteúdo não permitido.", "This spreadsheet could not be read: content not allowed.", "No pude leer esta hoja: contenido no permitido."))

    /** Looks at the whole file, in UTF-8 or UTF-16 (whose zero bytes are skipped). In data the "<" is always escaped. */
    private fun hasDoctype(xml: ByteArray): Boolean {
        val mark = "<!DOCTYPE"
        var at = 0
        for (b in xml) {
            val c = b.toInt()
            if (c == 0) continue
            at = when {
                c.toChar().uppercaseChar() == mark[at] -> at + 1
                c == '<'.code -> 1
                else -> 0
            }
            if (at == mark.length) return true
        }
        return false
    }

    /** Drops empty rows and the empty columns, and pads every row to the same width. */
    private fun trimEmpty(rows: List<List<String>>): List<List<String>> {
        val full = rows.filter { r -> r.any { it.isNotBlank() } }
        if (full.size > MAX_ROWS) throw CalcException(tr("O arquivo tem linhas demais (limite de $MAX_ROWS).", "The file has too many rows (limit of $MAX_ROWS).", "El archivo tiene demasiadas filas (límite de $MAX_ROWS)."))
        val width = full.maxOfOrNull { it.size } ?: 0
        if (width > MAX_COLUMNS) throw CalcException(tr("O arquivo tem colunas demais (limite de $MAX_COLUMNS).", "The file has too many columns (limit of $MAX_COLUMNS).", "El archivo tiene demasiadas columnas (límite de $MAX_COLUMNS)."))
        val used = (0 until width).filter { c -> full.any { it.getOrNull(c)?.isNotBlank() == true } }
        return full.map { r -> used.map { r.getOrNull(it).orEmpty() } }
    }

    private fun ByteArray.startsWith(vararg prefix: Int) =
        size >= prefix.size && prefix.indices.all { (this[it].toInt() and 0xFF) == prefix[it] }

    private fun readLimited(input: InputStream, limit: Int, message: String): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            if (out.size() + n > limit) throw CalcException(message)
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }
}
