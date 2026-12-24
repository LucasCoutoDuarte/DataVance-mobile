package com.datavance.mobile.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.datavance.mobile.core.Analysis
import com.datavance.mobile.core.SavedAnalysis
import com.datavance.mobile.drive.DriveController
import com.datavance.mobile.core.AnovaOutcome
import com.datavance.mobile.core.CalcException
import com.datavance.mobile.core.DataParser
import com.datavance.mobile.core.Design
import com.datavance.mobile.core.Fmt
import com.datavance.mobile.core.MeanRow
import com.datavance.mobile.core.MeanTest
import com.datavance.mobile.core.Results
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AnovaState {
    var design by mutableStateOf(Design.DIC)
    var test by mutableStateOf(MeanTest.Tukey)
    var alpha by mutableStateOf(0.05)
    var input by mutableStateOf("")
    var result by mutableStateOf<AnovaOutcome?>(null)
    var error by mutableStateOf<String?>(null)
    var busy by mutableStateOf(false)

    /** Snapshot of what was calculated, so later edits to the fields do not leak into the saved file. */
    var saved by mutableStateOf<SavedAnalysis?>(null)

    suspend fun compute() {
        error = null
        busy = true
        val a = Analysis.Anova(input, design, test, alpha)
        try {
            val r = withContext(Dispatchers.Default) {
                Results.anova(a.input, a.design, a.test, a.alpha)
            }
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
fun AnovaScreen(state: AnovaState, drive: DriveController, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val demos = remember { runCatching { Results.demos() }.getOrDefault(emptyList()) }

    Column(
        modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SectionCard("Delineamento") {
            ChipChoice(Design.entries, state.design, { it.label }) {
                state.design = it
                state.result = null
                if (state.test !in it.tests) state.test = MeanTest.Tukey
            }
        }

        SectionCard("Dados") {
            Text(
                state.design.help + " Cole direto do Excel ou abra um arquivo.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            ImportButton(ImportKind.Table, onError = { state.error = it }) { text, _ ->
                state.input = text
                state.result = null
                state.error = null
            }
            Spacer(Modifier.height(8.dp))
            DataField(
                value = state.input,
                onChange = { state.input = it },
                label = state.design.fieldLabel,
                placeholder = state.design.placeholder,
            )
            demos.firstOrNull { it.design == state.design || it.design.factorial && state.design.factorial }?.let { d ->
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = {
                    state.input = DataParser.format(d)
                    state.result = null
                    state.error = null
                }) { Text("Usar dados de exemplo") }
            }
        }

        SectionCard("Teste de médias") {
            ChipChoice(state.design.tests, state.test, { it.label }) { state.test = it }
            ChipChoice(listOf(0.05, 0.01), state.alpha, { if (it == 0.05) "α = 5%" else "α = 1%" }) { state.alpha = it }
        }

        Button(onClick = { scope.launch { state.compute() } }, enabled = !state.busy, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            if (state.busy) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
            } else {
                Icon(Icons.Outlined.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Analisar")
            }
        }

        state.error?.let { ErrorBanner(it) }
        state.result?.let {
            SaveToDriveButton(state.saved, "ANOVA", drive)
            AnovaResultView(it, context)
        }
    }
}

@Composable
private fun AnovaResultView(r: AnovaOutcome, context: android.content.Context) {
    val fat = r.factorial

    SectionCard(r.design) {
        // Single factor: only the treatments; factorial: A, B and the interaction (blocks stay in the table)
        val effects = r.table.filter { it.f != null && it.source != "Blocos" }.let { if (fat == null) it.take(1) else it }
        effects.forEach {
            Text(
                "${it.source}: F = ${Fmt.num(it.f, 2)}, p = ${Fmt.p(it.p)} (${significanceText(it.p)})",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(4.dp))
        }
        Text(
            "Média geral ${Fmt.num(r.grandMean, 2)} · CV ${Fmt.pct(r.cv)}" +
                if (r.missing > 0) " · ${r.missing} parcela(s) estimada(s)" else "",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    SectionCard("Quadro da ANOVA") {
        DataTable(
            headers = listOf("FV", "GL", "SQ", "QM", "F", "p"),
            rows = r.table.map {
                listOf(
                    it.source, it.df.toString(), Fmt.num(it.ss, 2), Fmt.num(it.ms, 2),
                    it.f?.let { f -> Fmt.num(f, 2) + " " + (it.sig ?: "") }?.trim() ?: "",
                    it.p?.let { p -> Fmt.p(p) } ?: "",
                )
            },
        )
    }

    val test = "${r.testName}, α = ${if (r.alpha < 0.03) "1" else "5"}%"
    if (fat == null) {
        MeansCard(test, "Tratamento", r.dms, r.means)
        MeansChart(r.means)
    } else {
        InteractionChart(fat)
        SectionCard("Comparação de médias") {
            Text(
                if (fat.interactionSignificant)
                    "A interação foi significativa: compare um fator dentro de cada nível do outro (desdobramento). " +
                        "As médias gerais de cada fator pedem cautela."
                else "A interação não foi significativa: compare as médias gerais de cada fator.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(test, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val (main, slices) = fat.comparisons.partition { it.within == null }
        (slices + main).forEach { c ->
            MeansCard(if (c.within == null) "Médias de ${c.factor}" else "${c.factor} dentro de ${c.within}", c.factor, c.dms, c.means)
        }
    }

    if (r.residualNormality != null || r.levene != null) {
        SectionCard("Pressupostos") {
            val items = mutableListOf<Pair<String, String>>()
            r.residualNormality?.let { items += "Normalidade dos resíduos (Shapiro-Wilk)" to "W = ${Fmt.num(it.statistic, 4)}  p = ${Fmt.p(it.p)}" }
            r.levene?.let { items += "Homogeneidade (Levene)" to "F = ${Fmt.num(it.f, 3)}  p = ${Fmt.p(it.p)}" }
            StatList(items)
            val violated = (r.residualNormality?.p ?: 1.0) < 0.05 || (r.levene?.p ?: 1.0) < 0.05
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (violated) "Algum pressuposto foi rejeitado a 5%: considere transformar os dados ou usar um teste não paramétrico."
                    else "Pressupostos atendidos a 5%.",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (violated) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    ReportCard(r.report, "DataVance – ANOVA", context)
}

@Composable
private fun MeansCard(title: String, factor: String, dms: Double?, means: List<MeanRow>) {
    SectionCard(title) {
        dms?.let {
            Text("DMS = ${Fmt.num(it, 4)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
        }
        DataTable(
            headers = listOf(factor, "Média", "", "EP", "n"),
            rows = means.map { listOf(it.label, Fmt.num(it.mean, 2), it.group, Fmt.num(it.se, 2), it.n.toString()) },
        )
        Spacer(Modifier.height(4.dp))
        Text(
            if (means.any { it.group.isNotBlank() }) "Médias seguidas da mesma letra não diferem entre si."
            else "O teste de médias não pôde ser aplicado a estes dados.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
