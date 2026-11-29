package dev.victorstein.reycast.core

import org.junit.Assert.assertEquals
import org.junit.Test

class BarGlyphsTest {
    private fun g(cp: Int) = String(Character.toChars(cp))

    @Test
    fun batteryEmptyAndFull() {
        assertEquals(g(0xF007A), BarGlyphs.battery(0, charging = false))
        assertEquals(g(0xF0079), BarGlyphs.battery(100, charging = false))
        assertEquals(g(0xF0085), BarGlyphs.battery(100, charging = true))
    }

    @Test
    fun batteryHalfIsMiddleIcon() = assertEquals(g(0xF007F), BarGlyphs.battery(50, false))

    @Test
    fun batteryOutOfRangeIsClamped() {
        assertEquals(g(0xF007A), BarGlyphs.battery(-5, false))
        assertEquals(g(0xF0079), BarGlyphs.battery(140, false))
    }

    @Test
    fun wifiNullIsDisconnected() = assertEquals(g(0xF092E), BarGlyphs.wifi(null, 4))

    @Test
    fun wifiLevels() {
        assertEquals(g(0xF092F), BarGlyphs.wifi(0, 4))
        assertEquals(g(0xF0928), BarGlyphs.wifi(4, 4))
        assertEquals(g(0xF0928), BarGlyphs.wifi(9, 4))
        assertEquals(g(0xF0922), BarGlyphs.wifi(2, 4))
    }

    @Test
    fun bluetoothStates() {
        assertEquals(g(0xF00B2), BarGlyphs.bluetooth(BluetoothState.Off))
        assertEquals(g(0xF294), BarGlyphs.bluetooth(BluetoothState.On))
        assertEquals(g(0xF00B1), BarGlyphs.bluetooth(BluetoothState.Connected))
    }

    @Test
    fun volumeMutedWinsOverHeadphones() = assertEquals(g(0xEEE8), BarGlyphs.volume(80, muted = true, headphones = true))

    @Test
    fun volumeHeadphones() = assertEquals(g(0xF025), BarGlyphs.volume(80, muted = false, headphones = true))

    @Test
    fun volumeSteps() {
        assertEquals(g(0xF026), BarGlyphs.volume(10, false, false))
        assertEquals(g(0xF027), BarGlyphs.volume(50, false, false))
        assertEquals(g(0xF028), BarGlyphs.volume(90, false, false))
    }

    @Test
    fun statusOrderAndBatteryText() {
        val s = BarGlyphs.status(DeviceState(87, false, 4, 4, BluetoothState.On, 50, false, false))
        assertEquals("${g(0xF294)}  ${g(0xF0928)}  ${g(0xF027)}  87% ${g(0xF0082)}", s)
    }
}
