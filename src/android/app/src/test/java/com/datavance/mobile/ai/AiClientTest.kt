package com.datavance.mobile.ai

import com.datavance.mobile.core.Prompt
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

class AiClientTest {
    private class Request(val line: String, val headers: String, val body: String)

    /** Answers one request per item with (status, body) and returns what was received. */
    private fun serve(vararg answers: Pair<Int, String>, use: (Server) -> Unit): List<Request> {
        val seen = mutableListOf<Request>()
        ServerSocket(0, 5, InetAddress.getByName("127.0.0.1")).use { socket ->
            val worker = thread {
                answers.forEach { (code, body) -> socket.accept().use { seen += answer(it, code, body) } }
            }
            use(Server.of("http://127.0.0.1:${socket.localPort}/v1"))
            worker.join(5_000)
        }
        return seen
    }

    private fun answer(s: Socket, code: Int, body: String): Request {
        val input = s.getInputStream()
        val head = StringBuilder()
        while (!head.endsWith("\r\n\r\n")) head.append(input.read().toChar())
        val length = Regex("(?i)content-length: (\\d+)").find(head)?.groupValues?.get(1)?.toInt() ?: 0
        val received = ByteArray(length).also { var n = 0; while (n < length) n += input.read(it, n, length - n) }
        val bytes = body.toByteArray()
        s.getOutputStream().apply {
            write("HTTP/1.1 $code X\r\nLocation: http://127.0.0.1:1/\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n".toByteArray())
            write(bytes)
            flush()
        }
        return Request(head.lines().first(), head.toString(), String(received))
    }

    private fun reply(text: String, end: String = "stop") =
        JSONObject().put("choices", org.json.JSONArray().put(JSONObject().put("finish_reason", end).put("message", JSONObject().put("content", text)))).toString()

    private val prompt = Prompt("Você é estatístico", "Relatório: média 12,5", 0)

    private fun error(block: () -> Unit) = try {
        block()
        throw AssertionError("no error")
    } catch (e: AiException) {
        e.message.orEmpty()
    }

    @Test
    fun sendsTheReportAndReadsTheAnswer() {
        val seen = serve(200 to reply("<think>hm</think>\nA média é 12,5.")) { assertEquals("A média é 12,5.", AiClient(it, "k1").ask("m", prompt)) }
        assertTrue(seen[0].line.startsWith("POST /v1/chat/completions"))
        assertTrue(seen[0].headers.contains("Authorization: Bearer k1"))
        val sent = JSONObject(seen[0].body)
        assertEquals("m", sent.getString("model"))
        assertEquals("Relatório: média 12,5", sent.getJSONArray("messages").getJSONObject(1).getString("content"))
    }

    @Test
    fun newerModelsGetTheOtherLimit() {
        val seen = serve(400 to """{"error":{"message":"Unsupported parameter: 'max_tokens'"}}""", 200 to reply("ok", "length")) {
            assertTrue(AiClient(it, null).ask("m", prompt).startsWith("ok\n\n> "))
        }
        assertFalse(JSONObject(seen[1].body).has("max_tokens"))
        assertTrue(JSONObject(seen[1].body).has("max_completion_tokens"))
        assertFalse(seen[0].headers.contains("Authorization"))
    }

    @Test
    fun failuresAreExplained() {
        serve(401 to """{"error":{"message":"bad key"}}""") { s -> assertTrue(error { AiClient(s, "x").models() }.contains("bad key")) }
        serve(302 to "") { s -> assertTrue(error { AiClient(s, "x").models() }.contains("302")) }
        serve(200 to "<html>") { s -> assertTrue(error { AiClient(s, null).models() }.contains("formato")) }
        serve(200 to reply("")) { s -> assertTrue(error { AiClient(s, null).ask("m", prompt) }.contains("sem texto")) }
        assertTrue(error { AiClient(Server.of("http://127.0.0.1:1/v1"), null).models() }.contains("Wi-Fi"))
    }

    @Test
    fun hugeAnswersAreRefused() {
        serve(200 to "x".repeat(5 * 1024 * 1024)) { s -> assertTrue(error { AiClient(s, null).models() }.contains("grande demais")) }
    }

    @Test
    fun openConnectionsAreRecognized() {
        fun flags(url: String) = Server.of(url).let { it.encrypted to it.onPhone }
        assertEquals(false to false, flags("http://192.168.0.10:1234/v1"))
        assertEquals(false to true, flags("http://127.0.0.1:1234/v1"))
        assertEquals(false to true, flags("http://localhost:1234/v1"))
        assertEquals(true to false, flags("https://127.example.com/v1"))
        assertEquals(true to false, flags("https://api.openai.com/v1"))
    }

    @Test
    fun modelsAreListedInOrder() {
        serve(200 to """{"data":[{"id":"models/z"},{"id":"a"}]}""") { assertEquals(listOf("a", "z"), AiClient(it, null).models()) }
    }
}
