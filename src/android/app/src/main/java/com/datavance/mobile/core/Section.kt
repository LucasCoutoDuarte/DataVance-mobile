package com.datavance.mobile.core

/** An option with a closed list of values, as "value to label"; the first one is the default. */
class Choice(val key: String, val label: String, val values: List<Pair<String, String>>)

enum class Section(val kind: String) {
    Anova("anova"), Regression("regression"), NonParametric("nonparam"), Descriptive("descriptive"),
    Correlation("corrmatrix"), Pca("pca"), Ahp("ahp"), Layout("layout");

    val title: String
        get() = when (this) {
            Anova -> "ANOVA"
            Regression -> tr("Regressão", "Regression", "Regresión")
            NonParametric -> tr("Não paramétricos", "Nonparametric", "No paramétricos")
            Descriptive -> tr("Descritiva", "Descriptive", "Descriptiva")
            Correlation -> tr("Correlação", "Correlation", "Correlación")
            Pca -> tr("Componentes principais", "Principal components", "Componentes principales")
            Ahp -> "AHP"
            Layout -> tr("Croqui e sorteio", "Field layout", "Croquis y sorteo")
        }

    val description: String
        get() = when (this) {
            Anova -> tr("16 delineamentos, testes de médias, contrastes e repetições", "16 designs, mean comparison tests, contrasts and replications", "16 diseños, pruebas de medias, contrastes y repeticiones")
            Regression -> tr("Polinomial, não linear e com platô", "Polynomial, nonlinear and plateau", "Polinomial, no lineal y con meseta")
            NonParametric -> tr("Kruskal-Wallis, Mann-Whitney, Friedman, Bartlett e Cochran", "Kruskal-Wallis, Mann-Whitney, Friedman, Bartlett and Cochran", "Kruskal-Wallis, Mann-Whitney, Friedman, Bartlett y Cochran")
            Descriptive -> tr("Medidas-resumo, normalidade e histograma", "Summary measures, normality and histogram", "Medidas resumen, normalidad e histograma")
            Correlation -> tr("Matriz de Pearson ou Spearman com mapa de calor", "Pearson or Spearman matrix with heat map", "Matriz de Pearson o Spearman con mapa de calor")
            Pca -> tr("Variância explicada, cargas e escores (PCA)", "Explained variance, loadings and scores (PCA)", "Varianza explicada, cargas y puntajes (PCA)")
            Ahp -> tr("Pesos de critérios para uma decisão", "Weights of criteria for a decision", "Pesos de criterios para una decisión")
            Layout -> tr("Sorteia as parcelas antes do ensaio", "Randomizes the plots before the trial", "Sortea las parcelas antes del ensayo")
        }

    /** How to arrange the data for the chosen options. */
    fun help(options: Map<String, String>): String = when (this) {
        Anova -> Designs.help(options["design"]?.toIntOrNull() ?: 0)
        Regression -> tr(
            "Uma observação por linha: X (dose, época…) e Y (resposta).", "One observation per line: X (rate, time…) and Y (response).", "Una observación por línea: X (dosis, época…) e Y (respuesta).",
        )
        NonParametric -> when (options["test"]) {
            "1" -> tr("Dois grupos: colunas Trat e Nota, ou uma coluna por grupo.", "Two groups: Treat and Score columns, or one column per group.", "Dos grupos: columnas Trat y Nota, o una columna por grupo.")
            "2" -> tr("Colunas Trat, Bloco e Nota, com blocos completos.", "Treat, Block and Score columns, with complete blocks.", "Columnas Trat, Bloque y Nota, con bloques completos.")
            "4" -> tr("Colunas Trat, Bloco e resposta 0 ou 1.", "Treat, Block and a 0 or 1 response.", "Columnas Trat, Bloque y respuesta 0 o 1.")
            else -> tr("Colunas Trat e Nota, ou uma coluna por grupo.", "Treat and Score columns, or one column per group.", "Columnas Trat y Nota, o una columna por grupo.")
        }
        Descriptive -> tr(
            "Uma variável: só os números. Várias: uma por coluna, com os nomes na primeira linha.", "One variable: just the numbers. Several: one per column, with the names in the first row.", "Una variable: solo los números. Varias: una por columna, con los nombres en la primera fila.",
        )
        Correlation, Pca -> tr(
            "Uma variável por coluna e uma observação por linha, com os nomes na primeira linha.", "One variable per column and one observation per row, with the names in the first row.", "Una variable por columna y una observación por fila, con los nombres en la primera fila.",
        )
        Ahp -> tr(
            "Matriz quadrada de comparações, de 1 a 9. Preencha acima da diagonal e use \"-\" no resto.", "Square comparison matrix, from 1 to 9. Fill above the diagonal and use \"-\" elsewhere.", "Matriz cuadrada de comparaciones, de 1 a 9. Llene por encima de la diagonal y use \"-\" en el resto.",
        )
        Layout -> tr(
            "Escreva os níveis separados por ponto e vírgula (Cultivar: BRS 1; BRS 2) ou só a quantidade.", "Write the levels separated by semicolons (Cultivar: BRS 1; BRS 2) or just how many.", "Escriba los niveles separados por punto y coma (Cultivar: BRS 1; BRS 2) o solo la cantidad.",
        )
    }

    /** Options of the engine's "sample" call for an example that fits the chosen options. */
    fun sample(options: Map<String, String>): Map<String, String> = when (this) {
        Anova -> mapOf("design" to (options["design"] ?: "0"))
        Regression -> mapOf("topic" to if ((options["model"]?.toIntOrNull() ?: 0) >= 4) "naolinear" else "regressao")
        NonParametric -> mapOf("topic" to when (options["test"]) { "1" -> "mann"; "2" -> "friedman"; "4" -> "cochran"; else -> "naoparam" })
        Descriptive -> mapOf("topic" to "descritiva")
        Correlation -> mapOf("topic" to "correlacao")
        Pca -> mapOf("topic" to "pca")
        else -> mapOf("topic" to "ahp")
    }

    fun choices(options: Map<String, String>): List<Choice> = when (this) {
        Anova -> buildList {
            val d = options["design"]?.toIntOrNull() ?: 0
            add(Choice("design", tr("Delineamento", "Design", "Diseño"), Designs.names().mapIndexed { i, n -> "$i" to n }))
            // The ANCOVA compares the adjusted means by Tukey
            if (d < 14) add(Choice("test", tr("Teste de médias", "Mean comparison test", "Prueba de medias"), meanTests.mapIndexed { i, n -> "$i" to n }.filter { it.first != "8" || d == 0 }))
            add(alpha())
        }
        Regression -> listOf(
            Choice(
                "model", tr("Modelo", "Model", "Modelo"),
                listOf(
                    tr("Linear", "Linear", "Lineal"), tr("Quadrático", "Quadratic", "Cuadrático"), tr("Cúbico", "Cubic", "Cúbico"), tr("4º grau", "4th degree", "4.º grado"),
                    "Mitscherlich", tr("Logístico", "Logistic", "Logístico"), "Gompertz",
                    tr("Linear com platô", "Linear plateau", "Lineal con meseta"), tr("Quadrático com platô", "Quadratic plateau", "Cuadrático con meseta"),
                    tr("Comparar os não lineares (AIC)", "Compare the nonlinear ones (AIC)", "Comparar los no lineales (AIC)"),
                ).mapIndexed { i, n -> "$i" to n },
            ),
        )
        NonParametric -> listOf(
            Choice(
                "test", tr("Teste", "Test", "Prueba"),
                listOf(
                    tr("Kruskal-Wallis (3 ou mais grupos)", "Kruskal-Wallis (3 or more groups)", "Kruskal-Wallis (3 o más grupos)"), tr("Mann-Whitney (2 grupos)", "Mann-Whitney (2 groups)", "Mann-Whitney (2 grupos)"),
                    tr("Friedman (blocos)", "Friedman (blocks)", "Friedman (bloques)"), tr("Bartlett (variâncias)", "Bartlett (variances)", "Bartlett (varianzas)"), tr("Cochran Q (0 ou 1)", "Cochran's Q (0 or 1)", "Q de Cochran (0 o 1)"),
                ).mapIndexed { i, n -> "$i" to n },
            ),
        ) + if (options["test"] == null || options["test"] == "0" || options["test"] == "2") listOf(alpha()) else emptyList()
        Correlation -> listOf(
            Choice("method", tr("Coeficiente", "Coefficient", "Coeficiente"), listOf("0" to "Pearson", "1" to "Spearman")),
            Choice("adjust", tr("Ajuste do p", "p adjustment", "Ajuste del p"), listOf("0" to tr("Nenhum", "None", "Ninguno"), "1" to "Holm", "2" to "Bonferroni", "3" to "FDR (BH)")),
        )
        Pca -> listOf(
            Choice(
                "matrix", tr("Matriz", "Matrix", "Matriz"),
                listOf("0" to tr("Correlação (padroniza)", "Correlation (standardizes)", "Correlación (estandariza)"), "1" to tr("Covariância", "Covariance", "Covarianza")),
            ),
        )
        Layout -> listOf(
            Choice("design", tr("Delineamento", "Design", "Diseño"), (Designs.names().take(5) + tr("Parcelas subdivididas em blocos", "Split-plot in blocks", "Parcelas divididas en bloques")).mapIndexed { i, n -> "$i" to n }),
        )
        Descriptive, Ahp -> emptyList()
    }

    companion object {
        /** Same order as mean_test_from_combo in the engine. */
        private val meanTests: List<String>
            get() = listOf("Tukey", "Scott-Knott", "Duncan", "Dunnett", "SNK", tr("t (DMS)", "t (LSD)", "t (DMS)"), "Bonferroni", "Scheffé", "Games-Howell", "Waller-Duncan")

        private fun alpha() = Choice("alpha", tr("Significância", "Significance", "Significancia"), listOf("0.05" to "5%", "0.01" to "1%"))
    }
}

/** The ANOVA designs, in the order of the engine. */
object Designs {
    /** Contrasts and planning need a single residual. */
    fun hasFollowUps(design: Int) = design !in setOf(5, 10, 11, 14, 15)

    fun names(): List<String> {
        val crd = tr("em DIC", "in CRD", "en DCA")
        val rcb = tr("em DBC", "in RCBD", "en DBCA")
        fun both(pt: String, en: String, es: String) = listOf("${tr(pt, en, es)} $crd", "${tr(pt, en, es)} $rcb")
        return listOf(
            tr("DIC – Inteiramente casualizado", "CRD – Completely randomized", "DCA – Completamente aleatorizado"),
            tr("DBC – Blocos ao acaso", "RCBD – Randomized blocks", "DBCA – Bloques al azar"),
            tr("DQL – Quadrado latino", "Latin square", "DCL – Cuadrado latino"),
        ) + both("Fatorial A×B", "A×B factorial", "Factorial A×B") +
            tr("Parcelas subdivididas", "Split-plot", "Parcelas divididas") +
            both("Fatorial A×B×C", "A×B×C factorial", "Factorial A×B×C") +
            both("Fatorial + tratamento adicional", "Factorial + additional treatment", "Factorial + tratamiento adicional") +
            both("Parcelas no tempo", "Split-plot in time", "Parcelas en el tiempo") +
            both("Análise conjunta de locais", "Joint analysis of locations", "Análisis conjunto de localidades") +
            both("ANCOVA", "ANCOVA", "ANCOVA")
    }

    fun help(design: Int): String = when (design) {
        0 -> tr(
            "Um tratamento por linha: nome e repetições. Ou uma observação por linha, com cabeçalho: Trat, Valor.",
            "One treatment per row: name and replications. Or one observation per row, with a header: Treat, Value.",
            "Un tratamiento por fila: nombre y repeticiones. O una observación por fila, con encabezado: Trat, Valor.",
        )
        1 -> tr(
            "Um tratamento por linha e um bloco por coluna. Ou uma parcela por linha, com cabeçalho: Trat, Bloco, Valor. Use \"-\" para parcela perdida.",
            "One treatment per row and one block per column. Or one plot per row, with a header: Treat, Block, Value. Use \"-\" for a missing plot.",
            "Un tratamiento por fila y un bloque por columna. O una parcela por fila, con encabezado: Trat, Bloque, Valor. Use \"-\" para parcela perdida.",
        )
        2 -> tr(
            "O croqui do campo, com cada parcela como tratamento:valor (A:432). Ou quatro colunas: Linha, Coluna, Trat, Valor.",
            "The field map, with each plot as treatment:value (A:432). Or four columns: Row, Column, Treat, Value.",
            "El croquis del campo, con cada parcela como tratamiento:valor (A:432). O cuatro columnas: Fila, Columna, Trat, Valor.",
        )
        3, 4 -> tr(
            "Uma combinação por linha: fator A, fator B e as repetições ou blocos. Ou uma parcela por linha: A, B, Bloco, Valor.",
            "One combination per row: factor A, factor B and the replications or blocks. Or one plot per row: A, B, Block, Value.",
            "Una combinación por fila: factor A, factor B y las repeticiones o bloques. O una parcela por fila: A, B, Bloque, Valor.",
        )
        5 -> longHelp("Parcela, Subparcela, Bloco, Valor", "Plot, Subplot, Block, Value", "Parcela, Subparcela, Bloque, Valor")
        6 -> longHelp("A, B, C, Valor", "A, B, C, Value", "A, B, C, Valor")
        7 -> longHelp("A, B, C, Bloco, Valor", "A, B, C, Block, Value", "A, B, C, Bloque, Valor")
        8, 9 -> longHelp("A, B, Bloco, Valor", "A, B, Block, Value", "A, B, Bloque, Valor") + " " + tr(
            "Na linha do tratamento adicional, deixe o fator B com \"-\".", "In the rows of the additional treatment, write \"-\" for factor B.", "En la fila del tratamiento adicional, escriba \"-\" en el factor B.",
        )
        10, 11 -> longHelp("Trat, Dias, Bloco, Valor", "Treat, Days, Block, Value", "Trat, Días, Bloque, Valor")
        12, 13 -> longHelp("Local, Trat, Bloco, Valor", "Location, Treat, Block, Value", "Local, Trat, Bloque, Valor")
        14 -> longHelp("Trat, Covariável, Valor", "Treat, Covariate, Value", "Trat, Covariable, Valor")
        else -> longHelp("Trat, Bloco, Covariável, Valor", "Treat, Block, Covariate, Value", "Trat, Bloque, Covariable, Valor")
    }

    private fun longHelp(pt: String, en: String, es: String) = tr(
        "Uma parcela por linha, com cabeçalho: $pt.", "One plot per row, with a header: $en.", "Una parcela por fila, con encabezado: $es.",
    )
}
