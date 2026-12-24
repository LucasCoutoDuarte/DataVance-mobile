package com.datavance.mobile.core

import org.json.JSONArray
import org.json.JSONObject

enum class Design(val code: String, val label: String, val fieldLabel: String, val help: String, val placeholder: String) {
    DIC(
        "DIC", "DIC – Inteiramente casualizado", "Tratamentos × repetições",
        "Um tratamento por linha, com o nome na primeira coluna (opcional) e as repetições nas seguintes.",
        "T1  35  19  31  15  30\nT2  40  35  46  41  33\nT3  39  27  20  29  45",
    ),
    DBC(
        "DBC", "DBC – Blocos ao acaso", "Tratamentos × blocos",
        "Um tratamento por linha e um bloco por coluna. Use \"-\" para parcela perdida.",
        "T1  9,2  13,4  11,0\nT2  21,1  27,0  26,4\nT3  22,6  29,9  24,2",
    ),
    DQL(
        "DQL", "DQL – Quadrado latino", "Croqui: linhas × colunas",
        "O croqui do campo, com cada parcela escrita como tratamento:valor. Ou quatro colunas: Linha, Coluna, Tratamento e Valor. " +
            "Use \"-\" para parcela perdida (A:-).",
        "A:12  B:15  C:18\nB:14  C:16  A:13\nC:16  A:13  B:19",
    ),
    FAT_DIC(
        "FATDIC", "Fatorial em DIC", "Fator A, fator B e repetições",
        "Uma combinação por linha: nível de A, nível de B e as repetições. A primeira linha pode trazer os nomes dos fatores.",
        "Adubo  Dose  R1  R2  R3\nA1  0  20  22  21\nA1  50  25  24  26\nA2  0  30  31  29\nA2  50  28  27  26",
    ),
    FAT_DBC(
        "FATDBC", "Fatorial em DBC", "Fator A, fator B e blocos",
        "Uma combinação por linha: nível de A, nível de B e um bloco por coluna. A primeira linha pode trazer os nomes dos fatores. " +
            "Use \"-\" para parcela perdida.",
        "Adubo  Dose  B1  B2  B3\nA1  0  20  22  21\nA1  50  25  24  26\nA2  0  30  31  29\nA2  50  28  27  26",
    );

    val factorial: Boolean get() = this == FAT_DIC || this == FAT_DBC

    /** Dunnett needs a control to be chosen; Games-Howell uses the variance of each treatment, only valid in the DIC. */
    val tests: List<MeanTest> get() = MeanTest.entries.filter { it != MeanTest.Dunnett && (this == DIC || it != MeanTest.GamesHowell) }
}

/** Same order as the codes in dv_facade.h. */
enum class MeanTest(val label: String) {
    Tukey("Tukey"),
    Duncan("Duncan"),
    ScottKnott("Scott-Knott"),
    Dunnett("Dunnett"),
    SNK("SNK"),
    StudentT("t (DMS)"),
    Bonferroni("Bonferroni"),
    Scheffe("Scheffé"),
    GamesHowell("Games-Howell"),
    WallerDuncan("Waller-Duncan"),
}

class CalcException(message: String) : Exception(message)

data class AnovaRow(
    val source: String, val df: Int, val ss: Double, val ms: Double,
    val f: Double?, val p: Double?, val sig: String?,
)

data class MeanRow(
    val label: String, val mean: Double, val n: Int, val sd: Double, val se: Double, val group: String,
)

data class Normality(val test: String, val statName: String, val statistic: Double, val p: Double, val conclusion: String)

data class Levene(val f: Double, val df1: Int, val df2: Int, val p: Double)

data class AnovaOutcome(
    val design: String,
    val grandMean: Double,
    val cv: Double,
    val msError: Double,
    val dfError: Int,
    val missing: Int,
    val table: List<AnovaRow>,
    val testName: String,
    val alpha: Double,
    val dms: Double?,
    val means: List<MeanRow>,
    val residualNormality: Normality?,
    val levene: Levene?,
    val report: String,
    val factorial: FactorialOutcome? = null,
)

/** Means of one factor; [within] is the level of the other factor when the interaction was split. */
data class Comparison(val factor: String, val within: String?, val dms: Double?, val means: List<MeanRow>)

data class FactorialOutcome(
    val factorA: String, val factorB: String,
    val levelsA: List<String>, val levelsB: List<String>,
    /** Mean of each combination, [levelsA] x [levelsB]. */
    val cellMeans: List<List<Double>>,
    val interactionSignificant: Boolean,
    val comparisons: List<Comparison>,
)

data class DescriptiveOutcome(
    val n: Int, val mean: Double, val median: Double, val mode: Double?,
    val min: Double, val max: Double, val q1: Double, val q3: Double,
    val variance: Double, val sd: Double, val se: Double, val cv: Double,
    val skewness: Double, val kurtosis: Double,
    val shapiro: Normality?, val ks: Normality?,
    val report: String,
)

data class Coefficient(val name: String, val estimate: Double, val se: Double, val t: Double, val p: Double, val sig: String)

data class RegressionOutcome(
    val degree: Int, val model: String, val equation: String,
    val r2: Double, val r2adj: Double, val f: Double, val p: Double, val sig: String,
    val pearsonR: Double, val pearsonP: Double,
    val coefficients: List<Coefficient>,
    val criticalX: Double?, val criticalY: Double?, val criticalType: String?,
    val curve: List<Pair<Double, Double>>,
    val report: String,
)

data class Demo(val id: String, val title: String, val description: String, val design: Design, val data: List<List<Double>>, val levelsB: Int = 0)

/** Typed access to the core; throws [CalcException] with the core's message (pt-BR) on invalid input. */
object Results {

    /** Reads the typed data in the layout of the [design] and runs the ANOVA with the mean test. */
    fun anova(input: String, design: Design, test: MeanTest, alpha: Double): AnovaOutcome = when (design) {
        Design.DIC, Design.DBC -> {
            val t = DataParser.parseTreatments(input, blocks = design == Design.DBC)
            outcome(NativeCore.anova(design.code, t.rows.toArrays(), t.labels.toTypedArray(), test.ordinal, alpha, 0))
        }
        Design.DQL -> {
            val q = DataParser.parseLatin(input)
            val layout = q.layout.map { it.toIntArray() }.toTypedArray()
            outcome(NativeCore.latin(q.values.toArrays(), layout, q.treatments.toTypedArray(), test.ordinal, alpha))
        }
        Design.FAT_DIC, Design.FAT_DBC -> {
            val f = DataParser.parseFactorial(input, blocks = design == Design.FAT_DBC)
            outcome(
                NativeCore.factorial(
                    f.cells.toArrays(), design == Design.FAT_DBC, f.factorA, f.factorB,
                    f.levelsA.toTypedArray(), f.levelsB.toTypedArray(), test.ordinal, alpha,
                ),
                f,
            )
        }
    }

    private fun List<List<Double>>.toArrays() = map { it.toDoubleArray() }.toTypedArray()

    private fun outcome(raw: ByteArray, f: DataParser.Factorial? = null): AnovaOutcome = parseAnova(raw.utf8(), f)

    internal fun parseAnova(json: String, f: DataParser.Factorial? = null): AnovaOutcome {
        val o = checked(json)
        val mt = o.getJSONObject("meanTest")
        val means = o.means()
        return AnovaOutcome(
            design = o.getString("design"),
            grandMean = o.num("grandMean"),
            cv = o.num("cv"),
            msError = o.num("msError"),
            dfError = o.getInt("dfError"),
            missing = o.optInt("missing"),
            table = o.getJSONArray("table").objects().map {
                AnovaRow(
                    it.getString("source").replace("Residuo", "Resíduo"), it.getInt("df"), it.num("ss"), it.num("ms"),
                    it.numOrNull("f"), it.numOrNull("p"), it.optString("sig").ifEmpty { null },
                )
            },
            testName = mt.getString("name"),
            alpha = mt.num("alpha"),
            dms = mt.numOrNull("dms")?.takeIf { it > 0 },
            means = means,
            residualNormality = o.optJSONObject("residualNormality")?.toNormality(),
            levene = o.optJSONObject("levene")?.let { Levene(it.num("f"), it.getInt("df1"), it.getInt("df2"), it.num("p")) },
            report = o.getString("report"),
            factorial = f?.let {
                FactorialOutcome(
                    it.factorA, it.factorB, it.levelsA, it.levelsB,
                    cellMeans = means.map { m -> m.mean }.chunked(it.levelsB.size),
                    interactionSignificant = o.getBoolean("interactionSignificant"),
                    comparisons = o.getJSONArray("comparisons").objects().map { c ->
                        Comparison(c.getString("factor"), c.getString("within").ifEmpty { null }, c.numOrNull("dms")?.takeIf { d -> d > 0 }, c.means())
                    },
                )
            },
        )
    }

    private fun JSONObject.means() = getJSONArray("means").objects().map {
        MeanRow(it.getString("label"), it.num("mean"), it.getInt("n"), it.num("sd"), it.num("se"), it.optString("group"))
    }

    fun descriptive(values: List<Double>, name: String): DescriptiveOutcome {
        val o = checked(NativeCore.descriptive(values.toDoubleArray(), name).utf8())
        return DescriptiveOutcome(
            n = o.getInt("n"), mean = o.num("mean"), median = o.num("median"),
            mode = if (o.optBoolean("hasMode")) o.num("mode") else null,
            min = o.num("min"), max = o.num("max"), q1 = o.num("q1"), q3 = o.num("q3"),
            variance = o.num("variance"), sd = o.num("sd"), se = o.num("se"), cv = o.num("cv"),
            skewness = o.num("skewness"), kurtosis = o.num("kurtosis"),
            shapiro = o.optJSONObject("shapiro")?.toNormality(),
            ks = o.optJSONObject("ks")?.toNormality(),
            report = o.getString("report"),
        )
    }

    fun regression(x: List<Double>, y: List<Double>, degree: Int): RegressionOutcome {
        val o = checked(NativeCore.regression(x.toDoubleArray(), y.toDoubleArray(), degree).utf8())
        val crit = o.optJSONObject("critical")
        val curve = o.getJSONArray("curve")
        return RegressionOutcome(
            degree = degree,
            model = o.getString("model"), equation = o.getString("equation"),
            r2 = o.num("r2"), r2adj = o.num("r2adj"), f = o.num("f"), p = o.num("p"), sig = o.optString("sig"),
            pearsonR = o.num("pearsonR"), pearsonP = o.num("pearsonP"),
            coefficients = o.getJSONArray("coefficients").objects().map {
                Coefficient(it.getString("name"), it.num("estimate"), it.num("se"), it.num("t"), it.num("p"), it.optString("sig"))
            },
            criticalX = crit?.numOrNull("x"), criticalY = crit?.numOrNull("y"), criticalType = crit?.optString("type"),
            curve = (0 until curve.length()).mapNotNull { i ->
                val pt = curve.getJSONArray(i)
                if (pt.isNull(0) || pt.isNull(1)) null else pt.getDouble(0) to pt.getDouble(1)
            },
            report = o.getString("report"),
        )
    }

    fun demos(): List<Demo> {
        val arr = JSONArray(NativeCore.demos().utf8())
        return arr.objects().map { o ->
            val rows = o.getJSONArray("data")
            Demo(
                id = o.getString("id"),
                title = o.getString("title"),
                description = o.getString("description"),
                design = when (o.getString("design")) {
                    "DBC" -> Design.DBC
                    "DQL" -> Design.DQL
                    "FATORIAL" -> Design.FAT_DIC
                    else -> Design.DIC
                },
                levelsB = o.optInt("levelsB"),
                data = (0 until rows.length()).map { i ->
                    val r = rows.getJSONArray(i)
                    (0 until r.length()).map { j -> r.getDouble(j) }
                },
            )
        }
    }

    private fun checked(raw: String): JSONObject {
        val o = JSONObject(raw)
        if (!o.optBoolean("ok", false)) throw CalcException(o.optString("error", "Erro no cálculo."))
        return o
    }

    private fun JSONObject.num(key: String): Double = if (isNull(key)) Double.NaN else getDouble(key)
    private fun JSONObject.numOrNull(key: String): Double? = if (!has(key) || isNull(key)) null else getDouble(key)
    private fun JSONObject.toNormality() =
        Normality(getString("test"), optString("statName"), num("statistic"), num("p"), optString("conclusion"))

    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }
}

/** The C++ core reports "Ponto de Maximo" / "Ponto de Minimo", without accents. */
fun criticalPointLabel(coreType: String): String =
    if (coreType.contains("max", ignoreCase = true)) "Ponto de máximo" else "Ponto de mínimo"

/** Model name with accents; the core writes "Regressao Quadratica (2o Grau)". */
fun regressionTitle(degree: Int): String = when (degree) {
    1 -> "Regressão linear (1º grau)"
    2 -> "Regressão quadrática (2º grau)"
    3 -> "Regressão cúbica (3º grau)"
    else -> "Regressão polinomial (${degree}º grau)"
}

/** "Y = 17.95 - 0.0021*X^2" -> "Y = 17,95 - 0,0021·X²" */
fun displayEquation(core: String): String =
    core.replace(Regex("(\\d)\\.(\\d)"), "$1,$2").replace("*", "·").replace("^2", "²").replace("^3", "³").replace("^4", "⁴")
