package com.evspeed.app.ui.i18n

import com.evspeed.app.data.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Test

class DefaultServiceLocalizationTest {

    @Test
    fun `translates default EV service items and leaves custom items unchanged`() {
        assertEquals(
            "Tires & Pressure",
            DefaultServiceLocalization.localizeName("Ban & Tekanan Angin", AppLanguage.EN)
        )
        assertEquals(
            "Ban & Tekanan Angin",
            DefaultServiceLocalization.localizeName("Tires & Pressure", AppLanguage.ID)
        )
        assertEquals(
            "Check PSI and tread wear",
            DefaultServiceLocalization.localizeNotes("Cek tekanan PSI dan keausan tapak", AppLanguage.EN)
        )
        assertEquals(
            "Custom Rear Shock Mount",
            DefaultServiceLocalization.localizeName("Custom Rear Shock Mount", AppLanguage.EN)
        )
        assertEquals(
            "Custom note from rider",
            DefaultServiceLocalization.localizeNotes("Custom note from rider", AppLanguage.ID)
        )
    }
}
