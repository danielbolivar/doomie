package dev.hermes.android.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownParserTest {

    @Test
    fun `blank input produces empty block list`() {
        assertTrue(MarkdownParser.parse("").isEmpty())
        assertTrue(MarkdownParser.parse("   \n\t\r\n  ").isEmpty())
    }

    @Test
    fun `parses h1 h2 and h3 headings with inline formatting`() {
        val md = """
            # Release **v1.0**
            ## Subtitle with `code` ###
            ### Level 3 *notes*
        """.trimIndent()

        val blocks = MarkdownParser.parse(md)
        assertEquals(3, blocks.size)

        val h1 = blocks[0] as MarkdownBlock.Heading
        assertEquals(1, h1.level)
        assertEquals(
            listOf(InlineSpan.Text("Release "), InlineSpan.Bold("v1.0")),
            h1.spans,
        )

        val h2 = blocks[1] as MarkdownBlock.Heading
        assertEquals(2, h2.level)
        assertEquals(
            listOf(InlineSpan.Text("Subtitle with "), InlineSpan.Code("code")),
            h2.spans,
        )

        val h3 = blocks[2] as MarkdownBlock.Heading
        assertEquals(3, h3.level)
        assertEquals(
            listOf(InlineSpan.Text("Level 3 "), InlineSpan.Italic("notes")),
            h3.spans,
        )
    }

    @Test
    fun `parses paragraphs with bold italic inline code and links`() {
        val md = """
            Here is **bold**, *italic*, __also bold__, _also italic_, `val x = 1`, and [Doomie Docs](https://example.com/docs).
            Second line continues the same paragraph with escaped \*stars\*.
        """.trimIndent()

        val blocks = MarkdownParser.parse(md)
        assertEquals(1, blocks.size)

        val p = blocks[0] as MarkdownBlock.Paragraph
        assertEquals(
            listOf(
                InlineSpan.Text("Here is "),
                InlineSpan.Bold("bold"),
                InlineSpan.Text(", "),
                InlineSpan.Italic("italic"),
                InlineSpan.Text(", "),
                InlineSpan.Bold("also bold"),
                InlineSpan.Text(", "),
                InlineSpan.Italic("also italic"),
                InlineSpan.Text(", "),
                InlineSpan.Code("val x = 1"),
                InlineSpan.Text(", and "),
                InlineSpan.Link("Doomie Docs", "https://example.com/docs"),
                InlineSpan.Text(".\nSecond line continues the same paragraph with escaped *stars*."),
            ),
            p.spans,
        )
    }

    @Test
    fun `parses bullet lists and numbered lists`() {
        val md = """
            - First **item**
            * Second `code` item
            • Third [link](https://example.com)

            1. Step one
            2) Step *two*
            10. Step ten
        """.trimIndent()

        val blocks = MarkdownParser.parse(md)
        assertEquals(2, blocks.size)

        val bullets = blocks[0] as MarkdownBlock.BulletList
        assertEquals(3, bullets.items.size)
        assertEquals(listOf(InlineSpan.Text("First "), InlineSpan.Bold("item")), bullets.items[0])
        assertEquals(listOf(InlineSpan.Text("Second "), InlineSpan.Code("code"), InlineSpan.Text(" item")), bullets.items[1])
        assertEquals(listOf(InlineSpan.Text("Third "), InlineSpan.Link("link", "https://example.com")), bullets.items[2])

        val numbered = blocks[1] as MarkdownBlock.NumberedList
        assertEquals(3, numbered.items.size)
        assertEquals(1 to listOf(InlineSpan.Text("Step one")), numbered.items[0])
        assertEquals(2 to listOf(InlineSpan.Text("Step "), InlineSpan.Italic("two")), numbered.items[1])
        assertEquals(10 to listOf(InlineSpan.Text("Step ten")), numbered.items[2])
    }

    @Test
    fun `parses multi-line blockquotes with inline spans`() {
        val md = """
            > Warning: **high risk** operation
            > Check `git status` before proceeding
        """.trimIndent()

        val blocks = MarkdownParser.parse(md)
        assertEquals(1, blocks.size)

        val quote = blocks[0] as MarkdownBlock.Quote
        assertEquals(
            listOf(
                InlineSpan.Text("Warning: "),
                InlineSpan.Bold("high risk"),
                InlineSpan.Text(" operation\nCheck "),
                InlineSpan.Code("git status"),
                InlineSpan.Text(" before proceeding"),
            ),
            quote.spans,
        )
    }

    @Test
    fun `parses closed and unclosed streaming fenced code blocks`() {
        val closedMd = """
            ```kotlin
            fun greet(name: String): String {
                return "Hello, ${'$'}name"
            }
            ```

            ~~~bash
            echo "ok"
            ~~~
        """.trimIndent()

        val closedBlocks = MarkdownParser.parse(closedMd)
        assertEquals(2, closedBlocks.size)

        val kotlinCode = closedBlocks[0] as MarkdownBlock.CodeBlock
        assertEquals("kotlin", kotlinCode.language)
        assertEquals(
            "fun greet(name: String): String {\n    return \"Hello, \$name\"\n}",
            kotlinCode.code,
        )

        val bashCode = closedBlocks[1] as MarkdownBlock.CodeBlock
        assertEquals("bash", bashCode.language)
        assertEquals("echo \"ok\"", bashCode.code)

        // Unclosed fence arriving mid-stream
        val streamingMd = "Here is the patch:\n```python\ndef solve():\n    return 42"
        val streamingBlocks = MarkdownParser.parse(streamingMd)
        assertEquals(2, streamingBlocks.size)
        assertTrue(streamingBlocks[0] is MarkdownBlock.Paragraph)
        val unclosed = streamingBlocks[1] as MarkdownBlock.CodeBlock
        assertEquals("python", unclosed.language)
        assertEquals("def solve():\n    return 42", unclosed.code)
    }

    @Test
    fun `parses markdown tables with inline spans and uneven row cell counts`() {
        val md = """
            | **Tool** | Status | Notes |
            | :--- | :---: | ---: |
            | `pytest` | **Pass** | [Report](https://example.com/report) |
            | `ktlint` | Pass |
        """.trimIndent()

        val blocks = MarkdownParser.parse(md)
        assertEquals(1, blocks.size)

        val table = blocks[0] as MarkdownBlock.Table
        assertEquals(3, table.headers.size)
        assertEquals(listOf(InlineSpan.Bold("Tool")), table.headers[0])
        assertEquals(listOf(InlineSpan.Text("Status")), table.headers[1])
        assertEquals(listOf(InlineSpan.Text("Notes")), table.headers[2])

        assertEquals(2, table.rows.size)
        assertEquals(listOf(InlineSpan.Code("pytest")), table.rows[0][0])
        assertEquals(listOf(InlineSpan.Bold("Pass")), table.rows[0][1])
        assertEquals(listOf(InlineSpan.Link("Report", "https://example.com/report")), table.rows[0][2])

        assertEquals(3, table.rows[1].size)
        assertEquals(listOf(InlineSpan.Code("ktlint")), table.rows[1][0])
        assertEquals(listOf(InlineSpan.Text("Pass")), table.rows[1][1])
        assertTrue(table.rows[1][2].isEmpty())
    }

    @Test
    fun `parses standalone image blocks and mixed document order`() {
        val md = """
            ## Architecture
            ![Midnight Mint Diagram](https://example.com/diagram.png)
            Diagram caption with **emphasis**.
        """.trimIndent().replace("\n", "\r\n")

        val blocks = MarkdownParser.parse(md)
        assertEquals(3, blocks.size)

        val heading = blocks[0] as MarkdownBlock.Heading
        assertEquals(2, heading.level)

        val img = blocks[1] as MarkdownBlock.ImageBlock
        assertEquals("Midnight Mint Diagram", img.alt)
        assertEquals("https://example.com/diagram.png", img.url)

        val caption = blocks[2] as MarkdownBlock.Paragraph
        assertEquals(
            listOf(
                InlineSpan.Text("Diagram caption with "),
                InlineSpan.Bold("emphasis"),
                InlineSpan.Text("."),
            ),
            caption.spans,
        )
    }

    @Test
    fun `parses thematic breaks with dashes asterisks and underscores`() {
        val md = """
            Above
            ---
            Middle
            ***
            ___
            - - -
            Below
        """.trimIndent()

        val blocks = MarkdownParser.parse(md)
        assertEquals(7, blocks.size)
        assertTrue(blocks[0] is MarkdownBlock.Paragraph)
        assertEquals(MarkdownBlock.ThematicBreak, blocks[1])
        assertTrue(blocks[2] is MarkdownBlock.Paragraph)
        assertEquals(MarkdownBlock.ThematicBreak, blocks[3])
        assertEquals(MarkdownBlock.ThematicBreak, blocks[4])
        assertEquals(MarkdownBlock.ThematicBreak, blocks[5])
        assertTrue(blocks[6] is MarkdownBlock.Paragraph)

        // Mixed symbols or fewer than 3 chars must not become thematic breaks
        val nonBreaks = MarkdownParser.parse("--\n*-*")
        assertEquals(1, nonBreaks.size)
        assertTrue(nonBreaks[0] is MarkdownBlock.Paragraph)
    }

    @Test
    fun `parses checklists with checked unchecked and nested items`() {
        val md = """
            - [ ] Top **todo**
            - [x] Done item
              - [X] Nested done
              - [ ] Nested ~~skipped~~
        """.trimIndent()

        val blocks = MarkdownParser.parse(md)
        assertEquals(1, blocks.size)
        val checklist = blocks[0] as MarkdownBlock.CheckList
        assertEquals(4, checklist.items.size)

        assertEquals(false, checklist.items[0].checked)
        assertEquals(0, checklist.items[0].indentLevel)
        assertEquals(listOf(InlineSpan.Text("Top "), InlineSpan.Bold("todo")), checklist.items[0].spans)

        assertEquals(true, checklist.items[1].checked)
        assertEquals(0, checklist.items[1].indentLevel)

        assertEquals(true, checklist.items[2].checked)
        assertEquals(1, checklist.items[2].indentLevel)

        assertEquals(false, checklist.items[3].checked)
        assertEquals(1, checklist.items[3].indentLevel)
        assertEquals(
            listOf(InlineSpan.Text("Nested "), InlineSpan.Strikethrough("skipped")),
            checklist.items[3].spans,
        )
    }

    @Test
    fun `parses nested bullet and numbered lists with indent levels`() {
        val md = """
            - Root bullet
              - Child bullet
                * Grandchild bullet

            1. First step
              1. Sub-step A
                2) Sub-step B
        """.trimIndent()

        val blocks = MarkdownParser.parse(md)
        assertEquals(2, blocks.size)

        val bullets = blocks[0] as MarkdownBlock.BulletList
        assertEquals(3, bullets.items.size)
        assertEquals(0, bullets.itemIndent(0))
        assertEquals(1, bullets.itemIndent(1))
        assertEquals(2, bullets.itemIndent(2))

        val numbered = blocks[1] as MarkdownBlock.NumberedList
        assertEquals(3, numbered.items.size)
        assertEquals(0, numbered.itemIndent(0))
        assertEquals(1, numbered.itemIndent(1))
        assertEquals(2, numbered.itemIndent(2))
        assertEquals(2, numbered.items[2].first)
    }

    @Test
    fun `parses strikethrough and auto-links bare urls without double-linking markdown links or code`() {
        val md = """
            Use ~~deprecated~~ API at https://doomie.app/docs, or see (https://en.wikipedia.org/wiki/Kotlin_(programming_language)).
            Keep [named](https://example.com) and `https://ignored.local` intact.
        """.trimIndent()

        val blocks = MarkdownParser.parse(md)
        assertEquals(1, blocks.size)
        val p = blocks[0] as MarkdownBlock.Paragraph
        assertEquals(
            listOf(
                InlineSpan.Text("Use "),
                InlineSpan.Strikethrough("deprecated"),
                InlineSpan.Text(" API at "),
                InlineSpan.Link("https://doomie.app/docs", "https://doomie.app/docs"),
                InlineSpan.Text(", or see ("),
                InlineSpan.Link(
                    "https://en.wikipedia.org/wiki/Kotlin_(programming_language)",
                    "https://en.wikipedia.org/wiki/Kotlin_(programming_language)",
                ),
                InlineSpan.Text(").\nKeep "),
                InlineSpan.Link("named", "https://example.com"),
                InlineSpan.Text(" and "),
                InlineSpan.Code("https://ignored.local"),
                InlineSpan.Text(" intact."),
            ),
            p.spans,
        )
    }

    @Test
    fun `parsePlainTextWithLinks auto-links bare urls while preserving raw markdown symbols`() {
        val spans = MarkdownParser.parsePlainTextWithLinks(
            "Check *this* out at https://status.example.com/ok?v=1!",
        )
        assertEquals(
            listOf(
                InlineSpan.Text("Check *this* out at "),
                InlineSpan.Link("https://status.example.com/ok?v=1", "https://status.example.com/ok?v=1"),
                InlineSpan.Text("!"),
            ),
            spans,
        )
    }
}
