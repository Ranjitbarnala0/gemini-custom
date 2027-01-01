package com.ranjit.geminicustom.ui.memory

private val frontmatterRegex = Regex("""\A---\r?\n[\s\S]*?\r?\n---\r?\n*""")
private val mdHeadingRegex = Regex("""(?m)^\s*#{1,6}\s+(.*?)\s*#*\s*$""")
private val boldWrapRegex = Regex("""\*\*(.*?)\*\*""")
private val multiNewlinesRegex = Regex("""\n{3,}""")

/**
 * Strips YAML frontmatter and raw Markdown `#`/`##`/`###` hashtag prefixes
 * so Personal Context and Gemini Notebook read like crisp human documents.
 */
fun cleanDossierTextForDisplay(raw: String): String {
    if (raw.isBlank()) return ""
    var cleaned = frontmatterRegex.replace(raw, "")
    cleaned = mdHeadingRegex.replace(cleaned) { match ->
        match.groupValues[1].trim()
    }
    cleaned = boldWrapRegex.replace(cleaned) { match ->
        match.groupValues[1]
    }
    cleaned = multiNewlinesRegex.replace(cleaned, "\n\n")
    return cleaned.trim()
}
