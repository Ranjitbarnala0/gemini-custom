package com.ranjit.geminicustom.domain.voice

import androidx.compose.runtime.Immutable

@Immutable
data class SpokenChunk(
    val index: Int,
    val text: String,
    val startChar: Int,
    val endChar: Int,
)

/**
 * Converts rich Markdown into clean, gapless spoken sentence chunks with char offsets
 * for synchronized karaoke highlight and tap-any-paragraph seeking in Media3.
 */
object SpokenAstMapper {

    private val codeFenceRegex = Regex("```([a-zA-Z0-9_+-]*)\\n([\\s\\S]*?)```")
    private val linkRegex = Regex("\\[([^]]+)]\\([^)]+\\)")
    private val symbolStripRegex = Regex("[*_`~>#]+")
    private val sentenceSplitRegex = Regex("(?<=[.!?])\\s+|\\n{2,}")

    fun cleanForSpeech(markdown: String): String {
        if (markdown.isBlank()) return ""
        return codeFenceRegex.replace(markdown) { match ->
            val lang = match.groupValues[1].ifBlank { "code" }
            val lineCount = match.groupValues[2].lines().count { it.isNotBlank() }
            " $lang code block, $lineCount lines. "
        }
            .let { linkRegex.replace(it, "$1") }
            .replace("≥", " greater than or equal to ")
            .replace("≤", " less than or equal to ")
            .replace("→", " to ")
            .let { symbolStripRegex.replace(it, "") }
            .replace(Regex("[ \\t]{2,}"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    fun mapToChunks(markdown: String): List<SpokenChunk> {
        if (markdown.isBlank()) return emptyList()

        // Replace code blocks with crisp natural spoken summaries
        val humanized = codeFenceRegex.replace(markdown) { match ->
            val lang = match.groupValues[1].ifBlank { "code" }
            val lineCount = match.groupValues[2].lines().count { it.isNotBlank() }
            " $lang code block, $lineCount lines. "
        }
            .let { linkRegex.replace(it, "$1") }
            .replace("≥", " greater than or equal to ")
            .replace("≤", " less than or equal to ")
            .replace("→", " to ")
            .let { symbolStripRegex.replace(it, "") }

        val chunks = mutableListOf<SpokenChunk>()
        var cursor = 0
        var idx = 0
        for (rawPart in sentenceSplitRegex.split(humanized)) {
            val clean = rawPart.trim().replace(Regex("\\s+"), " ")
            if (clean.length < 2) continue
            val pos = humanized.indexOf(rawPart, cursor).coerceAtLeast(cursor)
            val end = (pos + rawPart.length).coerceAtMost(humanized.length)
            chunks.add(SpokenChunk(index = idx++, text = clean, startChar = pos, endChar = end))
            cursor = end
        }
        return chunks
    }
}
