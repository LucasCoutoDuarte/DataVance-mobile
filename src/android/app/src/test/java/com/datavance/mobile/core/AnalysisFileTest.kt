package com.datavance.mobile.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalysisFileTest {
    private fun roundTrip(a: Analysis) = AnalysisFile.decode(AnalysisFile.encode("Título", SavedAnalysis(a, "FV  GL\nResíduo 16")))
    private fun old(json: String) = AnalysisFile.decode("DataVance – x\n\nr\n\n=== DADOS PARA REABRIR NO DATAVANCE (não edite) ===\n$json\n")

    @Test
    fun everySectionSurvivesTheRoundTrip() {
        Section.entries.forEach {
            val a = Analysis(it, "Controle\t12,5\t-\n\"Dose\" 1\t14\t15", mapOf("design" to "11", "contrasts" to "T1 vs T2\n-1 0 1"))
            assertEquals(a, roundTrip(a))
        }
    }

    @Test
    fun filesOfTheFirstVersionsStillOpen() {
        assertEquals(
            Analysis(Section.Anova, "T1\t1\t2", mapOf("design" to "4", "test" to "1", "alpha" to "0.01")),
            old("""{"app":"DataVance","version":2,"input":"T1\t1\t2","kind":"anova","design":"FATDBC","test":"ScottKnott","alpha":0.01}"""),
        )
        assertEquals(Analysis(Section.Descriptive, "1,5 2", mapOf("name" to "Massa")), old("""{"version":1,"input":"1,5 2","kind":"descriptive","variable":"Massa"}"""))
        assertEquals(Analysis(Section.Regression, "0 1", mapOf("model" to "1")), old("""{"version":1,"input":"0 1","kind":"regression","degree":2}"""))
    }

    @Test
    fun reportIsReadableAndWindowsLineEndingsAreAccepted() {
        val a = Analysis(Section.Regression, "0 20\n50 31")
        val text = AnalysisFile.encode("Milho", SavedAnalysis(a, "Resíduo 16"))
        assertTrue(text.startsWith("DataVance – Milho\n\nResíduo 16\n"))
        assertEquals(a, AnalysisFile.decode(text.replace("\n", "\r\n")))
    }

    @Test
    fun foreignOrDamagedFilesAreRejected() {
        val good = AnalysisFile.encode("x", SavedAnalysis(Analysis(Section.Regression, "0 1"), "r"))
        val tries = listOf<() -> Any>(
            { AnalysisFile.decode("qualquer texto") }, { AnalysisFile.decode(good.dropLast(10)) }, { AnalysisFile.decode(good.replace("regression", "outra")) },
            { AnalysisFile.decode(good.replace("\"version\":3", "\"version\":4")) }, { old("""{"version":1,"input":"0 1","kind":"regression","degree":9}""") },
        )
        tries.forEachIndexed { i, t ->
            try {
                val opened = t()
                throw AssertionError("aceitou $i: $opened")
            } catch (e: CalcException) {
                // expected
            }
        }
    }
}
