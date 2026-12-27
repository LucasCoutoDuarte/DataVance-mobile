package com.datavance.mobile.ai

import com.datavance.mobile.core.Prompt
import com.datavance.mobile.core.tr
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URISyntaxException
import java.net.URL

class AiException(message: String) : Exception(message)

/** A server that speaks the OpenAI protocol. */
class Provider(val id: String, val name: String, val url: String, val needsKey: Boolean) {
    companion object {
        val all = listOf(
            Provider("lmstudio", "LM Studio", "http://192.168.0.10:1234/v1", false),
            Provider("ollama", "Ollama", "http://192.168.0.10:11434/v1", false),
            Provider("llamacpp", "llama.cpp", "http://192.168.0.10:8080/v1", false),
            Provider("openai", "OpenAI", "https://api.openai.com/v1", true),
            Provider("gemini", "Google Gemini", "https://generativelanguage.googleapis.com/v1beta/openai", true),
            Provider("groq", "Groq", "https://api.groq.com/openai/v1", true),
            Provider("deepseek", "DeepSeek", "https://api.deepseek.com/v1", true),
            Provider("openrouter", "OpenRouter", "https://openrouter.ai/api/v1", true),
            Provider("custom", "Outro / Other / Otro", "https://", false),
        )
    }
}

/** The address of a server, checked before anything is sent to it. */
class Server private constructor(val url: String, val host: String, val local: Boolean) {
    val encrypted: Boolean get() = url.startsWith("https:", ignoreCase = true)

    /** The server runs on this phone: nothing goes over a network. */
    val onPhone: Boolean get() = host == "localhost" || host == "[::1]" || local && host.startsWith("127.")

    companion object {
        fun of(address: String): Server {
            val clean = address.trim().trimEnd('/')
            val uri = try {
                URI(clean)
            } catch (e: URISyntaxException) {
                null
            }
            val host = uri?.host?.lowercase().orEmpty()
            if (host.isEmpty() || uri?.scheme !in setOf("http", "https") || uri?.userInfo != null || uri?.query != null)
                throw AiException(tr("Endereço do servidor inválido. Exemplo: http://192.168.0.10:1234/v1", "Invalid server address. Example: http://192.168.0.10:1234/v1", "Dirección del servidor inválida. Ejemplo: http://192.168.0.10:1234/v1"))
            val local = isLocal(host)
            if (uri?.scheme == "http" && !local)
                throw AiException(tr("Servidor da internet precisa de https, para o relatório e a chave não viajarem abertos.", "An internet server needs https, so that the report and the key do not travel in the open.", "Un servidor de internet necesita https, para que el informe y la clave no viajen abiertos."))
            return Server(clean, host, local)
        }

        /** This phone or a computer of the local network. */
        internal fun isLocal(host: String): Boolean {
            if (host == "localhost" || host.endsWith(".local") || host == "[::1]") return true
            val ip = host.split('.').map { it.toIntOrNull() ?: -1 }
            if (ip.size != 4 || ip.any { it !in 0..255 }) return false
            return ip[0] == 127 || ip[0] == 10 || ip[0] == 192 && ip[1] == 168 || ip[0] == 172 && ip[1] in 16..31
        }
    }
}

/** Blocking calls; [onOpen] receives each connection, so that a cancellation can close it. */
class AiClient(private val server: Server, private val key: String?, private val onOpen: (HttpURLConnection) -> Unit = {}) {

    fun models(): List<String> {
        val (code, body) = request("GET", "/models", null)
        if (code != 200) throw failure(code, body)
        val data = json(body).optJSONArray("data") ?: return emptyList()
        return (0 until data.length()).mapNotNull { data.optJSONObject(it)?.optString("id")?.removePrefix("models/")?.ifEmpty { null } }.sorted()
    }

    fun ask(model: String, prompt: Prompt): String {
        val body = JSONObject().put("model", model).put("stream", false).put("temperature", 0.2).put("max_tokens", MAX_TOKENS).put(
            "messages",
            JSONArray().put(JSONObject().put("role", "system").put("content", prompt.system)).put(JSONObject().put("role", "user").put("content", prompt.user)),
        )
        var (code, text) = request("POST", "/chat/completions", body)
        if (code == 400 && ("max_tokens" in text || "temperature" in text)) {
            // Newer OpenAI models renamed the limit and only take the default temperature
            body.remove("temperature")
            body.remove("max_tokens")
            body.put("max_completion_tokens", MAX_TOKENS * 4)
            request("POST", "/chat/completions", body).let { code = it.first; text = it.second }
        }
        if (code != 200) throw failure(code, text)
        val choice = json(text).optJSONArray("choices")?.optJSONObject(0)
        val answer = choice?.optJSONObject("message")?.takeIf { !it.isNull("content") }?.optString("content").orEmpty()
            .replace(Regex("(?s)<think>.*?</think>"), "").trim()
        if (answer.isEmpty()) throw AiException(tr("O modelo respondeu sem texto. Tente de novo ou escolha outro modelo.", "The model answered without text. Try again or choose another model.", "El modelo respondió sin texto. Intente de nuevo o elija otro modelo."))
        return if (choice?.optString("finish_reason") == "length") "$answer\n\n> " + tr("A resposta foi cortada no limite de tamanho.", "The answer was cut at the size limit.", "La respuesta se cortó en el límite de tamaño.") else answer
    }

    private fun request(method: String, path: String, body: JSONObject?): Pair<Int, String> {
        val c = URL(server.url + path).openConnection() as HttpURLConnection
        onOpen(c)
        try {
            c.requestMethod = method
            c.instanceFollowRedirects = false      // the key must not go to another server
            c.connectTimeout = 15_000
            c.readTimeout = 180_000
            if (!key.isNullOrEmpty()) c.setRequestProperty("Authorization", "Bearer $key")
            if (body != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                c.outputStream.use { it.write(body.toString().toByteArray()) }
            }
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            return code to (stream?.use(::readText) ?: "")
        } catch (e: IOException) {
            throw AiException(
                if (server.local) tr("Não consegui falar com ${server.host}. O celular está na mesma rede Wi-Fi do computador e o servidor aceita a rede local?", "Could not reach ${server.host}. Is the phone on the same Wi-Fi network as the computer, and does the server accept the local network?", "No pude comunicarme con ${server.host}. ¿El teléfono está en la misma red Wi-Fi que la computadora y el servidor acepta la red local?")
                else tr("Sem resposta de ${server.host}. Verifique a internet.", "No answer from ${server.host}. Check the internet.", "Sin respuesta de ${server.host}. Verifique internet."),
            )
        } finally {
            c.disconnect()
        }
    }

    private fun readText(input: InputStream): String {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        while (true) {
            val n = input.read(buf)
            if (n < 0) return out.toString("UTF-8")
            if (out.size() + n > MAX_ANSWER) throw AiException(tr("A resposta do servidor é grande demais.", "The answer of the server is too large.", "La respuesta del servidor es demasiado grande."))
            out.write(buf, 0, n)
        }
    }

    private fun json(text: String) = try {
        JSONObject(text)
    } catch (e: JSONException) {
        throw AiException(tr("O servidor não respondeu no formato esperado. Confira o endereço.", "The server did not answer in the expected format. Check the address.", "El servidor no respondió en el formato esperado. Verifique la dirección."))
    }

    private fun failure(code: Int, body: String): AiException {
        val detail = try {
            JSONObject(body).let { o -> o.optJSONObject("error")?.optString("message") ?: o.optString("error") }.take(300)
        } catch (e: JSONException) {
            ""
        }
        val text = when (code) {
            401, 403 -> tr("O servidor recusou a chave de API.", "The server refused the API key.", "El servidor rechazó la clave de API.")
            404 -> tr("Endereço ou modelo não encontrado.", "Address or model not found.", "Dirección o modelo no encontrado.")
            429 -> tr("Limite de uso atingido no provedor.", "Usage limit reached at the provider.", "Límite de uso alcanzado en el proveedor.")
            else -> tr("O servidor respondeu com o erro $code.", "The server answered with error $code.", "El servidor respondió con el error $code.")
        }
        return AiException(if (detail.isBlank()) text else "$text\n$detail")
    }

    private companion object {
        const val MAX_TOKENS = 1500
        const val MAX_ANSWER = 4 * 1024 * 1024
    }
}
