package com.datavance.mobile.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DataParserTest {

    @Test
    fun treatmentsFromExcelPasteWithDecimalComma() {
        val t = DataParser.parseTreatments("Controle\t12,5\t13,1\t11,8\nDose 1\t14\t15,2\t-\n")
        assertEquals(listOf("Controle", "Dose 1"), t.labels)
        assertEquals(listOf(12.5, 13.1, 11.8), t.rows[0])
        assertEquals(14.0, t.rows[1][0], 0.0)
        assertTrue(t.rows[1][2].isNaN())
    }

    @Test
    fun treatmentsWithoutNamesGetDefaultLabels() {
        val t = DataParser.parseTreatments("35 19 31\n40 35 46")
        assertEquals(listOf("T1", "T2"), t.labels)
        assertEquals(listOf(40.0, 35.0, 46.0), t.rows[1])
    }

    @Test
    fun commaSeparatedValuesWhenNoOtherSeparator() {
        assertEquals(listOf(1.0, 2.0, 3.0), DataParser.parseValues("1,2,3"))
        assertEquals(listOf(12.5), DataParser.parseValues("12,5"))
    }

    @Test
    fun thousandsSeparatorPtBr() {
        assertEquals(1234.56, DataParser.toNumber("1.234,56")!!, 1e-9)
    }

    @Test
    fun pairsSkipHeader() {
        val (x, y) = DataParser.parsePairs("Dose;Produção\n0;20\n50;31,5")
        assertEquals(listOf(0.0, 50.0), x)
        assertEquals(listOf(20.0, 31.5), y)
    }

    @Test(expected = CalcException::class)
    fun invalidCellIsReported() {
        DataParser.parseTreatments("T1 10 abc 12")
    }
}
