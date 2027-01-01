package com.ranjit.geminicustom.domain.markdown

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

@Immutable
sealed interface MarkdownBlock {
    val blockKey: String
    val contentType: String

    @Immutable
    data class Heading(
        override val blockKey: String,
        val level: Int,
        val text: String,
    ) : MarkdownBlock {
        override val contentType: String = "heading"
    }

    @Immutable
    data class Paragraph(
        override val blockKey: String,
        val text: String,
    ) : MarkdownBlock {
        override val contentType: String = "paragraph"
    }

    @Immutable
    data class BulletList(
        override val blockKey: String,
        val items: ImmutableList<String>,
    ) : MarkdownBlock {
        override val contentType: String = "list"
    }

    @Immutable
    data class Quote(
        override val blockKey: String,
        val text: String,
    ) : MarkdownBlock {
        override val contentType: String = "quote"
    }

    @Immutable
    data class CodeBlock(
        override val blockKey: String,
        val language: String,
        val code: String,
        val isClosed: Boolean,
    ) : MarkdownBlock {
        override val contentType: String = "code"
    }

    @Immutable
    data class MathBlock(
        override val blockKey: String,
        val expression: String,
    ) : MarkdownBlock {
        override val contentType: String = "math"
    }

    @Immutable
    data class TableBlock(
        override val blockKey: String,
        val rows: ImmutableList<ImmutableList<String>>,
    ) : MarkdownBlock {
        override val contentType: String = "table"
    }
}

/**
 * Block-Sealed Incremental Markdown AST Parser designed for locked 120Hz streaming.
 * Decomposes arbitrarily large Markdown messages into flat, stable LazyColumn block rows
 * so a 15,000-word reply recycles smoothly without O(N^2) single-text reflows.
 */
object IncrementalMarkdownParser {

    fun parse(nodeId: String, markdown: String): ImmutableList<MarkdownBlock> {
        if (markdown.isEmpty()) return emptyList<MarkdownBlock>().toImmutableList()

        val lines = markdown.split("\n")
        val blocks = mutableListOf<MarkdownBlock>()
        var i = 0
        var blockIdx = 0

        fun nextKey() = "$nodeId:b:$blockIdx".also { blockIdx++ }

        while (i < lines.size) {
            val raw = lines[i]
            val trimmed = raw.trim()

            if (trimmed.isEmpty()) {
                i++
                continue
            }

            // Fenced code block (handles unclosed live-streaming fences cleanly!)
            if (trimmed.startsWith("```")) {
                val lang = trimmed.removePrefix("```").trim().ifEmpty { "text" }
                val codeLines = mutableListOf<String>()
                var closed = false
                i++
                while (i < lines.size) {
                    if (lines[i].trim().startsWith("```")) {
                        closed = true
                        i++
                        break
                    }
                    codeLines.add(lines[i])
                    i++
                }
                blocks.add(
                    MarkdownBlock.CodeBlock(
                        blockKey = nextKey(),
                        language = lang,
                        code = codeLines.joinToString("\n"),
                        isClosed = closed,
                    )
                )
                continue
            }

            // Display math block $$ ... $$
            if (trimmed.startsWith("$$")) {
                val expr = mutableListOf<String>()
                val single = trimmed.removePrefix("$$")
                if (single.endsWith("$$") && single.length >= 2 && single != "$$") {
                    blocks.add(MarkdownBlock.MathBlock(nextKey(), single.removeSuffix("$$").trim()))
                    i++
                    continue
                }
                if (single.isNotBlank()) expr.add(single)
                i++
                while (i < lines.size) {
                    val t = lines[i].trim()
                    if (t.endsWith("$$")) {
                        val before = t.removeSuffix("$$").trim()
                        if (before.isNotEmpty()) expr.add(before)
                        i++
                        break
                    }
                    expr.add(lines[i])
                    i++
                }
                blocks.add(MarkdownBlock.MathBlock(nextKey(), expr.joinToString("\n").trim()))
                continue
            }

            // Heading
            if (trimmed.startsWith("#")) {
                val hashes = trimmed.takeWhile { it == '#' }.length
                if (hashes in 1..6 && (trimmed.length == hashes || trimmed[hashes] == ' ')) {
                    blocks.add(
                        MarkdownBlock.Heading(
                            blockKey = nextKey(),
                            level = hashes,
                            text = trimmed.substring(hashes).trim(),
                        )
                    )
                    i++
                    continue
                }
            }

            // Blockquote
            if (trimmed.startsWith(">")) {
                val qLines = mutableListOf<String>()
                while (i < lines.size && lines[i].trim().startsWith(">")) {
                    qLines.add(lines[i].trim().removePrefix(">").trim())
                    i++
                }
                blocks.add(MarkdownBlock.Quote(nextKey(), qLines.joinToString("\n")))
                continue
            }

            // Markdown table (header | pipe rows)
            if (trimmed.contains("|") && i + 1 < lines.size && lines[i + 1].trim().matches(Regex("^\\|?[-: |]+\\|?$"))) {
                val rows = mutableListOf<ImmutableList<String>>()
                while (i < lines.size && lines[i].trim().contains("|")) {
                    val rowStr = lines[i].trim().trim('|')
                    val cells = rowStr.split("|").map { it.trim() }
                    val isSeparator = cells.all { it.matches(Regex("^:?-{2,}:?$")) }
                    if (!isSeparator) {
                        rows.add(cells.toImmutableList())
                    }
                    i++
                }
                if (rows.isNotEmpty()) {
                    blocks.add(MarkdownBlock.TableBlock(nextKey(), rows.toImmutableList()))
                    continue
                }
            }

            // Bullet or numbered list
            if (isListLine(trimmed)) {
                val items = mutableListOf<String>()
                while (i < lines.size && isListLine(lines[i].trim())) {
                    val t = lines[i].trim()
                    val cleaned = when {
                        t.startsWith("- ") || t.startsWith("* ") || t.startsWith("• ") -> t.substring(2)
                        else -> t.replaceFirst(Regex("^\\d+\\.\\s+"), "")
                    }
                    items.add(cleaned.trim())
                    i++
                }
                blocks.add(MarkdownBlock.BulletList(nextKey(), items.toImmutableList()))
                continue
            }

            // Standard paragraph
            val pLines = mutableListOf<String>()
            while (i < lines.size) {
                val t = lines[i].trim()
                if (t.isEmpty() || t.startsWith("```") || t.startsWith("$$") || t.startsWith("#") || t.startsWith(">") || isListLine(t)) {
                    break
                }
                pLines.add(lines[i])
                i++
            }
            if (pLines.isNotEmpty()) {
                blocks.add(MarkdownBlock.Paragraph(nextKey(), pLines.joinToString("\n")))
            } else {
                i++
            }
        }
        return blocks.toImmutableList()
    }

    private fun isListLine(trimmed: String): Boolean {
        return trimmed.startsWith("- ") ||
            trimmed.startsWith("* ") ||
            trimmed.startsWith("• ") ||
            trimmed.matches(Regex("^\\d+\\.\\s+.*"))
    }
}
