package com.example.xpensesplitter.ui.about

import com.example.xpensesplitter.ui.about.LegalText.Block
import com.example.xpensesplitter.ui.about.LegalText.Span
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LegalTextTest {
    @Test fun `reads titles, headings, bold lines, bullets and paragraphs`() {
        val blocks = LegalText.parse(
            """
            # Policy
            Effective today.

            ## What we store
            **Your account**
            - Your **name** and email.
            See [Google](https://policies.google.com/privacy).
            """.trimIndent(),
        )
        assertEquals(
            listOf(
                Block.Title("Policy"),
                Block.Paragraph(listOf(Span.Plain("Effective today."))),
                Block.Heading("What we store"),
                Block.Subheading("Your account"),
                Block.Bullet(listOf(Span.Plain("Your "), Span.Bold("name"), Span.Plain(" and email."))),
                Block.Paragraph(listOf(Span.Plain("See "), Span.Link("Google", "https://policies.google.com/privacy"), Span.Plain("."))),
            ),
            blocks,
        )
    }

    @Test fun `the shipped policy parses with no markdown left over`() {
        val file = listOf("../docs/legal/privacy-policy.md", "docs/legal/privacy-policy.md").map(::File).first { it.exists() }
        val blocks = LegalText.parse(file.readText())
        assertTrue(blocks.first() is Block.Title)
        val text = blocks.joinToString("\n") {
            when (it) {
                is Block.Title -> it.text
                is Block.Heading -> it.text
                is Block.Subheading -> it.text
                is Block.Bullet -> it.inline.joinToString("") { s -> spanText(s) }
                is Block.Paragraph -> it.inline.joinToString("") { s -> spanText(s) }
            }
        }
        assertTrue(text, "**" !in text && "](" !in text && "Giant" in text)
    }

    private fun spanText(s: Span) = when (s) {
        is Span.Plain -> s.text
        is Span.Bold -> s.text
        is Span.Link -> s.text
    }
}
