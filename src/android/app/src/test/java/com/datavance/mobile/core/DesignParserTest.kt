package com.datavance.mobile.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DesignParserTest {
    private fun fails(part: String, block: () -> Unit) {
        try {
            block()
        } catch (e: CalcException) {
            assertTrue("${e.message} / $part", e.message!!.contains(part))
            return
        }
        throw AssertionError("aceitou: $part")
    }

    @Test
    fun treatmentsWithHeader() {
        val t = DataParser.parseTreatments("Dose\tR1\tR2\tR3\n0\t10\t11\t12\n50\t13\t\t15")
        assertEquals(listOf("0", "50"), t.labels)
        assertEquals(listOf(10.0, 11.0, 12.0), t.rows[0])
        assertTrue(t.rows[1][1].isNaN())
        // Blocks named by number, and no name column at all
        assertEquals(listOf("A", "B"), DataParser.parseTreatments("Trat 1 2\nA 5 6\nB 7 8").labels)
        assertEquals(listOf(listOf(5.0, 6.0), listOf(7.0, 8.0)), DataParser.parseTreatments("R1 R2\n5 6\n7 8").rows)
    }

    @Test
    fun treatmentsInLongLayout() {
        val text = "Tratamento;Bloco;Produção\nA;1;10\nA;2;11\nB;2;21\nB;1;20\nC;1;30"
        val dbc = DataParser.parseTreatments(text, blocks = true)
        assertEquals(listOf("A", "B", "C"), dbc.labels)
        assertEquals(listOf(20.0, 21.0), dbc.rows[1])
        assertTrue(dbc.rows[2][1].isNaN())
        val dic = DataParser.parseTreatments("Trat;Valor\nA;1\nA;2\nB;3")
        assertEquals(listOf(listOf(1.0, 2.0), listOf(3.0)), dic.rows)
        fails("Bloco") { DataParser.parseTreatments("Trat;Valor\nA;1\nA;2\nB;3", blocks = true) }
        fails("mais de uma vez") { DataParser.parseTreatments("Trat;Bloco;Y\nA;1;1\nA;1;2", blocks = true) }
        fails("coluna de resposta") { DataParser.parseTreatments("Trat;Bloco;Altura;Massa\nA;1;1;2\nB;1;2;3") }
    }

    @Test
    fun factorialWideWithNumericLevelsAndMergedCells() {
        val f = DataParser.parseFactorial("Adubo\tDose\tR1\tR2\nUreia\t0\t20\t22\n\t50\t25\t24\nNPK\t0\t30\t-\n\t50\t28\t27", blocks = true)
        assertEquals("Adubo" to "Dose", f.factorA to f.factorB)
        assertEquals(listOf("Ureia", "NPK"), f.levelsA)
        assertEquals(listOf("0", "50"), f.levelsB)
        assertEquals(listOf(25.0, 24.0), f.cells[1])
        assertTrue(f.cells[2][1].isNaN())
    }

    @Test
    fun factorialWithoutHeaderAndLong() {
        val wide = DataParser.parseFactorial("a1 b1 1 2\na1 b2 3 4\na2 b1 5 6\na2 b2 7 8 9", blocks = false)
        assertEquals("Fator A", wide.factorA)
        assertEquals(listOf(7.0, 8.0, 9.0), wide.cells[3])
        val rows = listOf("a1;b1;1;1", "a1;b1;2;2", "a1;b2;1;3", "a1;b2;2;4", "a2;b1;2;6", "a2;b1;1;5", "a2;b2;1;7", "a2;b2;2;8")
        val long = DataParser.parseFactorial("A;B;Bloco;Y\n" + rows.joinToString("\n"), blocks = true)
        assertEquals(listOf(listOf(1.0, 2.0), listOf(3.0, 4.0), listOf(5.0, 6.0), listOf(7.0, 8.0)), long.cells)
        fails("Falta a combinação a2 × b2") { DataParser.parseFactorial("a1 b1 1 2\na1 b2 3 4\na2 b1 5 6", blocks = false) }
        fails("mais de uma linha") { DataParser.parseFactorial(rows.joinToString("\n"), blocks = true) }
    }

    @Test
    fun latinSquareAsMapAndAsColumns() {
        val map = DataParser.parseLatin("A:12 B:15,5 C:18\nB:14 C:- A:13\nC=16 A=13 B=19")
        assertEquals(listOf("A", "B", "C"), map.treatments)
        assertEquals(listOf(listOf(0, 1, 2), listOf(1, 2, 0), listOf(2, 0, 1)), map.layout)
        assertEquals(15.5, map.values[0][1], 0.0)
        assertTrue(map.values[1][1].isNaN())
        val lines = (0 until 3).flatMap { r -> (0 until 3).map { c -> "${"ABC"[(r + c) % 3]};${c + 1};${r + 1};${map.values[r][c]}" } }
        val cols = DataParser.parseLatin("Trat;Coluna;Linha;Produção\n" + lines.joinToString("\n"))
        assertEquals(map, cols)
        fails("tratamento:valor") { DataParser.parseLatin("1 2 3\n4 5 6\n7 8 9") }
        fails("iguais em número") { DataParser.parseLatin("A:1 B:2 C:3\nB:1 C:2 A:3") }
    }

    @Test
    fun examplesCanBeReadBack() {
        val dql = Demo("", "", "", Design.DQL, listOf(listOf(1.0, 2.0, 3.0), listOf(4.0, 5.5, 6.0), listOf(7.0, 8.0, 9.0)))
        val q = DataParser.parseLatin(DataParser.format(dql))
        assertEquals(dql.data, q.values)
        assertEquals(listOf(1, 2, 0), q.layout[1])
        val fat = Demo("", "", "", Design.FAT_DIC, listOf(listOf(1.0, 2.0), listOf(3.0, 4.0), listOf(5.0, 6.0), listOf(7.0, 8.0)), levelsB = 2)
        val f = DataParser.parseFactorial(DataParser.format(fat), blocks = false)
        assertEquals(fat.data, f.cells)
        assertEquals(listOf("B1", "B2"), f.levelsB)
    }

    @Test
    fun factorialResultFromTheCore() {
        val f = DataParser.Factorial("Adubo", "Dose", listOf("a1", "a2"), listOf("0", "50"), emptyList())
        val mean = { l: String, m: Int -> """{"id":1,"label":"$l","mean":$m,"n":2,"sd":0,"se":0.5,"group":"a"}""" }
        val r = Results.parseAnova(
            """{"ok":true,"design":"D","grandMean":2,"cv":1,"msError":1,"dfError":4,"missing":0,
               "table":[{"source":"Residuo","df":4,"ss":4,"ms":1,"hasF":false}],"interactionSignificant":true,
               "comparisons":[{"factor":"Adubo","within":"","dms":1.5,"means":[${mean("a1", 3)}]},{"factor":"Dose","within":"a1","dms":0,"means":[]}],
               "meanTest":{"name":"Teste de Tukey","alpha":0.05,"dms":1.5},
               "means":[${mean("w", 1)},${mean("x", 2)},${mean("y", 3)},${mean("z", 4)}],"report":"r"}""",
            f,
        )
        assertEquals("Resíduo", r.table[0].source)
        assertEquals(listOf(listOf(1.0, 2.0), listOf(3.0, 4.0)), r.factorial!!.cellMeans)
        assertEquals(listOf(null, "a1"), r.factorial.comparisons.map { it.within })
        assertEquals(null, r.factorial.comparisons[1].dms)
    }

    @Test
    fun regressionTextsInPortuguese() {
        assertEquals("Regressão quadrática (2º grau)", regressionTitle(2))
        assertEquals("Y = 17,95 + 0,369·X - 0,0021·X²", displayEquation("Y = 17.95 + 0.369*X - 0.0021*X^2"))
    }
}
