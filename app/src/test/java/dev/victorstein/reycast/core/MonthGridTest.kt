package dev.victorstein.reycast.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

import java.time.LocalDate
import java.time.YearMonth

class MonthGridTest {
    @Test
    fun november2026StartsSundayFiveRows() {
        val cells = MonthGrid.of(YearMonth.of(2026, 11), LocalDate.of(2026, 11, 29))
        assertEquals(35, cells.size)
        assertEquals(MonthGrid.Cell(1, inMonth = true, today = false), cells[0])
        assertEquals(MonthGrid.Cell(29, inMonth = true, today = true), cells[28])
        assertEquals(MonthGrid.Cell(1, inMonth = false, today = false), cells[30])
        assertEquals(1, cells.count { it.today })
    }

    @Test
    fun saturdayStartNeedsSixRows() {
        val cells = MonthGrid.of(YearMonth.of(2026, 8), LocalDate.of(2026, 1, 1))
        assertEquals(42, cells.size)
        assertEquals(MonthGrid.Cell(26, inMonth = false, today = false), cells[0])
        assertEquals(MonthGrid.Cell(1, inMonth = true, today = false), cells[6])
        assertEquals(0, cells.count { it.today })
    }

    @Test
    fun decemberSpillsIntoJanuary() {
        val cells = MonthGrid.of(YearMonth.of(2026, 12), LocalDate.of(2026, 12, 31))
        assertTrue(cells.last { it.inMonth }.today)
        assertEquals(31, cells.last { it.inMonth }.day)
        assertEquals(0, cells.size % 7)
    }
}
