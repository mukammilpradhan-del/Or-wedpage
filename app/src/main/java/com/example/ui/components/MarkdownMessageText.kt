package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AmiriFontFamily

@Composable
fun MarkdownMessageText(
    markdown: String,
    modifier: Modifier = Modifier
) {
    val blocks = remember(markdown) { parseMarkdownBlocks(markdown) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.Heading -> {
                    val style = when (block.level) {
                        1 -> MaterialTheme.typography.titleLarge
                        2 -> MaterialTheme.typography.titleMedium
                        else -> MaterialTheme.typography.titleSmall
                    }
                    Text(
                        text = block.annotated,
                        style = style.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                is MdBlock.Quote -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f))
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = block.annotated,
                            style = if (block.containsArabic) {
                                MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = AmiriFontFamily,
                                    fontSize = 18.sp,
                                    lineHeight = 30.sp,
                                    textDirection = TextDirection.Content
                                )
                            } else {
                                MaterialTheme.typography.bodyLarge.copy(
                                    fontStyle = FontStyle.Italic,
                                    lineHeight = 23.sp
                                )
                            },
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                is MdBlock.BulletItem -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(end = 8.dp, start = 2.dp)
                        )
                        Text(
                            text = block.annotated,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is MdBlock.NumberedItem -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "${block.number}.",
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.width(26.dp)
                        )
                        Text(
                            text = block.annotated,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is MdBlock.Paragraph -> {
                    Text(
                        text = block.annotated,
                        style = if (block.mostlyArabic) {
                            MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = AmiriFontFamily,
                                fontSize = 20.sp,
                                lineHeight = 34.sp,
                                textDirection = TextDirection.Rtl
                            )
                        } else {
                            MaterialTheme.typography.bodyLarge.copy(
                                textDirection = TextDirection.Content
                            )
                        },
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                MdBlock.Divider -> {
                    Spacer(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant)
                    )
                }
            }
        }
    }
}

private sealed interface MdBlock {
    data class Heading(val level: Int, val annotated: AnnotatedString) : MdBlock
    data class Quote(val annotated: AnnotatedString, val containsArabic: Boolean) : MdBlock
    data class BulletItem(val annotated: AnnotatedString) : MdBlock
    data class NumberedItem(val number: String, val annotated: AnnotatedString) : MdBlock
    data class Paragraph(val annotated: AnnotatedString, val mostlyArabic: Boolean) : MdBlock
    data object Divider : MdBlock
}

private val numberedRegex = Regex("^(\\d+)\\.\\s+(.*)$")

private fun parseMarkdownBlocks(input: String): List<MdBlock> {
    if (input.isEmpty()) return emptyList()
    val normalized = if ('\r' in input) input.replace("\r\n", "\n") else input
    val blocks = mutableListOf<MdBlock>()
    val paragraphBuffer = mutableListOf<String>()
    val quoteBuffer = mutableListOf<String>()

    fun flushParagraph() {
        if (paragraphBuffer.isNotEmpty()) {
            val raw = paragraphBuffer.joinToString("\n")
            blocks.add(MdBlock.Paragraph(buildInlineAnnotated(raw), isMostlyArabic(raw)))
            paragraphBuffer.clear()
        }
    }

    fun flushQuote() {
        if (quoteBuffer.isNotEmpty()) {
            val raw = quoteBuffer.joinToString("\n")
            blocks.add(MdBlock.Quote(buildInlineAnnotated(raw), containsArabicScript(raw)))
            quoteBuffer.clear()
        }
    }

    for (rawLine in normalized.lineSequence()) {
        val trimmed = rawLine.trim()

        if (trimmed.isEmpty()) {
            flushParagraph()
            flushQuote()
            continue
        }

        if (trimmed == "---" || trimmed == "***") {
            flushParagraph()
            flushQuote()
            blocks.add(MdBlock.Divider)
            continue
        }

        if (trimmed.startsWith(">")) {
            flushParagraph()
            quoteBuffer.add(trimmed.removePrefix(">").trimStart())
            continue
        } else {
            flushQuote()
        }

        when {
            trimmed.startsWith("### ") -> {
                flushParagraph()
                blocks.add(MdBlock.Heading(3, buildInlineAnnotated(trimmed.removePrefix("### ").trim())))
            }
            trimmed.startsWith("## ") -> {
                flushParagraph()
                blocks.add(MdBlock.Heading(2, buildInlineAnnotated(trimmed.removePrefix("## ").trim())))
            }
            trimmed.startsWith("# ") -> {
                flushParagraph()
                blocks.add(MdBlock.Heading(1, buildInlineAnnotated(trimmed.removePrefix("# ").trim())))
            }
            trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                flushParagraph()
                blocks.add(MdBlock.BulletItem(buildInlineAnnotated(trimmed.substring(2).trim())))
            }
            else -> {
                val numberedMatch = if (trimmed[0].isDigit()) numberedRegex.find(trimmed) else null
                if (numberedMatch != null) {
                    flushParagraph()
                    blocks.add(
                        MdBlock.NumberedItem(
                            numberedMatch.groupValues[1],
                            buildInlineAnnotated(numberedMatch.groupValues[2])
                        )
                    )
                } else {
                    paragraphBuffer.add(trimmed)
                }
            }
        }
    }
    flushParagraph()
    flushQuote()
    return blocks
}

private fun buildInlineAnnotated(text: String): AnnotatedString {
    if ('*' !in text) return AnnotatedString(text)
    return buildAnnotatedString {
        var i = 0
        while (i < text.length) {
            if (i + 1 < text.length && text[i] == '*' && text[i + 1] == '*') {
                val end = text.indexOf("**", i + 2)
                if (end != -1) {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                        append(text.substring(i + 2, end))
                    }
                    i = end + 2
                    continue
                }
            }
            if (text[i] == '*' && (i + 1 < text.length && text[i + 1] != ' ')) {
                val end = text.indexOf('*', i + 1)
                if (end != -1 && end > i + 1) {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(text.substring(i + 1, end))
                    }
                    i = end + 1
                    continue
                }
            }
            append(text[i])
            i++
        }
    }
}

private fun containsArabicScript(text: String): Boolean {
    for (ch in text) {
        if (ch in '\u0600'..'\u06FF' || ch in '\u0750'..'\u077F') return true
    }
    return false
}

private fun isMostlyArabic(text: String): Boolean {
    var letterCount = 0
    var arabicCount = 0
    for (ch in text) {
        if (ch.isLetter()) {
            letterCount++
            if (ch in '\u0600'..'\u06FF' || ch in '\u0750'..'\u077F') {
                arabicCount++
            }
        }
    }
    return letterCount > 0 && arabicCount * 2 > letterCount
}
