package dev.victorstein.reycast.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/** Which calendar events belong on the dashboard's Today card, in what order. */
object Agenda {
    data class Event(val id: Long, val title: String, val beginMs: Long, val endMs: Long, val allDay: Boolean, val color: Int)
    data class Line(val event: Event, val time: String, val past: Boolean)

    private val TIME = DateTimeFormatter.ofPattern("HH:mm")

    fun today(events: List<Event>, now: ZonedDateTime, max: Int = 5): List<Line> {
        val day = now.toLocalDate()
        val startMs = day.atStartOfDay(now.zone).toInstant().toEpochMilli()
        val endMs = day.plusDays(1).atStartOfDay(now.zone).toInstant().toEpochMilli()
        val nowMs = now.toInstant().toEpochMilli()
        val lines = events
            .filter { if (it.allDay) utcDate(it.beginMs) == day else it.beginMs < endMs && it.endMs > startMs }
            .sortedWith(compareBy<Event>({ !it.allDay }, { if (it.allDay) 0L else it.beginMs }, { it.title }))
            .map { Line(it, time(it, now), past = !it.allDay && it.endMs <= nowMs) }
            .toMutableList()
        while (lines.size > max) {
            val earliestEnded = lines.filter { it.past }.minByOrNull { it.event.endMs } ?: break
            lines.remove(earliestEnded)
        }
        return lines.take(max)
    }

    // All-day events are stored at UTC midnight; west of UTC, tomorrow's would otherwise start this evening.
    private fun utcDate(ms: Long): LocalDate = LocalDate.ofInstant(Instant.ofEpochMilli(ms), ZoneOffset.UTC)

    private fun time(event: Event, now: ZonedDateTime): String =
        if (event.allDay) "all day" else Instant.ofEpochMilli(event.beginMs).atZone(now.zone).format(TIME)
}
