package com.evspeed.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutePointCodecTest {

    @Test
    fun `empty list encodes and decodes cleanly`() {
        val encoded = RoutePointCodec.encode(emptyList())
        assertEquals("[]", encoded)
        assertTrue(RoutePointCodec.decode(encoded).isEmpty())
    }

    @Test
    fun `round trip preserves coordinates speed and timestamps`() {
        val points = listOf(
            RoutePoint(lat = -6.872204, lng = 107.542211, speedKmh = 42.5f, timestampMillis = 1_700_000_000_000L),
            RoutePoint(lat = -6.811500, lng = 107.617200, speedKmh = 51.25f, timestampMillis = 1_700_000_060_000L)
        )
        val encoded = RoutePointCodec.encode(points)
        val decoded = RoutePointCodec.decode(encoded)

        assertEquals(2, decoded.size)
        assertEquals(-6.872204, decoded[0].lat, 1e-6)
        assertEquals(107.542211, decoded[0].lng, 1e-6)
        assertEquals(42.5f, decoded[0].speedKmh, 0.01f)
        assertEquals(1_700_000_000_000L, decoded[0].timestampMillis)

        assertEquals(-6.811500, decoded[1].lat, 1e-6)
        assertEquals(107.617200, decoded[1].lng, 1e-6)
        assertEquals(51.25f, decoded[1].speedKmh, 0.01f)
        assertEquals(1_700_000_060_000L, decoded[1].timestampMillis)
    }
}
