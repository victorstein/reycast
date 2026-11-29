package dev.victorstein.reycast.core

import java.time.LocalDate
import java.time.YearMonth

/** A Sunday-first month view padded with the neighbouring months' days to whole weeks. */
object MonthGrid {
    data class Cell(val day: Int, val inMonth: Boolean, val today: Boolean)

    fun of(month: YearMonth, today: LocalDate): List<Cell> {
        val first = month.atDay(1)
        val leading = first.dayOfWeek.value % 7
        val start = first.minusDays(leading.toLong())
        val count = (leading + month.lengthOfMonth() + 6) / 7 * 7
        return List(count) { offset ->
            val date = start.plusDays(offset.toLong())
            Cell(date.dayOfMonth, YearMonth.from(date) == month, date == today)
        }
    }
}
