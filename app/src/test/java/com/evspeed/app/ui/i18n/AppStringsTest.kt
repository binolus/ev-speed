package com.evspeed.app.ui.i18n

import com.evspeed.app.data.AppLanguage
import org.junit.Assert.assertTrue
import org.junit.Test

class AppStringsTest {

    @Test
    fun `indonesian and english string objects initialize cleanly`() {
        val id = stringsFor(AppLanguage.ID)
        val en = stringsFor(AppLanguage.EN)

        assertTrue(id.navCockpit.isNotBlank())
        assertTrue(id.cockpitDisplayTitle.isNotBlank())
        assertTrue(id.githubRepoLinkLabel.isNotBlank())
        assertTrue(en.navCockpit.isNotBlank())
        assertTrue(en.cockpitDisplayTitle.isNotBlank())
        assertTrue(en.websiteLinkLabel.isNotBlank())
    }
}
