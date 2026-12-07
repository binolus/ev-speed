package com.evspeed.app.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class GoogleMapsNotificationParserTest {

    @Test
    fun parse_indonesianTurnRight_extractsDistanceInstructionEtaAndDirection() {
        val parsed = GoogleMapsNotificationParser.parse(
            title = "300 m - Belok kanan ke Jl. Dago",
            text = "Menuju Jl. Ir. H. Juanda",
            subText = "14 mnt (4.8 km) | Tiba 15:18"
        )
        assertNotNull(parsed)
        assertEquals(ManeuverDirection.RIGHT, parsed!!.direction)
        assertEquals("300 m", parsed.distanceText)
        assertEquals("Belok kanan ke Jl. Dago", parsed.instruction)
        assertEquals("15:18", parsed.etaText)
    }

    @Test
    fun parse_englishRoundaboutAndUturn_detectsDirections() {
        val roundabout = GoogleMapsNotificationParser.parse(
            title = "180 m",
            text = "Take the 2nd exit at the roundabout onto Asia Afrika"
        )!!
        assertEquals(ManeuverDirection.ROUNDABOUT, roundabout.direction)
        assertEquals("180 m", roundabout.distanceText)

        val uturn = GoogleMapsNotificationParser.parse(
            title = "50 m - Putar balik di depan",
            text = "Jl. Merdeka"
        )!!
        assertEquals(ManeuverDirection.UTURN, uturn.direction)
    }

    @Test
    fun parse_emptyPayload_returnsNull() {
        assertNull(GoogleMapsNotificationParser.parse("", "", "", ""))
    }
}
