package dev.victorstein.reycast.core

/** Nerd Font glyphs from Omarchy's Waybar config (config/waybar/config.jsonc). */
object BarGlyphs {
    val MARK = glyph(0xF0349)

    private val BATTERY = glyphs(0xF007A, 0xF007B, 0xF007C, 0xF007D, 0xF007E, 0xF007F, 0xF0080, 0xF0081, 0xF0082, 0xF0079)
    private val BATTERY_CHARGING = glyphs(0xF089C, 0xF0086, 0xF0087, 0xF0088, 0xF089D, 0xF0089, 0xF089E, 0xF008A, 0xF008B, 0xF0085)
    private val WIFI = glyphs(0xF092F, 0xF091F, 0xF0922, 0xF0925, 0xF0928)
    private val WIFI_DISCONNECTED = glyph(0xF092E)
    private val VOLUME = glyphs(0xF026, 0xF027, 0xF028)
    private val VOLUME_MUTED = glyph(0xEEE8)
    private val HEADPHONES = glyph(0xF025)

    fun battery(percent: Int, charging: Boolean): String =
        (if (charging) BATTERY_CHARGING else BATTERY).let { it[waybarIndex(percent, it.size)] }

    fun wifi(level: Int?, maxLevel: Int): String {
        if (level == null || maxLevel <= 0) return WIFI_DISCONNECTED
        return WIFI[(level.coerceIn(0, maxLevel) * WIFI.lastIndex + maxLevel / 2) / maxLevel]
    }

    fun bluetooth(state: BluetoothState): String = when (state) {
        BluetoothState.Off -> glyph(0xF00B2)
        BluetoothState.On -> glyph(0xF294)
        BluetoothState.Connected -> glyph(0xF00B1)
    }

    fun volume(percent: Int, muted: Boolean, headphones: Boolean): String = when {
        muted -> VOLUME_MUTED
        headphones -> HEADPHONES
        else -> VOLUME[waybarIndex(percent, VOLUME.size)]
    }

    fun status(state: DeviceState): String = listOf(
        bluetooth(state.bluetooth),
        wifi(state.wifiLevel, state.wifiMaxLevel),
        volume(state.volumePercent, state.muted, state.headphones),
        "${state.batteryPercent}% ${battery(state.batteryPercent, state.charging)}",
    ).joinToString("  ")

    private fun waybarIndex(percent: Int, count: Int) = (percent.coerceIn(0, 100) * (count - 1) + 50) / 100

    private fun glyph(codepoint: Int) = String(Character.toChars(codepoint))

    private fun glyphs(vararg codepoints: Int) = codepoints.map(::glyph)
}
