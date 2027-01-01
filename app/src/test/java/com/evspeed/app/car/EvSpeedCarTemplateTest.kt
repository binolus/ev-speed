package com.evspeed.app.car

import androidx.car.app.model.CarIcon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EvSpeedCarTemplateTest {

    @Test
    fun `navigationTemplate builds cleanly in idle and recording states`() {
        val idle = EvSpeedCarCockpitScreen.buildNavigationTemplate(
            isRecording = false,
            isEnglish = false,
            themeIcon = CarIcon.APP_ICON,
            stopIcon = CarIcon.APP_ICON,
            onStartClick = {},
            onStopClick = {},
            onToggleTheme = {}
        )
        val recording = EvSpeedCarCockpitScreen.buildNavigationTemplate(
            isRecording = true,
            isEnglish = true,
            themeIcon = CarIcon.APP_ICON,
            stopIcon = CarIcon.APP_ICON,
            onStartClick = {},
            onStopClick = {},
            onToggleTheme = {}
        )
        assertNotNull(idle.actionStrip)
        assertNotNull(recording.actionStrip)
        assertEquals(2, idle.actionStrip!!.actions.size)
        assertEquals(2, recording.actionStrip!!.actions.size)
    }

    @Test
    fun `startSocTemplate builds cleanly with 1 percent stepper actions`() {
        val tpl = EvSpeedCarStartSocScreen.buildStartSocTemplate(
            socPct = 87,
            avgWhPerKm = 30.0,
            batteryCapacityWh = 3456.0,
            isEnglish = false,
            minusIcon = CarIcon.APP_ICON,
            plusIcon = CarIcon.APP_ICON,
            onDecrement = {},
            onIncrement = {},
            onConfirm = {},
            onSkip = {}
        )
        assertNotNull(tpl.actionStrip)
        assertEquals(2, tpl.actionStrip!!.actions.size)
        assertEquals(2, tpl.pane.actions.size)
    }

    @Test
    fun `postTripSyncTemplate builds cleanly with 1 percent stepper actions and calibration preview`() {
        val tpl = EvSpeedCarPostTripSyncScreen.buildPostTripTemplate(
            startSocPct = 90,
            endSocPct = 86,
            tripDistanceKm = 6.48,
            totalOdometerKm = 1234.5,
            currentBaselineWhKm = 28.0,
            blendedWhKm = 27.4,
            isEnglish = false,
            minusIcon = CarIcon.APP_ICON,
            plusIcon = CarIcon.APP_ICON,
            onDecrement = {},
            onIncrement = {},
            onSave = {},
            onSkip = {}
        )
        assertNotNull(tpl.actionStrip)
        assertEquals(2, tpl.actionStrip!!.actions.size)
        assertEquals(2, tpl.pane.actions.size)
        assertEquals(2, tpl.pane.rows.size)
    }

    @Test
    fun `carDayNightController follows host transitions and manages manual override`() {
        val dayStart = CarDayNightController(initialHostDark = false)
        assertFalse(dayStart.isDark)
        assertFalse(dayStart.hostDarkMode)
        assertNull(dayStart.manualOverride)

        val nightStart = CarDayNightController(initialHostDark = true)
        assertTrue(nightStart.isDark)
        assertTrue(nightStart.hostDarkMode)

        // Tunnel transition: light -> dark -> light
        assertTrue(dayStart.onHostDarkModeChanged(true))
        assertTrue(dayStart.isDark)
        assertTrue(dayStart.onHostDarkModeChanged(false))
        assertFalse(dayStart.isDark)

        // Manual override ignores redundant same-state host callbacks
        assertTrue(dayStart.toggleManual())
        assertTrue(dayStart.isDark)
        assertEquals(true, dayStart.manualOverride)
        assertFalse(dayStart.onHostDarkModeChanged(false))
        assertTrue(dayStart.isDark)
        assertEquals(true, dayStart.manualOverride)

        // Real host transition clears manual override
        assertTrue(dayStart.onHostDarkModeChanged(true))
        assertTrue(dayStart.isDark)
        assertNull(dayStart.manualOverride)

        // Manual toggle away then back to host state clears override
        assertFalse(dayStart.toggleManual())
        assertEquals(false, dayStart.manualOverride)
        assertTrue(dayStart.toggleManual())
        assertTrue(dayStart.isDark)
        assertNull(dayStart.manualOverride)
    }
}
