package dev.victorstein.reycast.core

/** Apps in the order they last had focus, newest first, for the Cmd+Tab switcher. One entry per package. */
class SwitchHistory(private val excluded: (String) -> Boolean) {
    private val order = ArrayList<String>()

    var currentFocus: String? = null
        private set

    /** Returns true when the order changed, i.e. it needs saving. */
    fun focused(packageName: String): Boolean {
        currentFocus = packageName
        if (excluded(packageName) || order.firstOrNull() == packageName) return false
        order.remove(packageName)
        order.add(0, packageName)
        while (order.size > MAX_ENTRIES) order.removeAt(order.lastIndex)
        return true
    }

    fun entries(): List<String> = order.toList()

    fun remove(packageName: String) {
        order.remove(packageName)
    }

    /** Keeps only [open] apps, appending open ones never focused. Returns true when the order changed. */
    fun sync(open: List<String>): Boolean {
        val before = order.toList()
        order.retainAll(open.toSet())
        open.filter { it !in order && !excluded(it) }.forEach { order.add(it) }
        while (order.size > MAX_ENTRIES) order.removeAt(order.lastIndex)
        return order != before
    }

    /** Forwards: the newest app you are not in. Backwards: the oldest one. -1 when there is none. */
    fun initialSelection(delta: Int = +1): Int =
        if (delta < 0) order.indexOfLast { it != currentFocus } else order.indexOfFirst { it != currentFocus }

    fun serialize(): String = order.joinToString("\n")

    companion object {
        const val MAX_ENTRIES = 20

        fun parse(text: String, excluded: (String) -> Boolean): SwitchHistory {
            val history = SwitchHistory(excluded)
            text.lineSequence().map(String::trim)
                .filter { it.isNotEmpty() && !excluded(it) }
                .distinct()
                .take(MAX_ENTRIES)
                .forEach { history.order.add(it) }
            return history
        }

        fun step(index: Int, delta: Int, size: Int): Int = Math.floorMod(index + delta, size)
    }
}
