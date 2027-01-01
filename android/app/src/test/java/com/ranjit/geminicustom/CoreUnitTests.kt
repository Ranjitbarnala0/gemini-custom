package com.ranjit.geminicustom

import com.ranjit.geminicustom.data.local.ChatNodeEntity
import com.ranjit.geminicustom.domain.DagNavigator
import com.ranjit.geminicustom.domain.markdown.IncrementalMarkdownParser
import com.ranjit.geminicustom.domain.markdown.MarkdownBlock
import com.ranjit.geminicustom.domain.voice.SpokenAstMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreUnitTests {

    @Test
    fun markdownParser_sealsBlocksAndOpenCodeFence() {
        val md = """
            # Architecture
            Paragraph with **bold** and `code`.
            ```kotlin
            fun hello() = println("120Hz")
        """.trimIndent()

        val blocks = IncrementalMarkdownParser.parse("n1", md)
        assertEquals(3, blocks.size)
        assertTrue(blocks[0] is MarkdownBlock.Heading)
        assertTrue(blocks[1] is MarkdownBlock.Paragraph)
        val code = blocks[2] as MarkdownBlock.CodeBlock
        assertEquals("kotlin", code.language)
        assertEquals(false, code.isClosed)
    }

    @Test
    fun dagNavigator_switchesSiblingBranchesCleanly() {
        val u1 = ChatNodeEntity(id = "u1", conversationId = "c", turnIndex = 1, role = "user", contentMd = "Hi", isGenesis = true)
        val a1 = ChatNodeEntity(id = "a1", conversationId = "c", parentId = "u1", siblingIndex = 0, turnIndex = 2, role = "assistant", contentMd = "Reply A")
        val a2 = ChatNodeEntity(id = "a2", conversationId = "c", parentId = "u1", siblingIndex = 1, turnIndex = 2, role = "assistant", contentMd = "Reply B")
        val all = listOf(u1, a1, a2)

        val pathA = DagNavigator.buildActivePath(all, preferredLeafId = "a1")
        assertEquals(2, pathA.size)
        assertEquals("a1", pathA.last().node.id)
        assertEquals(2, pathA.last().siblingCount)
        assertEquals(0, pathA.last().siblingIndex)

        val pathB = DagNavigator.buildActivePath(all, preferredLeafId = "a2")
        assertEquals("a2", pathB.last().node.id)
        assertEquals(1, pathB.last().siblingIndex)
    }

    @Test
    fun spokenAstMapper_summarizesCodeBlock() {
        val md = "First sentence.\n```python\nprint(1)\nprint(2)\n```\nLast sentence."
        val chunks = SpokenAstMapper.mapToChunks(md)
        assertTrue(chunks.any { it.text.contains("python code block, 2 lines") })
    }
}
