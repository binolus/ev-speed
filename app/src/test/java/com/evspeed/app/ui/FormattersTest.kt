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

    @Test
    fun parseFlexibleDouble_preservesThreeDigitDecimalsByDefault() {
        assertEquals(0.5, Formatters.parseFlexibleDouble("0.500")!!, 0.0001)
        assertEquals(1.25, Formatters.parseFlexibleDouble("1.250")!!, 0.0001)
        assertEquals(1.25, Formatters.parseFlexibleDouble("1,250")!!, 0.0001)
        assertEquals(1250.0, Formatters.parseFlexibleDouble("1.250", allowThousands = true)!!, 0.0001)
        assertEquals(0.5, Formatters.parseFlexibleDouble("0.500", allowThousands = true)!!, 0.0001)
    }

    @Test
    fun formatTimeRange_and_formatDateTimeRange_handleValidAndInvalidBounds() {
        val tz = TimeZone.getDefault()
        val startCal = Calendar.getInstance(tz, Locale.US).apply {
            set(2026, Calendar.DECEMBER, 25, 16, 33, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endCal = Calendar.getInstance(tz, Locale.US).apply {
            set(2026, Calendar.DECEMBER, 25, 16, 56, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startMs = startCal.timeInMillis
        val endMs = endCal.timeInMillis

        assertEquals("16:33–16:56", Formatters.formatTimeRange(startMs, endMs, AppLanguage.EN))
        assertEquals("16:33", Formatters.formatTimeRange(startMs, startMs - 60_000L, AppLanguage.EN))
        assertEquals("25 Dec 2026, 16:33–16:56", Formatters.formatDateTimeRange(startMs, endMs, AppLanguage.EN))
        assertEquals("25 Des 2026, 16:33–16:56", Formatters.formatDateTimeRange(startMs, endMs, AppLanguage.ID))
    }
}
