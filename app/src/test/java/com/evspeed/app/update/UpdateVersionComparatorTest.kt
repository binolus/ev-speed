package com.evspeed.app.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateVersionComparatorTest {

    @Test
    fun `detects newer semantic versions with or without v prefix`() {
        assertTrue(UpdateVersionComparator.isNewerVersion("v0.2.1", "0.2.0"))
        assertTrue(UpdateVersionComparator.isNewerVersion("0.3.0", "0.2.0"))
        assertTrue(UpdateVersionComparator.isNewerVersion("v1.0.0", "0.9.9"))
        assertTrue(UpdateVersionComparator.isNewerVersion("v0.2.0.1", "0.2.0"))
    }

    @Test
    fun `returns false for same or older versions`() {
        assertFalse(UpdateVersionComparator.isNewerVersion("v0.2.0", "0.2.0"))
        assertFalse(UpdateVersionComparator.isNewerVersion("0.1.9", "0.2.0"))
        assertFalse(UpdateVersionComparator.isNewerVersion("v0.2.0-beta1", "0.2.0"))
        assertFalse(UpdateVersionComparator.isNewerVersion("", "0.2.0"))
    }
}
