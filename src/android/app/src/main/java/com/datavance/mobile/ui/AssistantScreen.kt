package com.datavance.mobile.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.datavance.mobile.ai.AiClient
import com.datavance.mobile.ai.AiException
import com.datavance.mobile.ai.AiSettings
import com.datavance.mobile.ai.Provider
import com.datavance.mobile.ai.Server
import com.datavance.mobile.core.Choice
import com.datavance.mobile.core.Engine
import com.datavance.mobile.core.Outcome
import com.datavance.mobile.core.tr
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection

class AssistantController(val settings: AiSettings, private val scope: CoroutineScope) {
    var mode by mutableStateOf("0")
    var subject by mutableStateOf("")
    var question by mutableStateOf("")
    var answer by mutableStateOf<String?>(null)
    var unknown by mutableStateOf<List<String>>(emptyList())
    var notice by mutableStateOf<String?>(null)
    var error by mutableStateOf<String?>(null)
    var configured by mutableStateOf(settings.configured)

    /** Server waiting for the user's permission to receive the report. */
    var asking by mutableStateOf<Server?>(null)
    var job by mutableStateOf<Job?>(null)
        private set

    fun send(report: String, permitted: Boolean = false) {
        if (job != null) return
        error = null
        val provider = settings.provider
        val server = try {
            Server.of(settings.url(provider))
        } catch (e: AiException) {
            error = e.message
            return
        }
        if (permitted) settings.allow(server)
        else if (!settings.allowed(server)) {
            asking = server
            return
        }
        answer = null
        notice = null
        unknown = emptyList()
        val options = mapOf("mode" to mode, "context" to subject, "question" to if (mode == "3") question else "")
        launch {
            val prompt = withContext(Dispatchers.Default) { Engine.prompt(report, options) }
            val text = call(server, settings.key(provider, server.host)) { it.ask(settings.model(provider), prompt) }
            unknown = withContext(Dispatchers.Default) { Engine.unknownNumbers(text, "$report\n$subject\n$question") }
            if (prompt.omittedLines > 0) notice = tr("O relatório é longo: ${prompt.omittedLines} linhas do meio não foram enviadas.", "The report is long: ${prompt.omittedLines} lines from the middle were not sent.", "El informe es largo: ${prompt.omittedLines} líneas del medio no se enviaron.")
            answer = text
        }
    }

    fun listModels(server: Server, key: String?, onResult: (List<String>) -> Unit, onError: (String) -> Unit) =
        launch(onError) { onResult(call(server, key) { it.models() }) }

    @Volatile
    private var connection: HttpURLConnection? = null

    /** Closing the connection is what ends a read that is waiting; it uses the network, so not on the main thread. */
    fun cancel() {
        job?.cancel()
        connection?.let { c -> scope.launch(Dispatchers.IO) { c.disconnect() } }
    }

    private suspend fun <T> call(server: Server, key: String?, block: (AiClient) -> T): T = try {
        withContext(Dispatchers.IO) { block(AiClient(server, key) { connection = it }) }
    } finally {
        connection = null
    }

    private fun launch(onError: (String) -> Unit = { error = it }, block: suspend () -> Unit) {
        if (job != null) return
        val started = scope.launch(start = kotlinx.coroutines.CoroutineStart.LAZY) {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onError(e.message ?: tr("Falha no assistente.", "Assistant failure.", "Falla en el asistente."))
            } finally {
                job = null
            }
        }
        job = started
        started.start()
    }
}

@Composable
fun rememberAssistantController(): AssistantController {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    return remember { AssistantController(AiSettings(context), scope) }
}

@Composable
fun AssistantScreen(a: AssistantController, outcome: Outcome?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var configuring by remember { mutableStateOf(false) }

    Column(modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SectionCard(
            tr("Assistente de IA", "AI assistant", "Asistente de IA"),
            action = { IconButton(onClick = { configuring = true }) { Icon(Icons.Outlined.Settings, contentDescription = tr("Configurar", "Settings", "Configurar")) } },
        ) {
            Text(
                outcome?.let { tr("Vai ler o relatório: ${it.title}", "It will read the report: ${it.title}", "Va a leer el informe: ${it.title}") }
                    ?: tr("Faça uma análise primeiro. O assistente escreve sobre o último relatório; os cálculos são sempre do DataVance.", "Run an analysis first. The assistant writes about the last report; the calculations are always done by DataVance.", "Haga primero un análisis. El asistente escribe sobre el último informe; los cálculos son siempre de DataVance."),
                style = MaterialTheme.typography.bodyMedium,
            )
            ChoiceField(
                Choice(
                    "mode", tr("O que fazer", "What to do", "Qué hacer"),
                    listOf("0" to tr("Interpretar", "Interpret", "Interpretar"), "1" to tr("Redigir para artigo", "Write for a paper", "Redactar para artículo"), "2" to tr("Pressupostos", "Assumptions", "Supuestos"), "3" to tr("Pergunta livre", "Free question", "Pregunta libre")),
                ),
                a.mode,
            ) { a.mode = it }
            if (a.mode == "3") OutlinedTextField(a.question, { a.question = it }, label = { Text(tr("Pergunta", "Question", "Pregunta")) }, minLines = 2, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                a.subject, { a.subject = it }, label = { Text(tr("Contexto (opcional)", "Context (optional)", "Contexto (opcional)")) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                placeholder = { Text(tr("Ex.: soja, produtividade em sc/ha", "E.g.: soybean, yield in kg/ha", "Ej.: soja, rendimiento en kg/ha")) },
            )
            Spacer(Modifier.height(12.dp))
            when {
                a.job != null -> OutlinedButton(onClick = { a.cancel() }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(tr("Cancelar", "Cancel", "Cancelar"))
                }
                !a.configured -> Button(onClick = { configuring = true }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text(tr("Configurar a IA", "Set up the AI", "Configurar la IA")) }
                else -> Button(
                    onClick = { outcome?.let { a.send(it.report) } }, enabled = outcome != null && (a.mode != "3" || a.question.isNotBlank()),
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) { Text(tr("Enviar para ${a.settings.provider.name}", "Send to ${a.settings.provider.name}", "Enviar a ${a.settings.provider.name}")) }
            }
        }

        a.error?.let { ErrorBanner(it) }
        a.answer?.let { text ->
            if (a.unknown.isNotEmpty()) ErrorBanner(
                tr("Estes números não estão no relatório: ", "These numbers are not in the report: ", "Estos números no están en el informe: ") + a.unknown.joinToString("  ") + ". " + tr("Confira antes de usar.", "Check before using.", "Verifique antes de usar."),
            )
            SectionCard(
                tr("Texto da IA", "Text by the AI", "Texto de la IA"),
                action = {
                    IconButton(onClick = { shareText(context, "DataVance", text) }) { Icon(Icons.Outlined.Share, contentDescription = tr("Compartilhar texto", "Share text", "Compartir texto")) }
                },
            ) {
                SelectionContainer { Markdown(text) }
                a.notice?.let { Note(it) }
                Note(tr("Escrito por IA. Leia com o relatório ao lado: a conferência automática só procura números que não existem nele.", "Written by AI. Read it with the report at hand: the automatic check only looks for numbers that are not in it.", "Escrito por IA. Léalo con el informe al lado: la verificación automática solo busca números que no existen en él."))
            }
        }
    }

    a.asking?.let { server ->
        AlertDialog(
            onDismissRequest = { a.asking = null },
            title = { Text(tr("Enviar para ${server.host}?", "Send to ${server.host}?", "¿Enviar a ${server.host}?")) },
            text = { Text(if (!server.encrypted) tr("A conexão com este computador não é criptografada. O relatório, o contexto, a pergunta e a chave de API, se houver, podem ser lidos por quem estiver na mesma rede. Envie só em uma rede de confiança. O app pergunta de novo quando for reaberto.", "The connection to this computer is not encrypted. The report, the context, the question and the API key, if any, can be read by others on the same network. Send only on a network you trust. The app asks again after it is reopened.", "La conexión con esta computadora no está cifrada. El informe, el contexto, la pregunta y la clave de API, si hay, pueden ser leídos por quien esté en la misma red. Envíe solo en una red de confianza. La app vuelve a preguntar cuando se abra de nuevo.")
                else tr("O relatório, com nomes de tratamentos e resultados, o contexto e a pergunta vão pela internet para este servidor. O provedor pode guardar o texto e cobrar pelo uso. O app não pergunta de novo para este servidor.", "The report, with treatment names and results, the context and the question go over the internet to this server. The provider may keep the text and charge for use. The app will not ask again for this server.", "El informe, con nombres de tratamientos y resultados, el contexto y la pregunta van por internet a este servidor. El proveedor puede guardar el texto y cobrar por el uso. La app no volverá a preguntar para este servidor.")) },
            confirmButton = { TextButton(onClick = { a.asking = null; outcome?.let { a.send(it.report, permitted = true) } }) { Text(tr("Permitir e enviar", "Allow and send", "Permitir y enviar")) } },
            dismissButton = { TextButton(onClick = { a.asking = null }) { Text(tr("Cancelar", "Cancel", "Cancelar")) } },
        )
    }
    if (configuring) SettingsDialog(a) { configuring = false }
}

@Composable
private fun SettingsDialog(a: AssistantController, onClose: () -> Unit) {
    val settings = a.settings
    var provider by remember { mutableStateOf(settings.provider) }
    var url by remember(provider) { mutableStateOf(settings.url(provider)) }
    var model by remember(provider) { mutableStateOf(settings.model(provider)) }
    var key by remember(provider) { mutableStateOf("") }
    var models by remember(provider) { mutableStateOf<List<String>>(emptyList()) }
    var error by remember(provider) { mutableStateOf<String?>(null) }
    val open = remember(url) { runCatching { Server.of(url) }.getOrNull()?.let { !it.encrypted && !it.onPhone } ?: false }
    val stored = remember(provider, url) { runCatching { settings.key(provider, Server.of(url).host) }.getOrNull() }

    fun checked(use: (Server) -> Unit) = try {
        error = null
        use(Server.of(url))
    } catch (e: Exception) {
        error = e.message
    }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(tr("Configurar a IA", "Set up the AI", "Configurar la IA")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MenuField(tr("Provedor", "Provider", "Proveedor"), provider.name, Provider.all.map { it.name }) { provider = Provider.all[it] }
                OutlinedTextField(
                    url, { url = it }, label = { Text(tr("Endereço", "Address", "Dirección")) }, singleLine = true,
                    supportingText = if (provider.url.startsWith("http://")) ({ Text(tr("Troque pelo IP do computador na rede Wi-Fi.", "Replace it with the IP of the computer on the Wi-Fi network.", "Cámbiela por la IP de la computadora en la red Wi-Fi.")) }) else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
                if (open) Note(tr("Conexão sem criptografia: use só em uma rede de confiança.", "Connection without encryption: use it only on a network you trust.", "Conexión sin cifrado: úsela solo en una red de confianza."))
                OutlinedTextField(
                    key, { key = it }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    label = { Text(if (provider.needsKey) tr("Chave de API", "API key", "Clave de API") else tr("Chave de API (se houver)", "API key (if any)", "Clave de API (si hay)")) },
                    supportingText = { Text(if (stored != null) tr("Há uma chave salva. Deixe vazio para mantê-la.", "A key is saved. Leave empty to keep it.", "Hay una clave guardada. Deje vacío para mantenerla.") else tr("Fica cifrada neste celular.", "It is stored encrypted on this phone.", "Queda cifrada en este teléfono.")) },
                )
                OutlinedTextField(model, { model = it }, label = { Text(tr("Modelo", "Model", "Modelo")) }, singleLine = true)
                if (models.isNotEmpty()) MenuField(tr("Modelos do servidor", "Models of the server", "Modelos del servidor"), model, models) { model = models[it] }
                OutlinedButton(
                    enabled = a.job == null,
                    onClick = {
                        checked { s ->
                            a.listModels(s, key.trim().ifEmpty { stored }, onResult = {
                                models = it
                                if (it.isEmpty()) error = tr("O servidor não listou modelos. Digite o nome.", "The server listed no models. Type the name.", "El servidor no listó modelos. Escriba el nombre.")
                                else if (model.isBlank() && it.size == 1) model = it[0]
                            }, onError = { error = it })
                        }
                    },
                ) { Text(if (a.job != null) tr("Aguarde…", "Please wait…", "Espere…") else tr("Listar modelos", "List models", "Listar modelos")) }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = model.isNotBlank() && (!provider.needsKey || key.isNotBlank() || stored != null),
                onClick = {
                    checked { s ->
                        settings.save(provider, s, model, key.trim().ifEmpty { null })
                        a.configured = settings.configured
                        onClose()
                    }
                },
            ) { Text(tr("Salvar", "Save", "Guardar")) }
        },
        dismissButton = {
            Row {
                if (stored != null) TextButton(onClick = { checked { s -> settings.save(provider, s, model, ""); a.configured = settings.configured; onClose() } }) { Text(tr("Apagar chave", "Delete key", "Borrar clave")) }
                TextButton(onClick = onClose) { Text(tr("Cancelar", "Cancel", "Cancelar")) }
            }
        },
    )
}
