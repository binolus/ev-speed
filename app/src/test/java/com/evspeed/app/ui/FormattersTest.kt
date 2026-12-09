package com.evspeed.app.ui

import com.evspeed.app.data.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class FormattersTest {

    @Test
    fun formatDateOnly_respectsAppLanguageLocale() {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Jakarta"), Locale.US).apply {
            set(2026, Calendar.DECEMBER, 9, 9, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val ts = cal.timeInMillis

        val enDate = Formatters.formatDateOnly(ts, AppLanguage.EN)
        val idDate = Formatters.formatDateOnly(ts, AppLanguage.ID)

        assertEquals("09 Dec 2026", enDate)
        assertEquals("09 Des 2026", idDate)
    }
}
