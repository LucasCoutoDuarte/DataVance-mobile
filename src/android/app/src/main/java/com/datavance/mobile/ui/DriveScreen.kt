package com.datavance.mobile.ui

import com.datavance.mobile.core.tr
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.datavance.mobile.core.Analysis
import com.datavance.mobile.core.SavedAnalysis
import com.datavance.mobile.drive.DriveController
import com.datavance.mobile.drive.DriveFile
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

@Composable
fun DriveScreen(drive: DriveController, onOpen: (Analysis) -> Unit, modifier: Modifier = Modifier) {
    var deleting by remember { mutableStateOf<DriveFile?>(null) }
    LaunchedEffect(Unit) { if (drive.email != null && drive.files == null) drive.refresh() }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (drive.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        SectionCard(tr("Conta do Google", "Google account", "Cuenta de Google")) {
            val email = drive.email
            Text(
                email?.let { tr("Conectado como $it", "Connected as $it", "Conectado como $it") }
                    ?: tr("Conecte sua conta para guardar as análises no seu Google Drive. O DataVance só acessa os arquivos que ele mesmo criar.", "Connect your account to keep the analyses in your Google Drive. DataVance only accesses the files it creates.", "Conecte su cuenta para guardar los análisis en su Google Drive. DataVance solo accede a los archivos que él mismo crea."),
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(12.dp))
            if (email == null) {
                Button(onClick = { drive.connect() }, enabled = !drive.busy, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Text(tr("Entrar com o Google", "Sign in with Google", "Entrar con Google"))
                }
            } else {
                OutlinedButton(onClick = { drive.disconnect() }, enabled = !drive.busy) { Text(tr("Sair desta conta", "Sign out of this account", "Salir de esta cuenta")) }
            }
        }

        if (drive.email != null) {
            SectionCard(
                tr("Análises salvas", "Saved analyses", "Análisis guardados"),
                action = {
                    IconButton(onClick = { drive.refresh() }, enabled = !drive.busy) {
                        Icon(Icons.Outlined.Refresh, contentDescription = tr("Atualizar lista", "Refresh the list", "Actualizar la lista"))
                    }
                },
            ) {
                val files = drive.files
                when {
                    files == null -> Text(if (drive.busy) tr("Carregando…", "Loading…", "Cargando…") else tr("Toque em atualizar para carregar a lista.", "Tap refresh to load the list.", "Toque actualizar para cargar la lista."))
                    files.isEmpty() -> Text(tr("Nenhuma análise salva ainda. Depois de calcular, toque em \"Salvar no Google Drive\".", "No saved analyses yet. After calculating, tap \"Save to Google Drive\".", "Aún no hay análisis guardados. Después de calcular, toque \"Guardar en Google Drive\"."))
                    else -> Column {
                        files.forEachIndexed { i, f ->
                            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                            val name = f.name.removeSuffix(".txt")
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(
                                    Modifier.weight(1f).clickable(enabled = !drive.busy, onClickLabel = tr("Abrir", "Open", "Abrir")) { drive.open(f, onOpen) }
                                        .padding(vertical = 12.dp),
                                ) {
                                    Text(name, style = MaterialTheme.typography.bodyLarge)
                                    Text(localDate(f.modified), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { deleting = f }, enabled = !drive.busy) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = tr("Excluir $name", "Delete $name", "Eliminar $name"), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    deleting?.let { f -> DeleteDialog(f, onDismiss = { deleting = null }) { deleting = null; drive.delete(f) } }
}

@Composable
private fun DeleteDialog(file: DriveFile, onDismiss: () -> Unit, onDelete: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Excluir análise?", "Delete analysis?", "¿Eliminar análisis?")) },
        text = {
            Text(
                "\"${file.name.removeSuffix(".txt")}\" " + tr(
                    "vai para a lixeira do seu Google Drive. Você pode recuperá-la por lá em até 30 dias.",
                    "goes to the trash of your Google Drive. You can recover it there for up to 30 days.",
                    "irá a la papelera de su Google Drive. Puede recuperarlo allí durante un máximo de 30 días.",
                ),
            )
        },
        confirmButton = { TextButton(onClick = onDelete) { Text(tr("Excluir", "Delete", "Eliminar"), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancelar", "Cancel", "Cancelar")) } },
    )
}

/** Button shown under a result; asks for a name and saves (connecting the account first when needed). */
@Composable
fun SaveToDriveButton(saved: SavedAnalysis?, kind: String, drive: DriveController) {
    if (saved == null) return
    var title by remember(saved) { mutableStateOf<String?>(null) }

    OutlinedButton(
        onClick = { title = "$kind ${LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd-MM-yyyy HH'h'mm"))}" },
        enabled = !drive.busy,
        modifier = Modifier.fillMaxWidth().height(52.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.CloudUpload, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(if (drive.busy) tr("Aguarde…", "Please wait…", "Espere…") else tr("Salvar no Google Drive", "Save to Google Drive", "Guardar en Google Drive"))
        }
    }

    title?.let { current ->
        AlertDialog(
            onDismissRequest = { title = null },
            title = { Text(tr("Salvar no Google Drive", "Save to Google Drive", "Guardar en Google Drive")) },
            text = {
                OutlinedTextField(current, { title = it.take(120) }, label = { Text(tr("Nome da análise", "Name of the analysis", "Nombre del análisis")) }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = { title = null; drive.save(current.trim(), saved) }, enabled = current.isNotBlank()) { Text(tr("Salvar", "Save", "Guardar")) }
            },
            dismissButton = { TextButton(onClick = { title = null }) { Text(tr("Cancelar", "Cancel", "Cancelar")) } },
        )
    }
}

private fun localDate(iso: String): String = try {
    Instant.parse(iso).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))
} catch (e: DateTimeParseException) {
    ""
}
