package dev.victorstein.reycast.android

import android.app.ActivityManager
import android.content.Context
import android.net.TrafficStats
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock

/** Memory, storage, network speed and uptime for the dashboard's System and About cards. */
class SystemStats(context: Context) {
    data class Snapshot(
        val memUsed: Long,
        val memTotal: Long,
        val storageUsed: Long,
        val storageTotal: Long,
        val rxPerSec: Long,
        val txPerSec: Long,
        val uptimeMs: Long,
    )

    private val activityManager = context.getSystemService(ActivityManager::class.java)
    private var lastRx = 0L
    private var lastTx = 0L
    private var lastSampleMs = 0L

    fun sample(): Snapshot {
        val memory = ActivityManager.MemoryInfo().also(activityManager::getMemoryInfo)
        val storage = StatFs(Environment.getDataDirectory().path)
        val now = SystemClock.elapsedRealtime()
        val rx = TrafficStats.getTotalRxBytes()
        val tx = TrafficStats.getTotalTxBytes()
        val elapsed = now - lastSampleMs
        val first = lastSampleMs == 0L || elapsed <= 0
        val snapshot = Snapshot(
            memUsed = memory.totalMem - memory.availMem,
            memTotal = memory.totalMem,
            storageUsed = storage.totalBytes - storage.availableBytes,
            storageTotal = storage.totalBytes,
            rxPerSec = if (first) 0 else ((rx - lastRx) * 1000 / elapsed).coerceAtLeast(0),
            txPerSec = if (first) 0 else ((tx - lastTx) * 1000 / elapsed).coerceAtLeast(0),
            uptimeMs = now,
        )
        lastRx = rx
        lastTx = tx
        lastSampleMs = now
        return snapshot
    }
}
