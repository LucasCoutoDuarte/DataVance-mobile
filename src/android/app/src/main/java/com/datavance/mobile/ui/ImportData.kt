package com.datavance.mobile.ui

import com.datavance.mobile.core.tr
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

/** What the screen needs from the file: the chosen columns, or an X and a Y column. */
enum class ImportKind { Table, Pairs }

private const val XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

/** Opens the phone's file picker (which also lists Google Drive), then lets the user choose sheet and columns. */
@Composable
fun ImportButton(kind: ImportKind, onError: (String) -> Unit, onImport: (text: String) -> Unit) {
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
                onError(e.message ?: tr("Não foi possível abrir o arquivo.", "The file could not be opened.", "No fue posible abrir el archivo."))
            } catch (e: OutOfMemoryError) {
                onError(tr("O arquivo é grande demais para a memória do celular.", "The file is too large for the memory of the phone.", "El archivo es demasiado grande para la memoria del teléfono."))
            } catch (e: Exception) {
                onError(tr("Não foi possível abrir o arquivo. Se ele estiver na nuvem, baixe-o no celular e tente de novo.", "The file could not be opened. If it is in the cloud, download it to the phone and try again.", "No fue posible abrir el archivo. Si está en la nube, descárguelo en el teléfono e intente de nuevo."))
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
        Text(tr("Abrir arquivo (Excel, CSV ou TXT)", "Open file (Excel, CSV or TXT)", "Abrir archivo (Excel, CSV o TXT)"))
    }

    sheets?.let { list ->
        ImportDialog(kind, list, onDismiss = { sheets = null }) { text ->
            sheets = null
            onImport(text)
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
private fun ImportDialog(kind: ImportKind, sheets: List<Sheet>, onDismiss: () -> Unit, onImport: (String) -> Unit) {
    var sheet by remember { mutableStateOf(sheets.first()) }
    val numeric = sheet.numericColumns
    var chosen by remember(sheet) {
        mutableStateOf(
            when (kind) {
                ImportKind.Table -> (0 until sheet.columns).toList()
                ImportKind.Pairs -> numeric.take(2)
            },
        )
    }
    val ready = when (kind) {
        ImportKind.Table -> chosen.isNotEmpty()
        ImportKind.Pairs -> chosen.size == 2
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Importar dados", "Import data", "Importar datos")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (sheets.size > 1) {
                    Text(tr("Planilha", "Sheet", "Hoja"), style = MaterialTheme.typography.labelLarge)
                    ChipChoice(sheets, sheet, { it.name }) { sheet = it }
                }
                when {
                    kind == ImportKind.Table -> {
                        Text(tr("Colunas a usar", "Columns to use", "Columnas a usar"), style = MaterialTheme.typography.labelLarge)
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
                    numeric.size < 2 ->
                        Text(tr("Não encontrei colunas numéricas suficientes. Deixe um só cabeçalho no topo e números abaixo dele.", "Not enough numeric columns found. Keep a single header on top and numbers below it.", "No encontré suficientes columnas numéricas. Deje un solo encabezado arriba y números debajo."))
                    else -> {
                        Text(tr("X (dose, época…)", "X (rate, time…)", "X (dosis, época…)"), style = MaterialTheme.typography.labelLarge)
                        ChipChoice(numeric, chosen[0], sheet::columnName) { chosen = listOf(it, chosen[1]) }
                        Text(tr("Y (resposta)", "Y (response)", "Y (respuesta)"), style = MaterialTheme.typography.labelLarge)
                        ChipChoice(numeric, chosen[1], sheet::columnName) { chosen = listOf(chosen[0], it) }
                    }
                }
                if (chosen.isNotEmpty()) {
                    Text(tr("Prévia (${sheet.dataRows.size} linhas de dados)", "Preview (${sheet.dataRows.size} rows of data)", "Vista previa (${sheet.dataRows.size} filas de datos)"), style = MaterialTheme.typography.labelLarge)
                    DataTable(chosen.map(sheet::columnName), sheet.dataRows.take(4).map { r -> chosen.map { r[it] } })
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = ready,
                onClick = {
                    when (kind) {
                        ImportKind.Table -> onImport(sheet.toText(chosen))
                        ImportKind.Pairs -> onImport(sheet.pairsText(chosen[0], chosen[1]))
                    }
                },
            ) { Text(tr("Importar", "Import", "Importar")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancelar", "Cancel", "Cancelar")) } },
    )
}
