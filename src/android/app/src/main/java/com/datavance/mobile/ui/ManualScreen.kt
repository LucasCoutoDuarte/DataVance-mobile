package com.datavance.mobile.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.datavance.mobile.core.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Normalizer

/** Where a topic takes the user; with [sample], the data field is filled with the example of the topic. */
class TopicTarget(val section: Section, val options: Map<String, String>, val sample: Map<String, String>?)

private fun target(t: Topic): TopicTarget? {
    fun to(s: Section, options: Map<String, String> = emptyMap()) = TopicTarget(s, options, if (t.hasSample) mapOf("topic" to t.id) else null)
    return when {
        t.design != null -> TopicTarget(Section.Anova, mapOf("design" to "${t.design}"), mapOf("design" to "${t.design}"))
        t.id == "doses" -> to(Section.Anova, mapOf("design" to "1"))
        t.id == "regressao" -> to(Section.Regression, mapOf("model" to "1"))
        t.id == "naolinear" -> to(Section.Regression, mapOf("model" to "9"))
        t.id == "naoparam" -> to(Section.NonParametric)
        t.id == "descritiva" -> to(Section.Descriptive)
        t.id == "correlacao" -> to(Section.Correlation)
        t.id == "pca" -> to(Section.Pca)
        t.id == "ahp" -> TopicTarget(Section.Ahp, emptyMap(), mapOf("topic" to "ahp"))
        t.id == "croqui" -> TopicTarget(Section.Layout, emptyMap(), null)
        t.id in setOf("escolher", "medias", "contrastes", "planejar") -> TopicTarget(Section.Anova, emptyMap(), null)
        else -> null
    }
}

private fun plain(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")

/** Topics that have every word of the query, those with it in the title or keywords first. */
internal fun searchTopics(topics: List<Topic>, query: String): List<Topic> {
    val words = plain(query).split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return topics
    fun has(text: String) = plain(text).let { p -> words.all { it in p } }
    val (strong, rest) = topics.partition { has(it.title + " " + it.keywords) }
    return strong + rest.filter { has(it.title + " " + it.keywords + " " + it.body) }
}

@Composable
fun ManualScreen(onOpen: (TopicTarget) -> Unit, modifier: Modifier = Modifier) {
    var query by rememberSaveable { mutableStateOf("") }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    val topics by produceState(emptyList<Topic>(), Lang.index) { value = withContext(Dispatchers.Default) { Engine.manual() } }
    val topic = topics.firstOrNull { it.id == openId }
    BackHandler(enabled = topic != null) { openId = null }

    if (topic != null) {
        key(topic.id) {
            Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { openId = null }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = tr("Voltar", "Back", "Volver")) }
                    Text(topic.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                }
                target(topic)?.let { t ->
                    Button(onClick = { onOpen(t) }) {
                        Text(if (t.sample != null) tr("Abrir com exemplo", "Open with example", "Abrir con ejemplo") else tr("Abrir ${t.section.title}", "Open ${t.section.title}", "Abrir ${t.section.title}"))
                    }
                }
                Markdown(topic.body)
            }
        }
        return
    }

    val found = remember(topics, query) { searchTopics(topics, query) }
    Column(modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp)) {
        OutlinedTextField(
            query, { query = it }, singleLine = true, modifier = Modifier.fillMaxWidth(), leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            label = { Text(tr("Buscar no manual", "Search the manual", "Buscar en el manual")) },
        )
        if (topics.isNotEmpty() && found.isEmpty()) Text(tr("Nada encontrado.", "Nothing found.", "Nada encontrado."), Modifier.padding(vertical = 16.dp))
        found.forEachIndexed { i, t ->
            if (query.isBlank() && (i == 0 || found[i - 1].group != t.group))
                Text(t.group, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(top = 18.dp, bottom = 4.dp))
            Text(t.title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.fillMaxWidth().clickable { openId = t.id }.padding(vertical = 13.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
        }
    }
}
