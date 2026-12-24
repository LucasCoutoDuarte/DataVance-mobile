package com.datavance.mobile.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The small Markdown of the manual, also used for the answers of the assistant: headings, lists, quotes, bold and tables indented by 4 spaces. */
@Composable
fun Markdown(text: String) {
    val lines = text.trim('\n').lines()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            if (isTable(line)) {
                val from = i
                while (i < lines.size && isTable(lines[i])) i++
                TableText(lines.subList(from, i).map { it.removePrefix("    ").replace('\t', ' ') })
                continue
            }
            i++
            val item = Regex("^\\s*([-*]|\\d+\\.) +(.*)").find(line)
            when {
                line.isBlank() -> {}
                line.startsWith("#") -> Text(bold(line.trimStart('#').trim()), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
                line.startsWith("> ") -> Surface(color = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer, shape = MaterialTheme.shapes.small) {
                    Text(bold(line.drop(2)), Modifier.fillMaxWidth().padding(10.dp), style = MaterialTheme.typography.bodyMedium)
                }
                item != null -> Row {
                    val mark = item.groupValues[1]
                    Text(if (mark.first().isDigit()) mark else "•", Modifier.width(24.dp), style = MaterialTheme.typography.bodyMedium)
                    Text(bold(item.groupValues[2]), style = MaterialTheme.typography.bodyMedium)
                }
                else -> Text(bold(line), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

private fun isTable(line: String) = line.startsWith("    ") && line.isNotBlank() || line.startsWith("|")

@Composable
private fun TableText(lines: List<String>) {
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
        Text(
            lines.joinToString("\n"), fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 17.sp, softWrap = false,
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(10.dp),
        )
    }
}

internal fun bold(s: String): AnnotatedString = buildAnnotatedString {
    s.split("**").let { parts ->
        parts.forEachIndexed { i, p ->
            // Without its pair, the mark stays as it was written
            if (i % 2 == 1 && i < parts.lastIndex) withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(p) }
            else append(if (i % 2 == 1) "**$p" else p)
        }
    }
}
