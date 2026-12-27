package com.datavance.mobile.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.datavance.mobile.core.CalcException
import com.datavance.mobile.core.Choice
import com.datavance.mobile.core.Engine
import com.datavance.mobile.core.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException

@Composable
fun SectionCard(
    title: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                action?.invoke()
            }
            Spacer(Modifier.padding(top = 8.dp))
            content()
        }
    }
}

@Composable
fun DataField(value: String, onChange: (String) -> Unit, label: String, placeholder: String, minLines: Int = 5) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        placeholder = { Text(placeholder, fontFamily = FontFamily.Monospace, fontSize = 13.sp) },
        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
        minLines = minLines,
        modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> ChipChoice(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { opt ->
            FilterChip(selected = opt == selected, onClick = { onSelect(opt) }, label = { Text(label(opt)) })
        }
    }
}

@Composable
fun ErrorBanner(message: String) {
    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
            Spacer(Modifier.width(8.dp))
            Text(message, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Small explanation under a table or chart. */
@Composable
fun Note(text: String) {
    if (text.isBlank()) return
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
}

/** A closed list of values: chips when they are few and short, a menu when they are many. */
@Composable
fun ChoiceField(choice: Choice, selected: String?, onSelect: (String) -> Unit) {
    val current = choice.values.firstOrNull { it.first == selected } ?: choice.values.first()
    if (choice.values.size <= 4) {
        Text(choice.label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp))
        ChipChoice(choice.values, current, { it.second }) { onSelect(it.first) }
        return
    }
    MenuField(choice.label, current.second, choice.values.map { it.second }, Modifier.padding(vertical = 4.dp)) { onSelect(choice.values[it].first) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MenuField(label: String, value: String, items: List<String>, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }, modifier = modifier) {
        OutlinedTextField(
            value = value, onValueChange = {}, readOnly = true, singleLine = true, label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = open) },
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            items.forEachIndexed { i, item -> DropdownMenuItem(text = { Text(item) }, onClick = { open = false; onSelect(i) }) }
        }
    }
}

/** Compact table, scrolls sideways when it does not fit the phone width. */
@Composable
fun DataTable(headers: List<String>, rows: List<List<String>>) {
    // Each column only as wide as its text, so that a whole ANOVA table fits the phone
    val all = rows + listOf(headers)
    val widths = headers.indices.map { i ->
        val longest = all.maxOf { it.getOrElse(i) { "" }.length }
        if (i == 0) (longest * 6 + 10).coerceIn(44, 110) else (longest * 7 + 9).coerceIn(28, 104)
    }
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        Column {
            if (headers.any { it.isNotBlank() }) {
                TableRow(headers, header = true, widths)
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }
            rows.forEach { TableRow(it, header = false, widths) }
        }
    }
}

@Composable
private fun TableRow(cells: List<String>, header: Boolean, widths: List<Int>) {
    Row(Modifier.padding(vertical = 6.dp)) {
        cells.forEachIndexed { i, c ->
            Text(
                c,
                modifier = Modifier.width((widths.getOrNull(i) ?: 60).dp).padding(start = if (i == 0) 0.dp else 6.dp),
                style = MaterialTheme.typography.bodySmall.copy(letterSpacing = 0.sp),
                fontWeight = if (header) FontWeight.SemiBold else FontWeight.Normal,
                fontFamily = if (i == 0 || header) FontFamily.Default else FontFamily.Monospace,
                textAlign = if (i == 0) TextAlign.Start else TextAlign.End,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The full text report produced by the C++ core, as on the desktop, shared as text or as a Word document. */
@Composable
fun ReportCard(report: String, subject: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var expanded by remember { mutableStateOf(false) }
    var working by remember { mutableStateOf(false) }
    SectionCard(title = tr("Relatório completo", "Full report", "Informe completo")) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                enabled = !working,
                onClick = {
                    working = true
                    scope.launch {
                        try {
                            val bytes = withContext(Dispatchers.Default) { Engine.docx(report) }
                            shareFile(context, bytes, fileName(subject) + ".docx", DOCX)
                        } catch (e: CalcException) {
                            Toast.makeText(context, e.message, Toast.LENGTH_LONG).show()
                        } catch (e: IOException) {
                            Toast.makeText(context, tr("Não foi possível criar o arquivo.", "The file could not be created.", "No fue posible crear el archivo."), Toast.LENGTH_LONG).show()
                        } finally {
                            working = false
                        }
                    }
                },
            ) { Text("Word") }
            OutlinedButton(onClick = { shareText(context, subject, report) }) { Text(tr("Texto", "Text", "Texto")) }
        }
        Spacer(Modifier.padding(top = 4.dp))
        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
            Text(
                report,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                maxLines = if (expanded) Int.MAX_VALUE else 14,
                overflow = TextOverflow.Ellipsis,
                softWrap = false,
                modifier = Modifier.horizontalScroll(rememberScrollState()).padding(10.dp),
            )
        }
        TextButton(onClick = { expanded = !expanded }) {
            Text(if (expanded) tr("Recolher", "Collapse", "Contraer") else tr("Ver relatório inteiro", "See the whole report", "Ver el informe entero"))
        }
    }
}

private const val DOCX = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"

private fun fileName(title: String) = "DataVance " + title.replace(Regex("[^\\p{L}\\p{N} ()-]"), " ").trim().take(60)

fun shareText(context: Context, subject: String, text: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(send, tr("Compartilhar", "Share", "Compartir")))
}

fun sharePng(context: Context, bitmap: Bitmap, name: String) {
    val out = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
    shareFile(context, out.toByteArray(), "$name.png", "image/png")
}

/** Reports and charts already shared; one of the last day may still be in use by the app that received it. */
fun cleanExports(context: Context) {
    val limit = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
    File(context.cacheDir, "exports").listFiles()?.forEach { if (it.lastModified() < limit) it.delete() }
}

fun shareFile(context: Context, bytes: ByteArray, name: String, mime: String) {
    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
    val file = File(dir, name)
    file.writeBytes(bytes)
    val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri(name, uri)        // lets the share sheet show a preview
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, tr("Compartilhar", "Share", "Compartir")))
}
