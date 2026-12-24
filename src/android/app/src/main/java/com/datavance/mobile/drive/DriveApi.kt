package com.datavance.mobile.drive

import com.datavance.mobile.core.tr
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

data class DriveFile(val id: String, val name: String, val modified: String)

/** [code] is the HTTP status; [message] is ready to be shown to the user. */
class DriveException(val code: Int, message: String) : IOException(message)

/**
 * The few Google Drive v3 calls the app needs. Blocking: call it outside the main thread.
 * With the drive.file scope only files created by this app are visible to it.
 */
class DriveApi(private val token: String, private val base: String = "https://www.googleapis.com") {

    fun email(): String =
        JSONObject(request("GET", "/drive/v3/about?fields=" + enc("user(emailAddress)"))).getJSONObject("user").getString("emailAddress")

    /** Saved analyses, most recent first. */
    fun list(): List<DriveFile> = query(tagged("analysis"))

    fun download(id: String): String = request("GET", "/drive/v3/files/${enc(id)}?alt=media")

    fun save(name: String, text: String): DriveFile {
        val meta = JSONObject()
            .put("name", name)
            .put("mimeType", "text/plain")
            .put("parents", JSONArray().put(folderId()))
            .put("appProperties", JSONObject().put(TAG, "analysis"))
        val boundary = "datavance-" + UUID.randomUUID()
        val body = "--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$meta\r\n" +
            "--$boundary\r\nContent-Type: text/plain; charset=UTF-8\r\n\r\n$text\r\n--$boundary--\r\n"
        val o = JSONObject(request("POST", "/upload/drive/v3/files?uploadType=multipart&fields=" + enc(FIELDS), "multipart/related; boundary=$boundary", body))
        return file(o)
    }

    /** Moves the file to Drive's trash, where the user can still recover it. A file that is already gone is fine. */
    fun trash(id: String) {
        try {
            request("POST", "/drive/v3/files/${enc(id)}?fields=id", "application/json; charset=UTF-8", """{"trashed":true}""", override = "PATCH")
        } catch (e: DriveException) {
            if (e.code != 404) throw e
        }
    }

    private fun folderId(): String {
        query(tagged("folder")).firstOrNull()?.let { return it.id }
        val meta = JSONObject()
            .put("name", "DataVance")
            .put("mimeType", "application/vnd.google-apps.folder")
            .put("appProperties", JSONObject().put(TAG, "folder"))
        return JSONObject(request("POST", "/drive/v3/files?fields=id", "application/json; charset=UTF-8", meta.toString())).getString("id")
    }

    private fun tagged(value: String) = "appProperties has { key='$TAG' and value='$value' } and trashed = false"

    private fun query(q: String): List<DriveFile> {
        val out = mutableListOf<DriveFile>()
        var page: String? = null
        do {
            val o = JSONObject(
                request(
                    "GET",
                    "/drive/v3/files?pageSize=100&orderBy=" + enc("modifiedTime desc") + "&q=" + enc(q) +
                        "&fields=" + enc("nextPageToken,files($FIELDS)") + (page?.let { "&pageToken=" + enc(it) } ?: ""),
                ),
            )
            val files = o.getJSONArray("files")
            for (i in 0 until files.length()) out += file(files.getJSONObject(i))
            page = o.optString("nextPageToken").ifEmpty { null }
        } while (page != null)
        return out
    }

    private fun file(o: JSONObject) = DriveFile(o.getString("id"), o.getString("name"), o.optString("modifiedTime"))

    private fun request(method: String, path: String, contentType: String? = null, body: String? = null, override: String? = null): String {
        val c = URL(base + path).openConnection() as HttpURLConnection
        try {
            c.requestMethod = method
            c.connectTimeout = 15_000
            c.readTimeout = 30_000
            c.setRequestProperty("Authorization", "Bearer $token")
            if (override != null) c.setRequestProperty("X-HTTP-Method-Override", override)     // HttpURLConnection has no PATCH in Java
            if (body != null) {
                val bytes = body.toByteArray(Charsets.UTF_8)
                c.doOutput = true
                c.setRequestProperty("Content-Type", contentType)
                c.setFixedLengthStreamingMode(bytes.size)
                c.outputStream.use { it.write(bytes) }
            }
            val code = c.responseCode
            if (code !in 200..299) throw failure(code, c.errorStream?.use { it.readBytes().toString(Charsets.UTF_8) }.orEmpty())
            return c.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
        } finally {
            c.disconnect()
        }
    }

    private fun failure(code: Int, body: String): DriveException {
        val reason = try {
            JSONObject(body).getJSONObject("error").optJSONArray("errors")?.optJSONObject(0)?.optString("reason").orEmpty()
        } catch (e: JSONException) {
            ""
        }
        val message = when {
            code == 401 -> tr("O acesso ao Google expirou. Conecte a conta de novo.", "Access to Google expired. Connect the account again.", "El acceso a Google venció. Conecte la cuenta de nuevo.")
            reason == "accessNotConfigured" -> tr("A API do Google Drive não está ativada no projeto do Google Cloud.", "The Google Drive API is not enabled in the Google Cloud project.", "La API de Google Drive no está activada en el proyecto de Google Cloud.")
            reason == "storageQuotaExceeded" -> tr("Seu Google Drive está sem espaço.", "Your Google Drive is out of space.", "Su Google Drive no tiene espacio.")
            code == 403 -> reason.ifEmpty { "403" }.let { tr("O Google Drive recusou o acesso ($it).", "Google Drive refused access ($it).", "Google Drive rechazó el acceso ($it).") }
            code == 404 -> tr("O arquivo não existe mais no Google Drive.", "The file no longer exists in Google Drive.", "El archivo ya no existe en Google Drive.")
            code == 429 || code >= 500 -> tr("O Google Drive está indisponível agora. Tente de novo em instantes.", "Google Drive is unavailable now. Try again in a moment.", "Google Drive no está disponible ahora. Intente de nuevo en unos instantes.")
            else -> tr("Erro do Google Drive ($code).", "Google Drive error ($code).", "Error de Google Drive ($code).")
        }
        return DriveException(code, message)
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private companion object {
        const val TAG = "datavance"
        const val FIELDS = "id,name,modifiedTime"
    }
}
