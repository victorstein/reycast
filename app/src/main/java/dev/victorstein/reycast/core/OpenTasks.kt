package dev.victorstein.reycast.core

/**
 * Packages with a live task (on screen or minimized), from `dumpsys activity activities`, top to bottom.
 * Closed apps that only linger in Recents are not in that dump.
 */
object OpenTasks {
    // shortcut: parses dumpsys text, the only unprivileged view of minimized tasks; recheck on a major Android update.
    private val activityRecord = Regex("""\* Hist\s+#\d+: ActivityRecord\{\S+ u\d+ ([^/\s]+)/""")

    fun parse(dump: String): List<String> =
        activityRecord.findAll(dump).map { it.groupValues[1] }.distinct().toList()
}
