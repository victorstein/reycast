package dev.victorstein.reycast.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

class AgendaTest {
    private val zone = ZoneId.of("America/Chicago")
    private val now = ZonedDateTime.of(2026, 11, 29, 14, 0, 0, 0, zone)

    private fun at(day: Int, hour: Int, minute: Int = 0) =
        ZonedDateTime.of(2026, 11, day, hour, minute, 0, 0, zone).toInstant().toEpochMilli()

    private fun timed(id: Long, beginMs: Long, endMs: Long) = Agenda.Event(id, "e$id", beginMs, endMs, allDay = false, color = 0)

    private fun allDay(id: Long, utcDate: String) = Instant.parse("${utcDate}T00:00:00Z").toEpochMilli().let {
        Agenda.Event(id, "a$id", it, it + 86_400_000, allDay = true, color = 0)
    }

    @Test
    fun tomorrowsAllDayEventIsNotToday() {
        val lines = Agenda.today(listOf(allDay(1, "2026-11-30"), allDay(2, "2026-11-29")), now)
        assertEquals(listOf(2L), lines.map { it.event.id })
        assertEquals("all day", lines.single().time)
    }

    @Test
    fun allDayFirstThenByStart() {
        val lines = Agenda.today(listOf(timed(1, at(29, 16), at(29, 17)), timed(2, at(29, 9), at(29, 10)), allDay(3, "2026-11-29")), now)
        assertEquals(listOf("all day", "09:00", "16:00"), lines.map { it.time })
    }

    @Test
    fun pastFlag() {
        val lines = Agenda.today(listOf(timed(1, at(29, 9), at(29, 10)), timed(2, at(29, 13, 30), at(29, 15))), now)
        assertTrue(lines[0].past)
        assertFalse(lines[1].past)
    }

    @Test
    fun excludesOtherDays() {
        val lines = Agenda.today(listOf(timed(1, at(28, 10), at(28, 11)), timed(2, at(28, 23), at(29, 1))), now)
        assertEquals(listOf(2L), lines.map { it.event.id })
    }

    @Test
    fun trimsEarliestEndedFirst() {
        val events = listOf(8, 9, 10, 11, 15, 16, 17).mapIndexed { i, h -> timed(i.toLong(), at(29, h), at(29, h, 30)) }
        assertEquals(listOf("10:00", "11:00", "15:00", "16:00", "17:00"), Agenda.today(events, now).map { it.time })
    }
}
