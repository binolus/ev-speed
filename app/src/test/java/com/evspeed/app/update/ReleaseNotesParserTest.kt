package com.evspeed.app.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseNotesParserTest {

    @Test
    fun `parses headings bullets and hides technical sha sections`() {
        val md = """
            ### What's New
            - **Battery Estimator**: live remaining `%` and `range`.
              - Nested detail
            - Fixed map drag

            ### Verification (SHA-256)
            - APK SHA-256: `DEADBEEF`
        """.trimIndent()

        val blocks = ReleaseNotesParser.parse(md, hideTechnicalSections = true)
        assertEquals(4, blocks.size)
        assertEquals(ReleaseBlockType.HEADING, blocks[0].type)
        assertEquals("What's New", blocks[0].text)
        assertEquals(ReleaseBlockType.BULLET, blocks[1].type)
        assertEquals(ReleaseBlockType.SUB_BULLET, blocks[2].type)
        assertEquals(ReleaseBlockType.BULLET, blocks[3].type)
        assertFalse(blocks.any { it.text.contains("DEADBEEF") })

        val inline = ReleaseNotesParser.parseInline(blocks[1].text)
        assertTrue(inline.any { it.type == InlineSegmentType.BOLD && it.text == "Battery Estimator" })
        assertTrue(inline.any { it.type == InlineSegmentType.CODE && it.text == "range" })
    }
}
