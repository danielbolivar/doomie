package dev.hermes.android.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownDirectivesTest {

    @Test
    fun `parses standalone preview widget and MEDIA directives into dedicated blocks`() {
        val sample = """
            Te mando dos pruebas en el chat:

            ::preview{file="/home/user/.hermes/cache/scratch/funnel-widget.html" height="360"}
            MEDIA:/home/user/.hermes/cache/scratch/funnel-chart.png
        """.trimIndent()

        val blocks = MarkdownParser.parse(sample)
        assertEquals(3, blocks.size)
        assertTrue(blocks[0] is MarkdownBlock.Paragraph)
        val preview = blocks[1] as MarkdownBlock.PreviewWidget
        assertEquals("/home/user/.hermes/cache/scratch/funnel-widget.html", preview.filePath)
        assertEquals(360, preview.heightDp)

        val media = blocks[2] as MarkdownBlock.MediaFile
        assertEquals("/home/user/.hermes/cache/scratch/funnel-chart.png", media.filePath)
    }

    @Test
    fun `extracts inline MEDIA and preview directives without leaking raw tags`() {
        val sample = "Here is the chart: **MEDIA:/tmp/chart.png** [[audio_as_voice]]"
        val blocks = MarkdownParser.parse(sample)
        assertEquals(2, blocks.size)
        val p = blocks[0] as MarkdownBlock.Paragraph
        assertEquals(listOf(InlineSpan.Text("Here is the chart:")), p.spans)
        val media = blocks[1] as MarkdownBlock.MediaFile
        assertEquals("/tmp/chart.png", media.filePath)
    }

    @Test
    fun `parses directives separated by thematic breaks and checklists`() {
        val sample = """
            - [x] Generated chart
            ---
            MEDIA:/tmp/output.png
        """.trimIndent()
        val blocks = MarkdownParser.parse(sample)
        assertEquals(3, blocks.size)
        assertTrue(blocks[0] is MarkdownBlock.CheckList)
        assertEquals(MarkdownBlock.ThematicBreak, blocks[1])
        assertEquals(MarkdownBlock.MediaFile("/tmp/output.png"), blocks[2])
    }
}
