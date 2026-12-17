package com.example.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun FormattedAiText(
    text: String,
    modifier: Modifier = Modifier,
    textColor: Color = MaterialTheme.colorScheme.onSurface
) {
    val lines = remember(text) {
        text.replace("\r\n", "\n").split("\n")
    }

    Column(modifier = modifier) {
        lines.forEachIndexed { index, rawLine ->
            val trimmed = rawLine.trim()
            when {
                trimmed.isEmpty() -> {
                    if (index > 0 && index < lines.lastIndex) {
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
                trimmed.all { it == '-' || it == '=' || it == '*' || it == '_' || it == '|' || it == ':' || it == ' ' } && trimmed.count { it == '-' || it == '=' || it == '*' || it == '_' } >= 3 -> {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                    )
                }
                trimmed.startsWith("```") -> {
                    // Skip raw markdown code fence markers
                }
                trimmed.startsWith("#") -> {
                    val level = trimmed.takeWhile { it == '#' }.length
                    val headingText = trimmed.drop(level).trim().stripMarkdownDelimiters()
                    if (headingText.isNotEmpty()) {
                        if (index > 0) Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = parseInlineMarkdown(headingText),
                            style = when (level) {
                                1 -> MaterialTheme.typography.titleLarge
                                2 -> MaterialTheme.typography.titleMedium
                                else -> MaterialTheme.typography.titleSmall
                            },
                            fontWeight = FontWeight.Bold,
                            color = ElectricCyan
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }
                trimmed.startsWith("|") && trimmed.indexOf('|', startIndex = 1) != -1 -> {
                    val cells = trimmed.split("|")
                        .map { it.trim().stripMarkdownDelimiters() }
                        .filter { it.isNotEmpty() && !it.all { ch -> ch == '-' || ch == ':' } }
                    if (cells.isNotEmpty()) {
                        Text(
                            text = parseInlineMarkdown(cells.joinToString("  •  ")),
                            style = MaterialTheme.typography.bodyLarge,
                            color = textColor,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
                trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("• ") -> {
                    val bulletContent = trimmed.drop(2).trim()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                    ) {
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            color = ElectricCyan
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = parseInlineMarkdown(bulletContent),
                            style = MaterialTheme.typography.bodyLarge,
                            color = textColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                else -> {
                    Text(
                        text = parseInlineMarkdown(trimmed),
                        style = MaterialTheme.typography.bodyLarge,
                        color = textColor,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
            }
        }
    }
}

fun stripMarkdownForPreview(text: String): String {
    return text.replace("\r\n", "\n")
        .lineSequence()
        .map { line ->
            val trimmed = line.trim()
            when {
                trimmed.startsWith("```") -> ""
                trimmed.all { it == '-' || it == '=' || it == '*' || it == '_' || it == '|' || it == ':' || it == ' ' } &&
                    trimmed.count { it == '-' || it == '=' || it == '*' || it == '_' } >= 3 -> ""
                trimmed.startsWith("#") -> trimmed.dropWhile { it == '#' }.trim()
                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> "• " + trimmed.drop(2).trim()
                else -> trimmed
            }
        }
        .filter { it.isNotBlank() }
        .joinToString(" ")
        .replace("**", "")
        .replace("__", "")
        .replace("`", "")
        .replace("|", " ")
        .replace(Regex("\\s+"), " ")
        .trim()
}

private fun String.stripMarkdownDelimiters(): String {
    return this.replace("**", "").replace("__", "").replace("#", "").trim()
}

private fun parseInlineMarkdown(input: String): AnnotatedString {
    return buildAnnotatedString {
        var i = 0
        val len = input.length
        while (i < len) {
            when {
                input.startsWith("**", i) -> {
                    val end = input.indexOf("**", i + 2)
                    if (end != -1) {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                            append(input.substring(i + 2, end))
                        }
                        i = end + 2
                    } else {
                        i += 2
                    }
                }
                input.startsWith("__", i) -> {
                    val end = input.indexOf("__", i + 2)
                    if (end != -1) {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                            append(input.substring(i + 2, end))
                        }
                        i = end + 2
                    } else {
                        i += 2
                    }
                }
                input[i] == '*' -> {
                    val end = input.indexOf('*', i + 1)
                    if (end != -1 && end > i + 1) {
                        withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                            append(input.substring(i + 1, end))
                        }
                        i = end + 1
                    } else {
                        i += 1
                    }
                }
                input[i] == '`' -> {
                    val end = input.indexOf('`', i + 1)
                    if (end != -1 && end > i + 1) {
                        withStyle(
                            SpanStyle(
                                fontFamily = JetBrainsMonoFontFamily,
                                color = ElectricCyan
                            )
                        ) {
                            append(input.substring(i + 1, end))
                        }
                        i = end + 1
                    } else {
                        i += 1
                    }
                }
                else -> {
                    append(input[i])
                    i++
                }
            }
        }
    }
}
