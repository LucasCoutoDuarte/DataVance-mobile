package com.datavance.mobile.drive

import com.datavance.mobile.core.tr
import android.accounts.Account
import android.app.Activity
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.datavance.mobile.core.Analysis
import com.datavance.mobile.core.AnalysisFile
import com.datavance.mobile.core.CalcException
import com.datavance.mobile.core.SavedAnalysis
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.IOException

private const val DRIVE_FILE = "https://www.googleapis.com/auth/drive.file"

/** The user closed Google's screen: nothing to report. */
private class CanceledByUser : Exception()

/**
 * Google account and saved analyses. Access tokens are requested from Google Play services
 * whenever needed and never stored; only the connected e-mail is remembered on the phone.
 */
class DriveController(private val context: Context, private val scope: CoroutineScope) {
    private val prefs = context.getSharedPreferences("drive", Context.MODE_PRIVATE)
    private val client = Identity.getAuthorizationClient(context)
    private var pending: CompletableDeferred<ActivityResult>? = null
    internal var launchConsent: (IntentSenderRequest) -> Unit = {}

    var email by mutableStateOf(prefs.getString("email", null))
        private set
    var files by mutableStateOf<List<DriveFile>?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)

    fun connect() = run { withDrive { it.list() }.let { files = it } }

    fun refresh() = run { files = withDrive { it.list() } }

    fun save(title: String, saved: SavedAnalysis) = run {
        val text = AnalysisFile.encode(title, saved)
        val created = withDrive { it.save("$title.txt", text) }
        files = files?.let { listOf(created) + it }
        message = tr("Análise salva no Google Drive, na pasta DataVance.", "Analysis saved to Google Drive, in the DataVance folder.", "Análisis guardado en Google Drive, en la carpeta DataVance.")
    }

    fun open(file: DriveFile, onOpen: (Analysis) -> Unit) = run {
        onOpen(AnalysisFile.decode(withDrive { it.download(file.id) }))
    }

    fun delete(file: DriveFile) = run {
        withDrive { it.trash(file.id) }
        files = files?.filter { it.id != file.id }
        message = tr("Análise movida para a lixeira do Google Drive.", "Analysis moved to the Google Drive trash.", "Análisis movido a la papelera de Google Drive.")
    }

    /** Forgets the account on this phone; the files stay in Drive. */
    fun disconnect() {
        prefs.edit().remove("email").apply()
        email = null
        files = null
    }

    internal fun onConsentResult(result: ActivityResult) {
        pending?.complete(result)
        pending = null
    }

    private fun run(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: CanceledByUser) {
                // nothing to say
            } catch (e: CalcException) {
                message = e.message
            } catch (e: DriveException) {
                message = e.message
            } catch (e: ApiException) {
                message = explain(e)
            } catch (e: IOException) {
                message = tr("Sem conexão com o Google Drive. Verifique a internet.", "No connection to Google Drive. Check the internet.", "Sin conexión con Google Drive. Verifique internet.")
            } catch (e: Exception) {
                message = tr("Falha no Google Drive: ${e.message}", "Google Drive failure: ${e.message}", "Falla en Google Drive: ${e.message}")
            } finally {
                busy = false
            }
        }
    }

    /** Runs [call] with a valid token; a token rejected by Google is discarded and requested once more. */
    private suspend fun <T> withDrive(call: (DriveApi) -> T): T {
        val token = token()
        return try {
            callWith(token, call)
        } catch (e: DriveException) {
            if (e.code != 401) throw e
            client.clearToken(ClearTokenRequest.builder().setToken(token).build()).await()
            callWith(token(), call)
        }
    }

    private suspend fun <T> callWith(token: String, call: (DriveApi) -> T): T {
        val known = email
        val (account, value) = withContext(Dispatchers.IO) {
            val api = DriveApi(token)
            (known ?: api.email()) to call(api)
        }
        if (known == null) {
            prefs.edit().putString("email", account).apply()
            email = account
        }
        return value
    }

    private suspend fun token(): String {
        val request = AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(DRIVE_FILE)))
        val known = email
        if (known != null) request.setAccount(Account(known, "com.google"))
        else request.setPrompt(AuthorizationRequest.Prompt.SELECT_ACCOUNT)

        var result: AuthorizationResult = client.authorize(request.build()).await()
        if (result.hasResolution()) {
            val waiting = CompletableDeferred<ActivityResult>()
            pending = waiting
            launchConsent(IntentSenderRequest.Builder(result.pendingIntent!!.intentSender).build())
            val answer = waiting.await()
            // Google reports configuration errors in the intent even when the result is "canceled"
            if (answer.data == null && answer.resultCode != Activity.RESULT_OK) throw CanceledByUser()
            result = try {
                client.getAuthorizationResultFromIntent(answer.data)
            } catch (e: ApiException) {
                if (e.statusCode == CommonStatusCodes.CANCELED && !notRegistered(e)) throw CanceledByUser() else throw e
            }
        }
        if (DRIVE_FILE !in result.grantedScopes)
            throw CalcException(tr("Para salvar, marque a permissão do Google Drive na tela do Google.", "To save, check the Google Drive permission on the Google screen.", "Para guardar, marque el permiso de Google Drive en la pantalla de Google."))
        return result.accessToken ?: throw CalcException(tr("O Google não liberou o acesso. Tente de novo.", "Google did not grant access. Try again.", "Google no dio acceso. Intente de nuevo."))
    }

    private fun notRegistered(e: ApiException) =
        e.statusCode == CommonStatusCodes.DEVELOPER_ERROR || e.message.orEmpty().contains("28444")

    private fun explain(e: ApiException) = when {
        notRegistered(e) -> tr("Este app ainda não está registrado no Google Cloud (pacote e SHA-1). Veja o guia GOOGLE_DRIVE.md.", "This app is not registered in Google Cloud yet (package and SHA-1). See the GOOGLE_DRIVE.md guide.", "Esta app aún no está registrada en Google Cloud (paquete y SHA-1). Vea la guía GOOGLE_DRIVE.md.")
        e.statusCode == CommonStatusCodes.NETWORK_ERROR -> tr("Sem conexão com o Google. Verifique a internet.", "No connection to Google. Check the internet.", "Sin conexión con Google. Verifique internet.")
        else -> tr("O Google recusou o login (código ${e.statusCode}).", "Google refused the sign-in (code ${e.statusCode}).", "Google rechazó el inicio de sesión (código ${e.statusCode}).")
    }
}

@Composable
fun rememberDriveController(): DriveController {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val controller = remember { DriveController(context, scope) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { controller.onConsentResult(it) }
    SideEffect { controller.launchConsent = { launcher.launch(it) } }
    return controller
}
