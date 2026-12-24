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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.datavance.mobile.core.Analysis
import com.datavance.mobile.core.SavedAnalysis
import com.datavance.mobile.drive.DriveController
import com.datavance.mobile.core.CalcException
import com.datavance.mobile.core.DataParser
import com.datavance.mobile.core.DescriptiveOutcome
import com.datavance.mobile.core.Fmt
import com.datavance.mobile.core.Normality
import com.datavance.mobile.core.Results
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class DescriptiveState {
    var name by mutableStateOf("")
    var input by mutableStateOf("")
    var values by mutableStateOf<List<Double>>(emptyList())
    var result by mutableStateOf<DescriptiveOutcome?>(null)
    var error by mutableStateOf<String?>(null)
    var busy by mutableStateOf(false)

    /** Snapshot of what was calculated, so later edits to the fields do not leak into the saved file. */
    var saved by mutableStateOf<SavedAnalysis?>(null)

    suspend fun compute() {
        error = null
        busy = true
        val a = Analysis.Descriptive(input, name.trim())
        try {
            val (v, r) = withContext(Dispatchers.Default) {
                val v = DataParser.parseValues(a.input)
                v to Results.descriptive(v, a.variable)
            }
            values = v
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

@Composable
fun DescriptiveScreen(state: DescriptiveState, drive: DriveController, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    Column(
        modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SectionCard("Variável") {
            OutlinedTextField(
                value = state.name,
                onValueChange = { state.name = it },
                label = { Text("Nome (opcional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            ImportButton(ImportKind.Values, onError = { state.error = it }) { text, name ->
                state.input = text; state.name = name; state.result = null; state.error = null
            }
            Spacer(Modifier.height(8.dp))
            DataField(
                value = state.input,
                onChange = { state.input = it },
                label = "Valores",
                placeholder = "12,4  13,1  11,8\n14,0  12,9  13,3",
            )
        }

        Button(
            onClick = { scope.launch { state.compute() } },
            enabled = !state.busy,
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text("Calcular") }

        state.error?.let { ErrorBanner(it) }
        state.result?.let { r ->
            SaveToDriveButton(state.saved, "Descritiva", drive)
            SectionCard("Medidas") {
                StatList(
                    listOfNotNull(
                        "n" to r.n.toString(),
                        "Média" to Fmt.num(r.mean),
                        "Mediana" to Fmt.num(r.median),
                        r.mode?.let { "Moda" to Fmt.num(it) },
                        "Mínimo – Máximo" to "${Fmt.num(r.min)} – ${Fmt.num(r.max)}",
                        "Q1 – Q3" to "${Fmt.num(r.q1)} – ${Fmt.num(r.q3)}",
                        "Variância" to Fmt.num(r.variance),
                        "Desvio padrão" to Fmt.num(r.sd),
                        "Erro padrão" to Fmt.num(r.se),
                        "CV" to Fmt.pct(r.cv),
                        "Assimetria (Cs)" to Fmt.num(r.skewness),
                        "Curtose (Kk)" to Fmt.num(r.kurtosis),
                    ),
                )
            }
            HistogramChart(state.values)
            SectionCard("Normalidade") {
                StatList(listOfNotNull(r.shapiro?.let { row(it) }, r.ks?.let { row(it) }))
                r.shapiro?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (it.p < 0.05) "Shapiro-Wilk rejeita a normalidade a 5%." else "Não há evidência contra a normalidade (5%).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            ReportCard(r.report, "DataVance – Estatística descritiva", context)
        }
    }
}

private fun row(n: Normality) = n.test to "${n.statName.ifEmpty { "Estat." }} = ${Fmt.num(n.statistic, 4)}  p = ${Fmt.p(n.p)}"
