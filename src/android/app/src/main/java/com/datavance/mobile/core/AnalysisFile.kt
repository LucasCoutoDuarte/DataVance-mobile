package com.datavance.mobile.core

import org.json.JSONException
import org.json.JSONObject

/** What is needed to show an analysis again: the section, its options and the data exactly as typed. */
data class Analysis(val section: Section, val input: String, val options: Map<String, String> = emptyMap())

/** An analysis that was calculated, with the report that belongs to it. */
data class SavedAnalysis(val analysis: Analysis, val report: String)

/**
 * File stored in Google Drive: a plain text report anyone can read, followed by one JSON line
 * with the data and options, which the app uses to reopen the analysis.
 */
object AnalysisFile {
    // The same marker in every language, so that a file opens whatever the language of the app
    private const val MARKER = "=== DADOS PARA REABRIR NO DATAVANCE (não edite) ==="

    /** 3: every section saved the same way. 1 and 2 (apps up to 0.3) are still read. */
    private const val VERSION = 3

    fun encode(title: String, saved: SavedAnalysis): String {
        val a = saved.analysis
        val o = JSONObject().put("app", "DataVance").put("version", VERSION).put("kind", a.section.kind).put("input", a.input).put("options", JSONObject(a.options))
        return "DataVance – $title\n\n${saved.report.trimEnd()}\n\n$MARKER\n$o\n"
    }

    fun decode(text: String): Analysis {
        val clean = text.replace("\r\n", "\n")
        val at = clean.lastIndexOf("\n$MARKER\n")
        if (at < 0) throw CalcException(
            tr("Este arquivo não tem os dados para reabrir a análise.", "This file does not hold the data to reopen the analysis.", "Este archivo no tiene los datos para reabrir el análisis."),
        )
        try {
            val o = JSONObject(clean.substring(at + MARKER.length + 2).trim())
            val version = o.getInt("version")
            if (version > VERSION) throw CalcException(
                tr("Análise salva por uma versão mais nova do DataVance. Atualize o app.", "Analysis saved by a newer version of DataVance. Update the app.", "Análisis guardado por una versión más nueva de DataVance. Actualice la app."),
            )
            return if (version < 3) old(o) else {
                val options = o.getJSONObject("options")
                Analysis(Section.entries.first { it.kind == o.getString("kind") }, o.getString("input"), options.keys().asSequence().associateWith { options.getString(it) })
            }
        } catch (e: JSONException) {
            throw damaged()
        } catch (e: IllegalArgumentException) {
            throw damaged()
        } catch (e: NoSuchElementException) {
            throw damaged()
        }
    }

    private val oldDesigns = listOf("DIC", "DBC", "DQL", "FATDIC", "FATDBC")
    private val oldTests = listOf("Tukey", "ScottKnott", "Duncan", "Dunnett", "SNK", "StudentT", "Bonferroni", "Scheffe", "GamesHowell", "WallerDuncan")

    private fun old(o: JSONObject): Analysis {
        val input = o.getString("input")
        fun List<String>.position(key: String) = indexOf(o.getString(key)).also { require(it >= 0) }.toString()
        return when (o.getString("kind")) {
            "anova" -> Analysis(
                Section.Anova, input,
                mapOf("design" to oldDesigns.position("design"), "test" to oldTests.position("test"), "alpha" to if (o.getDouble("alpha") < 0.03) "0.01" else "0.05"),
            )
            "descriptive" -> Analysis(Section.Descriptive, input, mapOf("name" to o.getString("variable")))
            "regression" -> Analysis(Section.Regression, input, mapOf("model" to "${o.getInt("degree").also { require(it in 1..4) } - 1}"))
            else -> throw NoSuchElementException()
        }
    }

    private fun damaged() = CalcException(tr("Os dados da análise estão danificados.", "The data of the analysis are damaged.", "Los datos del análisis están dañados."))
}
