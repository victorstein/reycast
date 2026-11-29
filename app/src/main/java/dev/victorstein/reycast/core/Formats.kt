package dev.victorstein.reycast.core

import java.util.Locale

object Formats {
    private const val KB = 1024L
    private const val MB = KB * 1024
    private const val GB = MB * 1024

    fun gb(bytes: Long): String = String.format(Locale.US, "%.1f", bytes.toDouble() / GB)

    fun speed(bytesPerSecond: Long): String = when {
        bytesPerSecond >= MB -> String.format(Locale.US, "%.1f MB/s", bytesPerSecond.toDouble() / MB)
        bytesPerSecond >= KB -> "${bytesPerSecond / KB} KB/s"
        else -> "$bytesPerSecond B/s"
    }

    fun uptime(ms: Long): String {
        val minutes = ms / 60_000
        val hours = minutes / 60
        val days = hours / 24
        return when {
            days > 0 -> "${days}d ${hours % 24}h"
            hours > 0 -> "${hours}h ${minutes % 60}m"
            else -> "${minutes}m"
        }
    }

    // Rounded up, so a countdown shows 00:01 until it is really over.
    fun mmss(ms: Long): String {
        val seconds = (ms.coerceAtLeast(0) + 999) / 1000
        return String.format(Locale.US, "%02d:%02d", seconds / 60, seconds % 60)
    }
}
