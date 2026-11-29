package dev.victorstein.reycast.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GreetingTest {
    @Test
    fun boundaries() {
        assertEquals("Good night", Greeting.forHour(4))
        assertEquals("Good morning", Greeting.forHour(5))
        assertEquals("Good morning", Greeting.forHour(11))
        assertEquals("Good afternoon", Greeting.forHour(12))
        assertEquals("Good afternoon", Greeting.forHour(17))
        assertEquals("Good evening", Greeting.forHour(18))
        assertEquals("Good evening", Greeting.forHour(21))
        assertEquals("Good night", Greeting.forHour(22))
        assertEquals("Good night", Greeting.forHour(0))
    }
}
