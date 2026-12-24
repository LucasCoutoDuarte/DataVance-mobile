package com.datavance.mobile.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.datavance.mobile.R
import com.datavance.mobile.core.*
import com.datavance.mobile.drive.rememberDriveController
import kotlinx.coroutines.launch

private enum class Tab(val icon: ImageVector) {
    Analyses(Icons.Outlined.BarChart), Manual(Icons.AutoMirrored.Outlined.MenuBook), Assistant(Icons.Outlined.AutoAwesome), Drive(Icons.Outlined.Cloud);

    val label: String
        get() = when (this) {
            Analyses -> tr("Análises", "Analyses", "Análisis")
            Manual -> "Manual"
            Assistant -> tr("Assistente", "Assistant", "Asistente")
            Drive -> "Drive"
        }
}

private val Section.icon: ImageVector
    get() = when (this) {
        Section.Anova -> Icons.Outlined.BarChart
        Section.Regression -> Icons.AutoMirrored.Outlined.ShowChart
        Section.NonParametric -> Icons.Outlined.Leaderboard
        Section.Descriptive -> Icons.Outlined.Functions
        Section.Correlation -> Icons.Outlined.GridOn
        Section.Pca -> Icons.Outlined.ScatterPlot
        Section.Ahp -> Icons.Outlined.Balance
        Section.Layout -> Icons.Outlined.Grass
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataVanceApp() {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var open by rememberSaveable { mutableIntStateOf(-1) }       // section shown in the first tab; -1 is the list
    // The states live here so input and results survive changing screens
    val states = remember { Section.entries.map { SectionState(it) } }
    var last by remember { mutableStateOf<SectionState?>(null) }  // the analysis the assistant reads
    val drive = rememberDriveController()
    val assistant = rememberAssistantController()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val prefs = LocalContext.current.getSharedPreferences("app", Context.MODE_PRIVATE)

    LaunchedEffect(drive.message) {
        drive.message?.let {
            snackbar.showSnackbar(it, withDismissAction = true, duration = SnackbarDuration.Long)
            drive.message = null
        }
    }
    states.forEach { s -> LaunchedEffect(s.outcome) { if (s.outcome != null) last = s } }

    fun show(s: Section): SectionState {
        tab = Tab.Analyses.ordinal
        open = s.ordinal
        return states[s.ordinal]
    }

    // A saved analysis goes back to its own screen and is calculated again from the saved data
    fun reopen(a: Analysis) {
        val s = show(a.section)
        s.load(a)
        scope.launch { s.compute() }
    }

    fun language(i: Int) {
        Lang.index = i
        prefs.edit().putInt("lang", i).apply()
        // The results on screen are written again in the new language
        states.forEach { s -> s.saved?.let { scope.launch { s.compute(it.analysis) } } }
    }

    val current = if (tab == Tab.Analyses.ordinal && open >= 0) states[open] else null
    BackHandler(enabled = current != null) { open = -1 }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            CenterAlignedTopAppBar(
                navigationIcon = {
                    if (current != null) IconButton(onClick = { open = -1 }) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = tr("Voltar às análises", "Back to the analyses", "Volver a los análisis"))
                    }
                },
                title = {
                    if (current != null) Text(current.section.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    else Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(painterResource(R.mipmap.ic_launcher), contentDescription = null, modifier = Modifier.size(28.dp).clip(CircleShape))
                        Spacer(Modifier.width(8.dp))
                        Text("DataVance", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                    }
                },
                actions = { LanguageMenu(::language) },
            )
        },
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t.ordinal,
                        // Touching the tab that is already open goes back to its beginning
                        onClick = { if (tab == t.ordinal && t == Tab.Analyses) open = -1 else tab = t.ordinal },
                        icon = { Icon(t.icon, contentDescription = null) },
                        label = { Text(t.label) },
                    )
                }
            }
        },
    ) { padding ->
        val modifier = Modifier.padding(padding).consumeWindowInsets(padding)
        when (Tab.entries[tab]) {
            Tab.Analyses -> if (current == null) SectionList(modifier) { open = it.ordinal } else key(current.section) {
                SectionScreen(
                    current, drive,
                    toAnova = { o ->
                        val s = show(Section.Anova)
                        s.set("design", "${o.design}")
                        s.replaceInput(o.data.trimEnd('\n'))
                    },
                    modifier = modifier,
                )
            }
            Tab.Manual -> ManualScreen(
                onOpen = { t ->
                    val s = show(t.section)
                    t.options.forEach { (k, v) -> s.set(k, v) }
                    t.sample?.let { scope.launch { s.loadSample(it) } }
                },
                modifier = modifier,
            )
            Tab.Assistant -> AssistantScreen(assistant, last?.outcome, modifier)
            Tab.Drive -> DriveScreen(drive, ::reopen, modifier)
        }
    }
}

@Composable
private fun LanguageMenu(onSelect: (Int) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.Language, contentDescription = tr("Idioma", "Language", "Idioma")) }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            Lang.names.forEachIndexed { i, n ->
                DropdownMenuItem(
                    text = { Text(n) }, onClick = { menu = false; if (i != Lang.index) onSelect(i) },
                    trailingIcon = { if (i == Lang.index) Icon(Icons.Outlined.Check, contentDescription = tr("Atual", "Current", "Actual")) },
                )
            }
        }
    }
}

@Composable
private fun SectionList(modifier: Modifier, onOpen: (Section) -> Unit) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Section.entries.forEach { s ->
            Card(
                onClick = { onOpen(s) }, modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(s.icon, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(s.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(s.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
