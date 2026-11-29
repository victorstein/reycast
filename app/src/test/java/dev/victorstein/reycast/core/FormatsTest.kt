package dev.victorstein.reycast.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FormatsTest {
    @Test
    fun gb() = assertEquals("7.1", Formats.gb((7.1 * 1024 * 1024 * 1024).toLong()))

    @Test
    fun speed() {
        assertEquals("0 B/s", Formats.speed(0))
        assertEquals("512 B/s", Formats.speed(512))
        assertEquals("180 KB/s", Formats.speed(180 * 1024))
        assertEquals("2.4 MB/s", Formats.speed((2.4 * 1024 * 1024).toLong()))
    }

    @Test
    fun uptime() {
        assertEquals("12m", Formats.uptime(12 * 60_000L))
        assertEquals("5h 12m", Formats.uptime((5 * 60 + 12) * 60_000L))
        assertEquals("3d 14h", Formats.uptime(((3 * 24 + 14) * 60 + 5) * 60_000L))
    }

    @Test
    fun mmssRoundsUp() {
        assertEquals("25:00", Formats.mmss(1500_000))
        assertEquals("00:59", Formats.mmss(58_001))
        assertEquals("00:00", Formats.mmss(0))
    }
}
