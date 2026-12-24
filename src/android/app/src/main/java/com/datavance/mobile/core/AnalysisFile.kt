package com.datavance.mobile.core

import org.json.JSONException
import org.json.JSONObject

/** What is needed to show an analysis again: the kind, the options and the data exactly as typed. */
sealed interface Analysis {
    val input: String

    data class Anova(override val input: String, val design: Design, val test: MeanTest, val alpha: Double) : Analysis
    data class Descriptive(override val input: String, val variable: String) : Analysis
    data class Regression(override val input: String, val degree: Int) : Analysis
}

/** An analysis that was calculated, with the report that belongs to it. */
data class SavedAnalysis(val analysis: Analysis, val report: String)

/**
 * File stored in Google Drive: a plain text report anyone can read, followed by one JSON line
 * with the data and options, which the app uses to reopen the analysis.
 */
object AnalysisFile {
    private const val MARKER = "=== DADOS PARA REABRIR NO DATAVANCE (não edite) ==="
    /** 2 added DQL and factorials: older apps then ask for an update instead of calling the file damaged. */
    private const val VERSION = 2

    private fun versionOf(a: Analysis) = if (a is Analysis.Anova && a.design != Design.DIC && a.design != Design.DBC) 2 else 1

    fun encode(title: String, saved: SavedAnalysis): String {
        val o = JSONObject().put("app", "DataVance").put("version", versionOf(saved.analysis)).put("input", saved.analysis.input)
        when (val a = saved.analysis) {
            is Analysis.Anova -> o.put("kind", "anova").put("design", a.design.code).put("test", a.test.name).put("alpha", a.alpha)
            is Analysis.Descriptive -> o.put("kind", "descriptive").put("variable", a.variable)
            is Analysis.Regression -> o.put("kind", "regression").put("degree", a.degree)
        }
        return "DataVance – $title\n\n${saved.report.trimEnd()}\n\n$MARKER\n$o\n"
    }

    fun decode(text: String): Analysis {
        val clean = text.replace("\r\n", "\n")
        val at = clean.lastIndexOf("\n$MARKER\n")
        if (at < 0) throw CalcException("Este arquivo não tem os dados para reabrir a análise.")
        try {
            val o = JSONObject(clean.substring(at + MARKER.length + 2).trim())
            if (o.getInt("version") > VERSION) throw CalcException("Análise salva por uma versão mais nova do DataVance. Atualize o app.")
            val input = o.getString("input")
            return when (o.getString("kind")) {
                "anova" -> Analysis.Anova(
                    input,
                    Design.entries.first { it.code == o.getString("design") },
                    MeanTest.valueOf(o.getString("test")),
                    o.getDouble("alpha"),
                )
                "descriptive" -> Analysis.Descriptive(input, o.getString("variable"))
                "regression" -> Analysis.Regression(input, o.getInt("degree").also { require(it in 1..4) })
                else -> throw CalcException("Tipo de análise desconhecido.")
            }
        } catch (e: JSONException) {
            throw CalcException("Os dados da análise estão danificados.")
        } catch (e: IllegalArgumentException) {
            throw CalcException("Os dados da análise estão danificados.")
        } catch (e: NoSuchElementException) {
            throw CalcException("Os dados da análise estão danificados.")
        }
    }
}
