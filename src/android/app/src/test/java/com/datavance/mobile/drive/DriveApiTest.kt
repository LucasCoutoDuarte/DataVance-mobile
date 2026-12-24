package com.datavance.mobile.drive

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.URLDecoder
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread

/** Runs [DriveApi] against a local HTTP server that plays the part of Google Drive. */
class DriveApiTest {
    private class Request(val line: String, val headers: Map<String, String>, val body: String)

    private val server = ServerSocket(0, 10, InetAddress.getLoopbackAddress())
    private val seen = CopyOnWriteArrayList<Request>()
    private var reply: (Request) -> Pair<Int, String> = { 200 to "{}" }
    private val api = DriveApi("tok", "http://127.0.0.1:${server.localPort}")

    init {
        thread(isDaemon = true) {
            while (!server.isClosed) {
                val s = try { server.accept() } catch (e: Exception) { break }
                s.use {
                    val input = it.getInputStream()
                    val line = readLine(input)
                    val headers = generateSequence { readLine(input).ifEmpty { null } }
                        .associate { h -> h.substringBefore(':').lowercase() to h.substringAfter(':').trim() }
                    val body = ByteArray(headers["content-length"]?.toInt() ?: 0)
                    var n = 0
                    while (n < body.size) n += input.read(body, n, body.size - n)
                    val r = Request(URLDecoder.decode(line, "UTF-8"), headers, body.toString(Charsets.UTF_8))
                    seen += r
                    val (code, text) = reply(r)
                    val bytes = text.toByteArray()
                    it.getOutputStream().run {
                        write("HTTP/1.1 $code X\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n".toByteArray())
                        write(bytes)
                        flush()
                    }
                }
            }
        }
    }

    private fun readLine(i: InputStream): String {
        val sb = StringBuilder()
        while (true) {
            val c = i.read()
            if (c < 0 || c == '\n'.code) return sb.toString().trimEnd('\r')
            sb.append(c.toChar())
        }
    }

    @After
    fun stop() = server.close()

    @Test
    fun firstSaveCreatesTheFolderAndUploadsUtf8() {
        reply = { r ->
            when {
                r.line.startsWith("GET") -> 200 to """{"files":[]}"""
                r.line.contains("/upload/") -> 200 to """{"id":"f1","name":"Análise.txt","modifiedTime":"2026-12-23T12:00:00.000Z"}"""
                else -> 200 to """{"id":"folder1"}"""
            }
        }
        assertEquals("f1", api.save("Análise.txt", "Resíduo – ção").id)
        assertEquals(3, seen.size)
        assertTrue(seen.all { it.headers["authorization"] == "Bearer tok" })
        assertTrue(seen[1].body.contains("application/vnd.google-apps.folder"))
        assertTrue(seen[2].body.contains("\"parents\":[\"folder1\"]"))
        assertTrue(seen[2].body.contains("Resíduo – ção"))
        assertTrue("the file name must not travel in the URL", !seen[2].line.contains("Análise"))
    }

    @Test
    fun existingFolderIsReused() {
        reply = { r ->
            if (r.line.startsWith("GET")) 200 to """{"files":[{"id":"old","name":"DataVance"}]}"""
            else 200 to """{"id":"f2","name":"a.txt"}"""
        }
        api.save("a.txt", "x")
        assertEquals(2, seen.size)
        assertTrue(seen[1].body.contains("\"parents\":[\"old\"]"))
    }

    @Test
    fun listFollowsPages() {
        reply = { r ->
            if (r.line.contains("pageToken=p2")) 200 to """{"files":[{"id":"b","name":"b.txt"}]}"""
            else 200 to """{"nextPageToken":"p2","files":[{"id":"a","name":"a.txt"}]}"""
        }
        assertEquals(listOf("a", "b"), api.list().map { it.id })
        assertTrue(seen[0].line.contains("value='analysis'"))
    }

    @Test
    fun deletingMovesToTheTrash() {
        reply = { 200 to """{"id":"a1"}""" }
        api.trash("a1")
        assertTrue(seen[0].line.startsWith("POST /drive/v3/files/a1?"))
        assertEquals("PATCH", seen[0].headers["x-http-method-override"])
        assertEquals("""{"trashed":true}""", seen[0].body)
        reply = { 404 to "" }
        api.trash("gone")
        reply = { 503 to "" }
        try {
            api.trash("a1")
            throw AssertionError("sem erro")
        } catch (e: DriveException) {
            assertEquals(503, e.code)
        }
    }

    @Test
    fun errorsBecomeReadableMessages() {
        reply = { 403 to """{"error":{"code":403,"errors":[{"reason":"accessNotConfigured"}]}}""" }
        assertTrue(failure().message!!.contains("não está ativada"))
        reply = { 401 to "" }
        assertEquals(401, failure().code)
        reply = { 503 to "<html>" }
        assertTrue(failure().message!!.contains("indisponível"))
    }

    private fun failure(): DriveException = try {
        api.list()
        throw AssertionError("sem erro")
    } catch (e: DriveException) {
        e
    }
}
