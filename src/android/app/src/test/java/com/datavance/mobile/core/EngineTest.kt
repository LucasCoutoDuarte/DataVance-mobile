package com.datavance.mobile.core

import com.datavance.mobile.ai.AiException
import com.datavance.mobile.ai.Server
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineTest {
    @After
    fun portuguese() {
        Lang.index = 0
    }

    private fun input(s: Section, text: String, vararg o: Pair<String, String>) = EngineInput.of(Analysis(s, text, mapOf(*o)))

    @Test
    fun treatmentsByRowBecomeTheLongTable() {
        val (text, o) = input(Section.Anova, "Controle 12,5 -\nT2 14 15", "design" to "1")
        assertEquals("Bloco\tTrat\tValor\n1\tControle\t12.5\n2\tControle\tNA\n1\tT2\t14.0\n2\tT2\t15.0\n", text)
        assertEquals("Blk,Trt,-", o["roles"])
    }

    @Test
    fun oneTreatmentPerColumnIsAcceptedToo() {
        val (text, _) = input(Section.Anova, "Controle Novo\n1 5\n2 6", "design" to "0")
        assertEquals("Rep\tTrat\tValor\n1\tControle\t1.0\n2\tControle\t2.0\n1\tNovo\t5.0\n2\tNovo\t6.0\n", text)
    }

    @Test
    fun namesOfFactorsAndResponseAreKept() {
        val (text, o) = input(Section.Anova, "# exemplo\nAdubo\tDose\tBloco\tMassa\na\t0\t1\t5\na\t9\t1\t6\nb\t0\t1\t7\nb\t9\t1\t8", "design" to "4")
        assertTrue(text, text.startsWith("Bloco\tAdubo\tDose\tMassa\n1\ta\t0\t5.0\n"))
        assertEquals("Blk,A,B,-", o["roles"])
    }

    @Test
    fun fieldBookWithEmptyValuesIsRead() {
        val (text, _) = input(Section.Anova, "# Caderno\nTrat\tBloco\tValor\nT1\t1\t\nT2\t1\t3\nT1\t2\t4\nT2\t2\t", "design" to "1")
        assertTrue(text, text.contains("1\tT1\tNA\n") && text.contains("2\tT1\t4.0\n"))
    }

    @Test
    fun otherDesignsGoAsTyped() {
        val table = "Parcela\tSubparcela\tBloco\tValor\nA1\tB1\t1\t5"
        assertEquals(table, input(Section.Anova, table, "design" to "5").first)
    }

    @Test
    fun loneNumbersAreOneVariable() {
        assertEquals("Massa\n1.5\n2.5\n3.0\n", input(Section.Descriptive, "1,5 2,5\n3", "name" to "Massa").first)
        assertEquals("A B\n1 2", input(Section.Descriptive, "A B\n1 2").first)
    }

    @Test
    fun resultIsParsed() {
        val o = Engine.parseOutcome(
            """{"ok":true,"title":"t","blocks":[{"type":"bars","title":"b","y":"","items":[{"label":"T1","mean":2.5,"se":null,"group":"a"}]},{"type":"new","title":"x"}],"report":"r","data":"","design":-1}""",
        )
        assertEquals(1, o.blocks.size)
        val bar = (o.blocks[0] as BarsBlock).items[0]
        assertEquals("a", bar.group)
        assertTrue(bar.se.isNaN())
    }

    @Test
    fun everyLanguageHasTheSameChoices() {
        val counts = (0..2).map { l ->
            Lang.index = l
            Section.entries.map { s -> s.choices(emptyMap()).map { it.values.size } to s.title.isNotBlank() }
        }
        assertEquals(counts[0], counts[1])
        assertEquals(counts[0], counts[2])
        assertEquals(16, Designs.names().size)
    }

    @Test
    fun plainHttpIsOnlyForTheLocalNetwork() {
        listOf("http://192.168.0.10:1234/v1/", "http://localhost:1234/v1", "http://172.20.1.1/v1").forEach { assertTrue(it, Server.of(it).local) }
        assertFalse(Server.of("https://api.openai.com/v1").local)
        listOf("http://api.openai.com/v1", "http://192.168.0.10.evil.com/v1", "http://172.32.0.1/v1", "ftp://x", "https://", "https://a@b.com/v1").forEach {
            try {
                Server.of(it)
                throw AssertionError("aceitou: $it")
            } catch (e: AiException) {
                // expected
            }
        }
    }
}
