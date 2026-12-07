package dev.victorstein.reycast.android

import android.util.AtomicFile
import dev.victorstein.reycast.core.SwitchHistory
import java.io.IOException
import java.util.concurrent.Executor

class SwitchStore(
    private val file: AtomicFile,
    private val writer: Executor,
    excluded: (String) -> Boolean,
) {
    private val excluded = excluded
    private val history: SwitchHistory = try {
        SwitchHistory.parse(String(file.readFully()), excluded)
    } catch (e: IOException) {
        SwitchHistory(excluded)
    }

    fun focused(packageName: String) {
        // Resolved before taking the lock: the first lookup is a binder call, and the key filter's
        // snapshot() on the main thread must never wait for one.
        excluded(packageName)
        synchronized(history) {
            if (history.focused(packageName)) save(history.serialize())
        }
    }

    /** The entries, newest first, and the index the switcher should start on (-1: nothing to switch to). */
    fun snapshot(delta: Int): Pair<List<String>, Int> = synchronized(history) { history.entries() to history.initialSelection(delta) }

    fun remove(packageName: String) {
        synchronized(history) {
            history.remove(packageName)
            save(history.serialize())
        }
    }

    fun sync(open: List<String>) {
        open.forEach { excluded(it) }
        synchronized(history) {
            if (history.sync(open)) save(history.serialize())
        }
    }

    // Queued while holding the lock, so writes reach the file in the order the history changed.
    private fun save(text: String) = writer.execute { file.writeQuietly(text) }
}
