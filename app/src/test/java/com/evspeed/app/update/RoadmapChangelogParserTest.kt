package com.evspeed.app.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoadmapChangelogParserTest {

    @Test
    fun `parses completed releases newest first and skips planned sections`() {
        val sample = """
            # ROADMAP.md
            ## v1.2.2 (Completed): Bugfix Release
            - **Critical:**
              - Fix Quick Tile crash on API 34+.
              - Guard foreground service.
            ---
            ## v1.3.1 (Completed): Crash Hotfix
            - **Fix `AppStrings` Crash:** Converted to `interface`.
            - **GitHub API Fallback:** Added redirect fallback.
            ---
            ## v1.4.0 (Planned): Future
            - **Upcoming Feature:** Should not appear.
        """.trimIndent()

        val parsed = RoadmapChangelogParser.parseCompletedReleases(sample)
        assertEquals(2, parsed.size)
        assertEquals("1.3.1", parsed[0].version)
        assertEquals("1.2.2", parsed[1].version)
        assertEquals(ChangelogBadgeType.FIX, parsed[0].items[0].type)
        assertEquals("Fix AppStrings Crash", parsed[0].items[0].title)
        assertTrue(parsed[1].items[0].description.contains("• Fix Quick Tile crash on API 34+."))
    }

    @Test
    fun `parses combined version header like v0_2 and v0_2_1`() {
        val sample = """
            ## v0.2 & v0.2.1 (Completed: Tesla UI)
            - **Tesla UI:** Dual mode theme.
        """.trimIndent()
        val parsed = RoadmapChangelogParser.parseCompletedReleases(sample)
        assertEquals(1, parsed.size)
        assertEquals("0.2 & v0.2.1", parsed[0].version)
    }
}
