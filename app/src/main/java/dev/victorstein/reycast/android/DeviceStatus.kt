package dev.victorstein.reycast.android

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import dev.victorstein.reycast.core.BluetoothState
import dev.victorstein.reycast.core.DeviceState

/** Live battery, Wi‑Fi, Bluetooth and volume state for the desktop bar, delivered on the main thread. */
class DeviceStatus(private val context: Context, private val onChange: (DeviceState) -> Unit) {
    private val handler = Handler(Looper.getMainLooper())
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)
    private val wifiManager = context.getSystemService(WifiManager::class.java)
    private val audio = context.getSystemService(AudioManager::class.java)
    private val bluetoothAdapter = context.getSystemService(BluetoothManager::class.java)?.adapter
    private var wifiLevel: Int? = null
    private var started = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = refresh()
    }

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            val level = (caps.transportInfo as? WifiInfo)?.rssi?.let(wifiManager::calculateSignalLevel)
            handler.post {
                wifiLevel = level
                refresh()
            }
        }

        override fun onLost(network: Network) {
            handler.post {
                wifiLevel = null
                refresh()
            }
        }
    }

    private val audioDevices = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) = refresh()
        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) = refresh()
    }

    fun start() {
        if (started) return
        started = true
        // The callback only reports networks that exist now, never the loss of one that went while stopped.
        wifiLevel = null
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED)
            addAction(VOLUME_CHANGED_ACTION)
            addAction(STREAM_MUTE_CHANGED_ACTION)
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
        }
        // Exported because the volume broadcast isn't a protected system one; a forged one only triggers a re-read.
        context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        // Not the default network: with Tailscale on, this app's default is the VPN, which carries no Wi‑Fi signal.
        val wifi = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build()
        connectivity.registerNetworkCallback(wifi, networkCallback, handler)
        audio.registerAudioDeviceCallback(audioDevices, handler)
        refresh()
    }

    fun stop() {
        if (!started) return
        started = false
        context.unregisterReceiver(receiver)
        connectivity.unregisterNetworkCallback(networkCallback)
        audio.unregisterAudioDeviceCallback(audioDevices)
    }

    private fun refresh() {
        if (!started) return
        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = battery?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val maxVolume = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        onChange(
            DeviceState(
                batteryPercent = if (level < 0) 0 else level * 100 / scale.coerceAtLeast(1),
                charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL,
                wifiLevel = wifiLevel,
                wifiMaxLevel = wifiManager.maxSignalLevel,
                bluetooth = bluetoothState(),
                volumePercent = audio.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / maxVolume,
                muted = audio.isStreamMute(AudioManager.STREAM_MUSIC),
                headphones = audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.type in HEADPHONE_TYPES },
            ),
        )
    }

    // BLUETOOTH_CONNECT is missing when the app was installed without scripts/install.sh.
    private fun bluetoothState(): BluetoothState = try {
        val adapter = bluetoothAdapter
        when {
            adapter == null || !adapter.isEnabled -> BluetoothState.Off
            CONNECTED_PROFILES.any { adapter.getProfileConnectionState(it) == BluetoothProfile.STATE_CONNECTED } ->
                BluetoothState.Connected
            else -> BluetoothState.On
        }
    } catch (e: SecurityException) {
        BluetoothState.Off
    }

    private companion object {
        const val VOLUME_CHANGED_ACTION = "android.media.VOLUME_CHANGED_ACTION"
        // Muting sends only this one, not VOLUME_CHANGED_ACTION.
        const val STREAM_MUTE_CHANGED_ACTION = "android.media.STREAM_MUTE_CHANGED_ACTION"
        val CONNECTED_PROFILES = listOf(BluetoothProfile.A2DP, BluetoothProfile.HEADSET)
        val HEADPHONE_TYPES = setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
        )
    }
}
