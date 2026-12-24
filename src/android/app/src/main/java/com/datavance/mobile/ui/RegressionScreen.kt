package com.datavance.mobile.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.datavance.mobile.core.Analysis
import com.datavance.mobile.core.SavedAnalysis
import com.datavance.mobile.drive.DriveController
import com.datavance.mobile.core.CalcException
import com.datavance.mobile.core.DataParser
import com.datavance.mobile.core.Fmt
import com.datavance.mobile.core.RegressionOutcome
import com.datavance.mobile.core.Results
import com.datavance.mobile.core.criticalPointLabel
import com.datavance.mobile.core.displayEquation
import com.datavance.mobile.core.regressionTitle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class RegressionState {
    var degree by mutableIntStateOf(1)
    var input by mutableStateOf("")
    var x by mutableStateOf<List<Double>>(emptyList())
    var y by mutableStateOf<List<Double>>(emptyList())
    var result by mutableStateOf<RegressionOutcome?>(null)
    var error by mutableStateOf<String?>(null)
    var busy by mutableStateOf(false)

    /** Snapshot of what was calculated, so later edits to the fields do not leak into the saved file. */
    var saved by mutableStateOf<SavedAnalysis?>(null)

    suspend fun compute() {
        error = null
        busy = true
        val a = Analysis.Regression(input, degree)
        try {
            val (pairs, r) = withContext(Dispatchers.Default) {
                val pairs = DataParser.parsePairs(a.input)
                pairs to Results.regression(pairs.first, pairs.second, a.degree)
            }
            x = pairs.first
            y = pairs.second
            result = r
            saved = SavedAnalysis(a, r.report)
        } catch (e: CalcException) {
            result = null
            saved = null
            error = e.message
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            result = null
            saved = null
            error = "Não foi possível calcular: ${e.message}"
        } finally {
            busy = false
        }
    }
}

private val degreeNames = mapOf(1 to "Linear", 2 to "Quadrática", 3 to "Cúbica", 4 to "4º grau")

@Composable
fun RegressionScreen(state: RegressionState, drive: DriveController, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    Column(
        modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SectionCard("Dados") {
            Text(
                "Uma observação por linha: X (dose, época…) e Y (resposta).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            ImportButton(ImportKind.Pairs, onError = { state.error = it }) { text, _ ->
                state.input = text; state.result = null; state.error = null
            }
            Spacer(Modifier.height(8.dp))
            DataField(state.input, { state.input = it }, "X  Y", "0    20\n50   31\n100  38\n150  40\n200  37")
        }
        SectionCard("Modelo") {
            ChipChoice(listOf(1, 2, 3, 4), state.degree, { degreeNames.getValue(it) }) { state.degree = it }
        }

        Button(
            onClick = { scope.launch { state.compute() } },
            enabled = !state.busy,
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text("Ajustar") }

        state.error?.let { ErrorBanner(it) }
        state.result?.let { r ->
            SaveToDriveButton(state.saved, "Regressão", drive)
            SectionCard(regressionTitle(r.degree)) {
                Text(displayEquation(r.equation), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(8.dp))
                StatList(
                    listOfNotNull(
                        "R²" to Fmt.num(r.r2, 4),
                        "R² ajustado" to Fmt.num(r.r2adj, 4),
                        "F da regressão" to "${Fmt.num(r.f, 2)} ${r.sig}".trim(),
                        "p" to Fmt.p(r.p),
                        "r de Pearson" to "${Fmt.num(r.pearsonR, 4)} (p = ${Fmt.p(r.pearsonP)})",
                        if (r.criticalX != null && !r.criticalType.isNullOrEmpty())
                            criticalPointLabel(r.criticalType) to "X = ${Fmt.num(r.criticalX, 3)}; Y = ${Fmt.num(r.criticalY, 3)}"
                        else null,
                    ),
                )
            }
            RegressionChart(state.x, state.y, r.curve, r.criticalX?.let { cx -> r.criticalY?.let { cy -> cx to cy } })
            SectionCard("Coeficientes") {
                DataTable(
                    headers = listOf("Coeficiente", "Estimativa", "EP", "t", "p"),
                    rows = r.coefficients.map {
                        listOf(it.name, Fmt.num(it.estimate, 4), Fmt.num(it.se, 4), Fmt.num(it.t, 2) + " " + it.sig, Fmt.p(it.p))
                    },
                    firstColumnWidth = 120,
                )
            }
            ReportCard(r.report, "DataVance – Regressão", context)
        }
    }
}
