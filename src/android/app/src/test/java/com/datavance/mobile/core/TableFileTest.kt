package com.datavance.mobile.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class TableFileTest {
    private fun read(bytes: ByteArray) = TableFile.read(ByteArrayInputStream(bytes))
    private fun read(text: String) = read(text.toByteArray()).single()

    private fun zip(vararg parts: Pair<String, String>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z -> parts.forEach { (n, s) -> z.putNextEntry(ZipEntry(n)); z.write(s.toByteArray()); z.closeEntry() } }
        return out.toByteArray()
    }

    private fun workbook(sheet1: String, strings: String = "") = zip(
        "xl/workbook.xml" to """<?xml version="1.0"?><workbook xmlns="m" xmlns:r="rel"><sheets>
            <sheet name="Milho" sheetId="1" r:id="rId7"/><sheet name="Vazia" sheetId="2" r:id="rId8"/></sheets></workbook>""",
        "xl/_rels/workbook.xml.rels" to """<Relationships xmlns="p"><Relationship Id="rId7" Target="worksheets/sheet1.xml"/>
            <Relationship Id="rId8" Target="/xl/worksheets/sheet2.xml"/></Relationships>""",
        "xl/sharedStrings.xml" to """<sst xmlns="m">$strings</sst>""",
        "xl/worksheets/sheet1.xml" to """<worksheet xmlns="m"><sheetData>$sheet1</sheetData></worksheet>""",
        "xl/worksheets/sheet2.xml" to """<worksheet xmlns="m"><sheetData/></worksheet>""",
    )

    @Test
    fun xlsxCellsStringsFormulasAndGaps() {
        val s = read(
            workbook(
                """<row r="1"><c r="B1" t="s"><v>0</v></c><c r="C1" t="s"><v>1</v></c><c r="E1" t="inlineStr"><is><t>R2</t></is></c></row>
                   <row r="3"><c r="B3" t="str"><f>A1</f><v>Dose 1</v></c><c r="C3"><v>12.300000000000001</v></c><c r="E3"><f>1+1</f><v>2</v></c></row>
                   <row r="4"><c r="B4"><v>50</v></c><c r="C4" t="e"><v>#DIV/0!</v></c><c r="E4"><v>1E-3</v></c></row>""",
                "<si><t>Trata</t><r><t>mento</t></r><rPh><t>x</t></rPh></si><si><t>R1 &amp; a</t></si>",
            ),
        ).single()
        assertEquals("Milho", s.name)
        assertEquals(listOf(listOf("Tratamento", "R1 & a", "R2"), listOf("Dose 1", "12,3", "2"), listOf("50", "NA", "0,001")), s.rows)
        assertTrue(s.hasHeader)
        assertFalse(s.isNumeric(0))
        assertTrue(s.isNumeric(1))
        assertEquals("R2", s.columnName(2))
    }

    @Test
    fun csvVariants() {
        assertEquals(listOf(listOf("Trat", "R1"), listOf("Dose 1", "12,5")), read("\uFEFFTrat;R1\r\nDose 1;12,5\r\n").rows)
        assertEquals(listOf(listOf("Trat", "R1"), listOf("Dose 1", "12.5")), read("Trat,R1\nDose 1,12.5\n").rows)
        assertEquals(listOf(listOf("a;b", "di\"to"), listOf("1", "2")), read("\"a;b\";\"di\"\"to\"\n1;2").rows)
        assertEquals(listOf(listOf("12,5"), listOf("13,1")), read("12,5\n13,1").rows)
        assertEquals(listOf(listOf("T1", "12,5", "13,1"), listOf("T2", "14", "15")), read("T1 12,5 13,1\nT2 14 15").rows)
        assertEquals("Adubação", read("Adubação;x\n1;2".toByteArray(charset("windows-1252"))).single().rows[0][0])
    }

    @Test
    fun columnsChosenForEachScreen() {
        val s = read("Bloco;Dose;Produção\n1;0;20\n1;50;NA\n1;100;31,5")
        assertEquals("Dose\tProdução\n0\t20\n100\t31,5", s.pairsText(1, 2))
        assertEquals("20\nNA\n31,5", s.toText(listOf(2), withHeader = false))
        assertEquals(listOf(20.0, 31.5), DataParser.parseValues(s.toText(listOf(2), withHeader = false)))
        assertEquals("Dose\tProdução\n0\t20\n50\tNA\n100\t31,5", s.toText(listOf(1, 2)))
    }

    private fun refused(sheet: ByteArray): String {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z ->
            fun put(n: String, b: ByteArray) { z.putNextEntry(ZipEntry(n)); z.write(b); z.closeEntry() }
            put("xl/workbook.xml", """<workbook xmlns:r="rel"><sheets><sheet name="S" r:id="r1"/></sheets></workbook>""".toByteArray())
            put("xl/_rels/workbook.xml.rels", """<Relationships><Relationship Id="r1" Target="worksheets/s.xml"/></Relationships>""".toByteArray())
            put("xl/worksheets/s.xml", sheet)
        }
        return try { "accepted: " + read(out.toByteArray()).toString().take(200) } catch (e: CalcException) { e.message!! }
    }

    @Test
    fun hostileSpreadsheetsAreRefused() {
        val dtd = "<!DOCTYPE x [<!ENTITY a \"ENT\">]>"
        val body = """<worksheet><sheetData><row><c t="str"><v>&a;</v></c></row></sheetData></worksheet>"""
        assertTrue(refused(("<!--" + "x".repeat(3000) + "-->" + dtd + body).toByteArray()).contains("permitido"))
        assertTrue(refused(("\uFEFF" + dtd + body).toByteArray(Charsets.UTF_16LE)).contains("permitido"))
        assertTrue(refused(("\uFEFF" + dtd + body).toByteArray(Charsets.UTF_16BE)).contains("permitido"))
        assertTrue(refused(("<" + dtd + body).toByteArray()).contains("permitido"))
        fun number(digits: Int) = """<worksheet><sheetData><row><c><v>${"9".repeat(digits)}</v></c></row></sheetData></worksheet>""".toByteArray()
        val start = System.nanoTime()
        assertTrue(refused(number(2_000_000)).contains("grande demais"))
        assertTrue(refused(number(30_000)).startsWith("accepted"))
        assertTrue("too slow", System.nanoTime() - start < 5_000_000_000)
        // The same long text in many cells
        val long = "x".repeat(30_000)
        val cells = "<row>" + "<c t=\"s\"><v>0</v></c>".repeat(100) + "</row>"
        try {
            read(workbook(cells.repeat(10), "<si><t>$long</t></si>"))
            throw AssertionError("accepted")
        } catch (e: CalcException) {
            assertTrue(e.message!!.contains("grande demais"))
        }
    }

    @Test
    fun unsupportedFilesExplainWhy() {
        val xls = byteArrayOf(0xD0.toByte(), 0xCF.toByte(), 0x11, 0xE0.toByte(), 0, 0)
        val dtd = zip("xl/workbook.xml" to "<!DOCTYPE x [<!ENTITY a \"b\">]><workbook/>")
        val cases = listOf(xls to ".xls", ByteArray(0) to "vazio", byteArrayOf(1, 0, 2) to "Tipo", zip("word/document.xml" to "<a/>") to ".xlsx",
            dtd to "permitido", "  \n ".toByteArray() to "Não encontrei", workbook("<row><c>") to "danificado")
        cases.forEach { (bytes, part) ->
            try {
                read(bytes)
                throw AssertionError("aceitou: $part")
            } catch (e: CalcException) {
                assertTrue("${e.message} / $part", e.message!!.contains(part))
            }
        }
    }
}
