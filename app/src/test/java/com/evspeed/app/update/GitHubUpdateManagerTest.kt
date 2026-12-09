package com.evspeed.app.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GitHubUpdateManagerTest {

    @Test
    fun `extractTagFromReleaseRedirect parses full and relative tag URLs`() {
        assertEquals(
            "v1.3.1",
            GitHubUpdateManager.extractTagFromReleaseRedirect("https://github.com/binolus/ev-speed/releases/tag/v1.3.1")
        )
        assertEquals(
            "v1.3.0",
            GitHubUpdateManager.extractTagFromReleaseRedirect("/binolus/ev-speed/releases/tag/v1.3.0/?ref=latest#top")
        )
        assertNull(GitHubUpdateManager.extractTagFromReleaseRedirect("https://github.com/binolus/ev-speed/releases"))
        assertNull(GitHubUpdateManager.extractTagFromReleaseRedirect(null))
    }
}
