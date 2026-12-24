package com.datavance.mobile.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalysisFileTest {
    private fun roundTrip(a: Analysis) = AnalysisFile.decode(AnalysisFile.encode("Título", SavedAnalysis(a, "FV  GL\nResíduo 16")))

    @Test
    fun everyKindSurvivesTheRoundTrip() {
        listOf(
            Analysis.Anova("Controle\t12,5\t-\n\"Dose\" 1\t14\t15", Design.DBC, MeanTest.ScottKnott, 0.01),
            Analysis.Anova("A:1 B:2 C:3", Design.DQL, MeanTest.Tukey, 0.05),
            Analysis.Anova("Adubo\tDose\tR1\na\t0\t1", Design.FAT_DBC, MeanTest.SNK, 0.05),
            Analysis.Descriptive("1,5 2,5\n3", "Produção"),
            Analysis.Regression("0 20\n50 31", 2),
        ).forEach { assertEquals(it, roundTrip(it)) }
    }

    @Test
    fun reportIsReadableAndWindowsLineEndingsAreAccepted() {
        val a = Analysis.Regression("0 20\n50 31", 1)
        val text = AnalysisFile.encode("Milho", SavedAnalysis(a, "Resíduo 16"))
        assertTrue(text.startsWith("DataVance – Milho\n\nResíduo 16\n"))
        assertEquals(a, AnalysisFile.decode(text.replace("\n", "\r\n")))
    }

    @Test
    fun foreignOrDamagedFilesAreRejected() {
        val good = AnalysisFile.encode("x", SavedAnalysis(Analysis.Regression("0 1", 2), "r"))
        listOf("qualquer texto", good.dropLast(10), good.replace("regression", "outra"), good.replace("\"degree\":2", "\"degree\":9")).forEach {
            try {
                AnalysisFile.decode(it)
                throw AssertionError("aceitou: $it")
            } catch (e: CalcException) {
                // expected
            }
        }
    }
}
