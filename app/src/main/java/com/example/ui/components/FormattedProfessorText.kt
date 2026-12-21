package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.MonoFontFamily

@Composable
fun FormattedProfessorText(
    markdown: String,
    modifier: Modifier = Modifier,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    val lines = remember(markdown) { markdown.replace("\r\n", "\n").lines() }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        lines.forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty() || trimmed == "---" || trimmed == "***") {
                Spacer(modifier = Modifier.size(3.dp))
                return@forEach
            }

            val lower = trimmed.lowercase()
            when {
                // Heading lines
                trimmed.startsWith("### ") || trimmed.startsWith("## ") || trimmed.startsWith("# ") -> {
                    val clean = trimmed.removePrefix("### ").removePrefix("## ").removePrefix("# ")
                    Text(
                        text = parseInlineMarkdown(clean),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }

                // Highlight Examiner Trap callout
                lower.contains("examiner trap") || lower.contains("trap alert") ||
                    lower.contains("neet trap") || lower.startsWith("⚠") -> {
                    CalloutLine(
                        text = trimmed.removePrefix("- ").removePrefix("* "),
                        icon = Icons.Rounded.WarningAmber,
                        container = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f),
                        accent = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }

                // Highlight 10-Second Shortcut / Topper's Trick callout
                lower.contains("10-second") || lower.contains("10-sec") ||
                    lower.contains("topper's fast trick") || lower.contains("exam hall reflex") -> {
                    CalloutLine(
                        text = trimmed.removePrefix("- ").removePrefix("* "),
                        icon = Icons.Rounded.Bolt,
                        container = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f),
                        accent = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }

                // Highlight NCERT line-by-line anchors
                lower.startsWith("**ncert") || lower.startsWith("ncert anchor") || lower.startsWith("ncert ref") -> {
                    CalloutLine(
                        text = trimmed.removePrefix("- ").removePrefix("* "),
                        icon = Icons.AutoMirrored.Rounded.MenuBook,
                        container = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        accent = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }

                // Bullet points
                trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("• ") -> {
                    val bulletText = trimmed.drop(2).trim()
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 4.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(end = 8.dp),
                        )
                        Text(
                            text = parseInlineMarkdown(bulletText),
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.5.sp, lineHeight = 22.sp),
                            color = textColor,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                else -> {
                    Text(
                        text = parseInlineMarkdown(trimmed),
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.5.sp, lineHeight = 22.sp),
                        color = textColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun CalloutLine(
    text: String,
    icon: ImageVector,
    container: Color,
    accent: Color,
    contentColor: Color,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = container,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp).padding(top = 2.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = parseInlineMarkdown(text),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, lineHeight = 20.sp),
                color = contentColor,
            )
        }
    }
}

fun parseInlineMarkdown(input: String): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < input.length) {
        when {
            input.startsWith("**", i) -> {
                val end = input.indexOf("**", i + 2)
                if (end != -1) {
                    val segment = input.substring(i + 2, end)
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                    append(segment)
                    pop()
                    i = end + 2
                } else {
                    append(input[i])
                    i++
                }
            }

            input[i] == '`' -> {
                val end = input.indexOf('`', i + 1)
                if (end != -1) {
                    val segment = input.substring(i + 1, end)
                    pushStyle(
                        SpanStyle(
                            fontFamily = MonoFontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    )
                    append(segment)
                    pop()
                    i = end + 1
                } else {
                    append(input[i])
                    i++
                }
            }

            input[i] == '*' && (i + 1 < input.length && input[i + 1] != ' ') -> {
                val end = input.indexOf('*', i + 1)
                if (end != -1) {
                    val segment = input.substring(i + 1, end)
                    pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                    append(segment)
                    pop()
                    i = end + 1
                } else {
                    append(input[i])
                    i++
                }
            }

            else -> {
                append(input[i])
                i++
            }
        }
    }
}
