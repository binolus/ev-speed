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

    @Test
    fun parse_velaMapsNotificationFormats_extractsDistanceEtaAndDirection() {
        val velaEn = GoogleMapsNotificationParser.parse(
            title = "Turn right onto Jl. Dago",
            text = "In 300 m · 12 min · 4.8 km"
        )
        assertNotNull(velaEn)
        assertEquals(ManeuverDirection.RIGHT, velaEn!!.direction)
        assertEquals("300 m", velaEn.distanceText)
        assertEquals("Turn right onto Jl. Dago", velaEn.instruction)

        val velaId = GoogleMapsNotificationParser.parse(
            title = "Belok kiri ke Jl. Merdeka",
            text = "Dalam 150 m · 08:30"
        )
        assertNotNull(velaId)
        assertEquals(ManeuverDirection.LEFT, velaId!!.direction)
        assertEquals("150 m", velaId.distanceText)
        assertEquals("Belok kiri ke Jl. Merdeka", velaId.instruction)
        assertEquals("08:30", velaId.etaText)
    }

    @Test
    fun parse_liveVelaDriveDump_extractsTurnRightWithoutArriveOverride() {
        val liveVela = GoogleMapsNotificationParser.parse(
            title = "In 175 m · Turn right",
            text = "13 min · 6.2 km · Arrive 18.50",
            subText = ""
        )
        assertNotNull(liveVela)
        assertEquals(ManeuverDirection.RIGHT, liveVela!!.direction)
        assertEquals("175 m", liveVela.distanceText)
        assertEquals("Turn right", liveVela.instruction)
        assertEquals("18:50", liveVela.etaText)
        assertEquals("13 min | 6.2 km", liveVela.remainingText)
    }

    @Test
    fun parse_decimalDistance_isNotMisparsedAsEta() {
        val parsed = GoogleMapsNotificationParser.parse(
            title = "300 m · Belok kanan",
            text = "12 min · 1.25 km"
        )
        assertNotNull(parsed)
        assertEquals("", parsed!!.etaText)
        assertEquals("12 min | 1.25 km", parsed.remainingText)

        val withExplicitEta = GoogleMapsNotificationParser.parse(
            title = "In 200 m · Turn left",
            text = "10 min · 1.25 km · Arrive 08.30"
        )
        assertNotNull(withExplicitEta)
        assertEquals("08:30", withExplicitEta!!.etaText)
    }

    @Test
    fun parse_arriveAtAndTibaPukulEta_doesNotTriggerArriveManeuver() {
        val en = GoogleMapsNotificationParser.parse(
            title = "500 m · Continue on Jl. Soekarno Hatta",
            text = "15 min · 7.4 km · Arrive at 14:30",
            subText = "15 min · 7.4 km"
        )!!
        assertEquals(ManeuverDirection.STRAIGHT, en.direction)
        assertEquals("14:30", en.etaText)
        assertEquals("15 min | 7.4 km", en.remainingText)

        val id = GoogleMapsNotificationParser.parse(
            title = "400 m · Lurus terus",
            text = "10 mnt · 3.2 km · Tiba pukul 09.15"
        )!!
        assertEquals(ManeuverDirection.STRAIGHT, id.direction)
        assertEquals("09:15", id.etaText)
    }

    @Test
    fun parse_midRouteTujuanAndSharpIndonesianTurns() {
        val straight = GoogleMapsNotificationParser.parse(
            title = "500 m · Lurus terus",
            text = "Menuju tujuan Alun-alun"
        )!!
        assertEquals(ManeuverDirection.STRAIGHT, straight.direction)

        val sharpLeft = GoogleMapsNotificationParser.parse(
            title = "100 m · Belok tajam ke kiri",
            text = "Jl. Asia Afrika"
        )!!
        assertEquals(ManeuverDirection.SHARP_LEFT, sharpLeft.direction)

        val sharpRight = GoogleMapsNotificationParser.parse(
            title = "80 m · Belok tajam ke kanan",
            text = "Jl. Braga"
        )!!
        assertEquals(ManeuverDirection.SHARP_RIGHT, sharpRight.direction)
    }
}
