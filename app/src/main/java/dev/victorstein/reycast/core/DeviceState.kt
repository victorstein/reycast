package dev.victorstein.reycast.core

enum class BluetoothState { Off, On, Connected }

/** [wifiLevel] is null when not connected to Wi‑Fi. */
data class DeviceState(
    val batteryPercent: Int,
    val charging: Boolean,
    val wifiLevel: Int?,
    val wifiMaxLevel: Int,
    val bluetooth: BluetoothState,
    val volumePercent: Int,
    val muted: Boolean,
    val headphones: Boolean,
)
