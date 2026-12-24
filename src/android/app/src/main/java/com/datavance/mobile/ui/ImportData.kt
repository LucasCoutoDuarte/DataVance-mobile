package com.datavance.mobile.ui

import android.content.ContentResolver
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.datavance.mobile.core.CalcException
import com.datavance.mobile.core.Sheet
import com.datavance.mobile.core.TableFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import java.io.InputStream

/** What the screen needs from the file: the whole table, one column of values, or an X and a Y column. */
enum class ImportKind { Table, Values, Pairs }

private const val XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

/** Opens the phone's file picker (which also lists Google Drive), then lets the user choose sheet and columns. */
@Composable
fun ImportButton(kind: ImportKind, onError: (String) -> Unit, onImport: (text: String, name: String) -> Unit) {
    val scope = rememberCoroutineScope()
    val resolver = LocalContext.current.contentResolver
    var busy by remember { mutableStateOf(false) }
    var sheets by remember { mutableStateOf<List<Sheet>?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            try {
                sheets = withContext(Dispatchers.IO) { open(resolver, uri).use { TableFile.read(it) } }
            } catch (e: CancellationException) {
                throw e
            } catch (e: CalcException) {
                onError(e.message ?: "Não foi possível abrir o arquivo.")
            } catch (e: Exception) {
                onError("Não foi possível abrir o arquivo. Se ele estiver na nuvem, baixe-o no celular e tente de novo.")
            } finally {
                busy = false
            }
        }
    }

    // File providers label .csv and .xlsx in many ways, so every file is offered and the content is checked
    OutlinedButton(onClick = { picker.launch(arrayOf("*/*")) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
        if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
        else Icon(Icons.Outlined.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Abrir arquivo (Excel, CSV ou TXT)")
    }

    sheets?.let { list ->
        ImportDialog(kind, list, onDismiss = { sheets = null }) { text, name ->
            sheets = null
            onImport(text, name)
        }
    }
}

/** Google Sheets files have no bytes of their own: Drive exports them as .xlsx on request. */
private fun open(resolver: ContentResolver, uri: Uri): InputStream =
    try {
        resolver.openInputStream(uri)
    } catch (e: FileNotFoundException) {
        resolver.openTypedAssetFileDescriptor(uri, XLSX, null)?.createInputStream()
    } ?: throw FileNotFoundException()

@Composable
private fun ImportDialog(kind: ImportKind, sheets: List<Sheet>, onDismiss: () -> Unit, onImport: (String, String) -> Unit) {
    var sheet by remember { mutableStateOf(sheets.first()) }
    val numeric = sheet.numericColumns
    var chosen by remember(sheet) {
        mutableStateOf(
            when (kind) {
                ImportKind.Table -> (0 until sheet.columns).toList()
                ImportKind.Values -> numeric.take(1)
                ImportKind.Pairs -> numeric.take(2)
            },
        )
    }
    val ready = when (kind) {
        ImportKind.Table -> chosen.size >= 2
        ImportKind.Values -> chosen.size == 1
        ImportKind.Pairs -> chosen.size == 2
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Importar dados") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (sheets.size > 1) {
                    Text("Planilha", style = MaterialTheme.typography.labelLarge)
                    ChipChoice(sheets, sheet, { it.name }) { sheet = it }
                }
                when {
                    kind == ImportKind.Table -> {
                        Text("Colunas a usar", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(sheet.columns) { i ->
                                FilterChip(
                                    selected = i in chosen,
                                    onClick = { chosen = if (i in chosen) chosen - i else (chosen + i).sorted() },
                                    label = { Text(sheet.columnName(i)) },
                                )
                            }
                        }
                    }
                    numeric.size < (if (kind == ImportKind.Pairs) 2 else 1) ->
                        Text("Não encontrei colunas numéricas suficientes. Deixe um só cabeçalho no topo e números abaixo dele.")
                    kind == ImportKind.Values -> {
                        Text("Coluna da variável", style = MaterialTheme.typography.labelLarge)
                        ChipChoice(numeric, chosen.first(), sheet::columnName) { chosen = listOf(it) }
                    }
                    else -> {
                        Text("X (dose, época…)", style = MaterialTheme.typography.labelLarge)
                        ChipChoice(numeric, chosen[0], sheet::columnName) { chosen = listOf(it, chosen[1]) }
                        Text("Y (resposta)", style = MaterialTheme.typography.labelLarge)
                        ChipChoice(numeric, chosen[1], sheet::columnName) { chosen = listOf(chosen[0], it) }
                    }
                }
                if (chosen.isNotEmpty()) {
                    Text("Prévia (${sheet.dataRows.size} linhas de dados)", style = MaterialTheme.typography.labelLarge)
                    DataTable(chosen.map(sheet::columnName), sheet.dataRows.take(4).map { r -> chosen.map { r[it] } }, firstColumnWidth = 90)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = ready,
                onClick = {
                    when (kind) {
                        ImportKind.Table -> onImport(sheet.toText(chosen), "")
                        ImportKind.Values -> onImport(sheet.toText(chosen, withHeader = false), if (sheet.hasHeader) sheet.columnName(chosen[0]) else "")
                        ImportKind.Pairs -> onImport(sheet.pairsText(chosen[0], chosen[1]), "")
                    }
                },
            ) { Text("Importar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
