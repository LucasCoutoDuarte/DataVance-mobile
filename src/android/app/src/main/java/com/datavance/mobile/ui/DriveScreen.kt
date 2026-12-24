package com.datavance.mobile.ui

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
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

@Composable
fun DriveScreen(drive: DriveController, onOpen: (Analysis) -> Unit, modifier: Modifier = Modifier) {
    LaunchedEffect(Unit) { if (drive.email != null && drive.files == null) drive.refresh() }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (drive.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        SectionCard("Conta do Google") {
            val email = drive.email
            Text(
                email?.let { "Conectado como $it" }
                    ?: "Conecte sua conta para guardar as análises no seu Google Drive. O DataVance só acessa os arquivos que ele mesmo criar.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(12.dp))
            if (email == null) {
                Button(onClick = { drive.connect() }, enabled = !drive.busy, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Text("Entrar com o Google")
                }
            } else {
                OutlinedButton(onClick = { drive.disconnect() }, enabled = !drive.busy) { Text("Sair desta conta") }
            }
        }

        if (drive.email != null) {
            SectionCard(
                "Análises salvas",
                action = {
                    IconButton(onClick = { drive.refresh() }, enabled = !drive.busy) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Atualizar lista")
                    }
                },
            ) {
                val files = drive.files
                when {
                    files == null -> Text(if (drive.busy) "Carregando…" else "Toque em atualizar para carregar a lista.")
                    files.isEmpty() -> Text("Nenhuma análise salva ainda. Depois de calcular, toque em \"Salvar no Google Drive\".")
                    else -> Column {
                        files.forEachIndexed { i, f ->
                            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                            Column(
                                Modifier.fillMaxWidth().clickable(enabled = !drive.busy, onClickLabel = "Abrir") { drive.open(f, onOpen) }
                                    .padding(vertical = 12.dp),
                            ) {
                                Text(f.name.removeSuffix(".txt"), style = MaterialTheme.typography.bodyLarge)
                                Text(localDate(f.modified), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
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
            Text(if (drive.busy) "Aguarde…" else "Salvar no Google Drive")
        }
    }

    title?.let { current ->
        AlertDialog(
            onDismissRequest = { title = null },
            title = { Text("Salvar no Google Drive") },
            text = {
                OutlinedTextField(current, { title = it.take(120) }, label = { Text("Nome da análise") }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = { title = null; drive.save(current.trim(), saved) }, enabled = current.isNotBlank()) { Text("Salvar") }
            },
            dismissButton = { TextButton(onClick = { title = null }) { Text("Cancelar") } },
        )
    }
}

private fun localDate(iso: String): String = try {
    Instant.parse(iso).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))
} catch (e: DateTimeParseException) {
    ""
}
