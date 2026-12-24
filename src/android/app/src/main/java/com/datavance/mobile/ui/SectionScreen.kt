package com.datavance.mobile.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.datavance.mobile.core.*
import com.datavance.mobile.drive.DriveController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Input, options and result of one section; kept while the app is open, so nothing is lost when changing screens. */
class SectionState(val section: Section) {
    var input by mutableStateOf("")
    val options = mutableStateMapOf<String, String>()
    var outcome by mutableStateOf<Outcome?>(null)
    var error by mutableStateOf<String?>(null)
    var notice by mutableStateOf<String?>(null)
    var busy by mutableStateOf(false)

    /** The data before a transformation. */
    var undo by mutableStateOf<String?>(null)

    /** Snapshot of what was calculated, so later edits to the fields do not leak into the saved file. */
    var saved by mutableStateOf<SavedAnalysis?>(null)

    init {
        if (section == Section.Layout) options.putAll(mapOf("a" to "5", "b" to "2", "reps" to "4"))
    }

    fun replaceInput(text: String) {
        input = text
        undo = null
        clearResult()
    }

    fun clearResult() {
        outcome = null
        saved = null
        error = null
        notice = null
    }

    fun set(key: String, value: String) {
        options[key] = value
        // A value that the new choice does not offer goes back to the default
        section.choices(options).forEach { c -> options[c.key]?.let { v -> if (c.values.none { it.first == v }) options.remove(c.key) } }
        if (key == "design") clearResult()
    }

    fun load(a: Analysis) {
        replaceInput(a.input)
        options.clear()
        options.putAll(a.options)
    }

    /** Only the options that count for the chosen ones. */
    private fun current(): Analysis {
        val o = options.filterValues { it.isNotBlank() }.toMutableMap()
        if (section == Section.Anova) {
            val design = o["design"]?.toIntOrNull() ?: 0
            if (!Designs.hasFollowUps(design)) o.keys.removeAll(setOf("contrasts", "delta", "power"))
            if (o["test"] != "3") o.remove("control")
        }
        return Analysis(section, input, o)
    }

    suspend fun compute(a: Analysis = current()) = guarded(onError = { outcome = null; saved = null }) {
        val r = withContext(Dispatchers.Default) { Engine.compute(a) }
        outcome = r
        saved = SavedAnalysis(a, r.report)
    }

    suspend fun transform(kind: Int) = guarded {
        val a = current()
        val (text, note) = withContext(Dispatchers.Default) { Engine.transform(a, kind) }
        val before = input
        replaceInput(text)
        undo = before
        notice = note.ifBlank { null }
    }

    suspend fun loadSample(options: Map<String, String> = section.sample(this.options)) = guarded { replaceInput(withContext(Dispatchers.Default) { Engine.sample(options) }) }

    private suspend fun guarded(onError: () -> Unit = {}, block: suspend () -> Unit) {
        error = null
        notice = null
        busy = true
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            onError()
            error = if (e is CalcException) e.message else tr("Não foi possível calcular: ", "Could not calculate: ", "No fue posible calcular: ") + e.message
        } finally {
            busy = false
        }
    }
}

@Composable
fun SectionScreen(state: SectionState, drive: DriveController, toAnova: (Outcome) -> Unit, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val section = state.section

    Column(
        modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val choices = section.choices(state.options)
        if (choices.isNotEmpty()) SectionCard(tr("Opções", "Options", "Opciones")) {
            choices.forEach { c -> ChoiceField(c, state.options[c.key]) { state.set(c.key, it) } }
            if (state.options["test"] == "3" && section == Section.Anova)
                OptionField(state, "control", tr("Testemunha: nome ou número", "Control: name or number", "Testigo: nombre o número"))
            if (section == Section.Anova) MoreOptions(state)
        }

        if (section == Section.Layout) LayoutFields(state) else DataCard(state)

        Button(
            onClick = {
                if (section == Section.Layout && state.options["seed"].isNullOrBlank()) state.options["seed"] = newSeed()
                scope.launch { state.compute() }
            },
            enabled = !state.busy, modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            if (state.busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
            else {
                Icon(if (section == Section.Layout) Icons.Outlined.Casino else Icons.Outlined.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (section == Section.Layout) tr("Sortear", "Randomize", "Sortear") else tr("Calcular", "Calculate", "Calcular"))
            }
        }

        state.error?.let { ErrorBanner(it) }
        state.outcome?.let { o ->
            if (section == Section.Layout) Button(onClick = { toAnova(o) }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text(tr("Levar para a ANOVA", "Take to the ANOVA", "Llevar al ANOVA"))
            }
            SaveToDriveButton(state.saved, section.title, drive)
            o.blocks.forEach { BlockCard(it) }
            ReportCard(o.report, o.title)
        }
    }
}

private fun newSeed() = (1..999_999).random().toString()

@Composable
private fun BlockCard(b: Block) {
    when (b) {
        is TextBlock -> SectionCard(b.title) {
            b.lines.forEach { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 3.dp)) }
        }
        is TableBlock -> SectionCard(b.title) {
            DataTable(b.head, b.rows)
            Note(b.note)
        }
        is BarsBlock -> BarsChart(b)
        is LinesBlock -> LinesChart(b)
        is ScatterBlock -> ScatterChart(b)
        is HeatBlock -> HeatChart(b)
        is HistBlock -> HistogramChart(b)
        is FieldBlock -> FieldChart(b)
    }
}

@Composable
private fun OptionField(state: SectionState, key: String, label: String, number: Boolean = false, lines: Int = 1, placeholder: String = "") {
    OutlinedTextField(
        state.options[key].orEmpty(), { state.options[key] = it }, label = { Text(label) }, singleLine = lines == 1, minLines = lines,
        placeholder = { Text(placeholder) }, keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Number else KeyboardType.Text),
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    )
}

@Composable
private fun MoreOptions(state: SectionState) {
    val design = state.options["design"]?.toIntOrNull() ?: 0
    if (design >= 14) return
    var open by remember { mutableStateOf(false) }
    TextButton(onClick = { open = !open }) {
        Text(if (open) tr("Menos opções", "Fewer options", "Menos opciones") else tr("Mais opções: contrastes, repetições e doses", "More options: contrasts, replications and rates", "Más opciones: contrastes, repeticiones y dosis"))
    }
    if (!open) return
    ChoiceField(
        Choice("reg", tr("Regressão nas doses", "Regression on the rates", "Regresión en las dosis"), listOf("1" to tr("Automática", "Automatic", "Automática"), "0" to tr("Não fazer", "Skip", "No hacer"))),
        state.options["reg"],
    ) { state.set("reg", it) }
    if (!Designs.hasFollowUps(design)) return
    OptionField(state, "contrasts", tr("Contrastes, um por linha", "Contrasts, one per line", "Contrastes, uno por línea"), lines = 2, placeholder = "T1 vs T2 T3")
    Note(tr("Grupos de tratamentos (T1 vs T2 T3) ou coeficientes com soma zero (-1 0 1).", "Groups of treatments (T1 vs T2 T3) or coefficients that add up to zero (-1 0 1).", "Grupos de tratamientos (T1 vs T2 T3) o coeficientes con suma cero (-1 0 1)."))
    OptionField(state, "delta", tr("Diferença a detectar, em % da média", "Difference to detect, in % of the mean", "Diferencia a detectar, en % de la media"), number = true)
    Note(tr("Calcula quantas repetições o próximo ensaio precisa.", "Calculates how many replications the next trial needs.", "Calcula cuántas repeticiones necesita el próximo ensayo."))
    if (!state.options["delta"].isNullOrBlank())
        ChoiceField(Choice("power", tr("Poder", "Power", "Potencia"), listOf("80", "90", "95").map { it to "$it%" }), state.options["power"]) { state.set("power", it) }
}

@Composable
private fun DataCard(state: SectionState) {
    val scope = rememberCoroutineScope()
    val section = state.section
    SectionCard(tr("Dados", "Data", "Datos")) {
        Text(section.help(state.options), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        ImportButton(if (section == Section.Regression) ImportKind.Pairs else ImportKind.Table, onError = { state.error = it }) { state.replaceInput(it) }
        Spacer(Modifier.height(8.dp))
        DataField(state.input, { state.input = it }, tr("Cole ou digite a tabela", "Paste or type the table", "Pegue o escriba la tabla"), "")
        if (section == Section.Descriptive && state.input.isNotBlank() && !DataParser.hasHeader(state.input))
            OptionField(state, "name", tr("Nome da variável (opcional)", "Name of the variable (optional)", "Nombre de la variable (opcional)"))
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { scope.launch { state.loadSample() } }, enabled = !state.busy) { Text(tr("Usar exemplo", "Use example", "Usar ejemplo")) }
            if (section != Section.Ahp && section != Section.NonParametric && state.input.isNotBlank()) TransformButton(state)
        }
        state.undo?.let { before ->
            TextButton(onClick = { state.replaceInput(before) }) { Text(tr("Desfazer a transformação", "Undo the transformation", "Deshacer la transformación")) }
        }
        state.notice?.let { Note(it) }
    }
}

@Composable
private fun TransformButton(state: SectionState) {
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    val names = listOf(
        "√x", "√(x + 0,5)", "log x", "log(x + 1)", tr("arco seno √(x/100)", "arcsine √(x/100)", "arcoseno √(x/100)"), "1/x", "x²", "1/√x",
    )
    Box {
        OutlinedButton(onClick = { open = true }, enabled = !state.busy) { Text(tr("Transformar", "Transform", "Transformar")) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            names.forEachIndexed { i, n -> DropdownMenuItem(text = { Text(n) }, onClick = { open = false; scope.launch { state.transform(i) } }) }
        }
    }
}

@Composable
private fun LayoutFields(state: SectionState) {
    val d = state.options["design"]?.toIntOrNull() ?: 0
    SectionCard(tr("Tratamentos e repetições", "Treatments and replications", "Tratamientos y repeticiones")) {
        Text(state.section.help(state.options), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OptionField(state, "a", if (d == 5) tr("Parcelas (A)", "Plots (A)", "Parcelas (A)") else if (d >= 3) tr("Fator A", "Factor A", "Factor A") else tr("Tratamentos", "Treatments", "Tratamientos"))
        if (d >= 3) OptionField(state, "b", if (d == 5) tr("Subparcelas (B)", "Subplots (B)", "Subparcelas (B)") else tr("Fator B", "Factor B", "Factor B"))
        if (d != 2) OptionField(state, "reps", if (d == 0 || d == 3) tr("Repetições", "Replications", "Repeticiones") else tr("Blocos", "Blocks", "Bloques"), number = true)
        if (d == 0 || d == 3) OptionField(state, "cols", tr("Parcelas por linha (opcional)", "Plots per row (optional)", "Parcelas por fila (opcional)"), number = true)
        OutlinedTextField(
            state.options["seed"].orEmpty(), { state.options["seed"] = it.filter(Char::isDigit).take(9) },
            label = { Text(tr("Semente do sorteio", "Seed of the draw", "Semilla del sorteo")) }, singleLine = true,
            supportingText = { Text(tr("Vazia: o app escolhe uma. A mesma semente repete o sorteio.", "Empty: the app chooses one. The same seed repeats the draw.", "Vacía: la app elige una. La misma semilla repite el sorteo.")) },
            trailingIcon = {
                IconButton(onClick = { state.options["seed"] = newSeed() }) { Icon(Icons.Outlined.Casino, contentDescription = tr("Nova semente", "New seed", "Nueva semilla")) }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
    }
}
