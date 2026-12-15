package app.bawsala

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class ClockTest {
    @Test fun timer() { assertEquals(145201L, parseTimer("1d 16:20:01")); assertNull(parseTimer("abc")) }
    @Test fun alerts() {
        val a = goldAlerts(listOf("CTHRDH"), listOf("HD"), 2, Instant.parse("2026-12-14T02:00:00Z"))
        assertEquals(4, a.size)
        assertEquals(Instant.parse("2026-12-14T09:50:00Z"), a[0].first)
    }
    @Test fun quick() {
        assertEquals(145201L, quickTimer("1162001")); assertNull(quickTimer("9999"))
        assertEquals(listOf("1d 16:20:01"), findDurations("x 1d 16:20:01 y"))
    }
    @Test fun arabicDigits() {
        assertEquals(145201L, quickTimer("١١٦٢٠٠١"))
        assertEquals("21:30", parseClock("٢١٣٠").toString())
    }
    @Test fun sameTimeAlerts() {
        assertEquals(listOf("a", "b"), dueAlerts(setOf("1000|a", "1000|b", "9000|c"), Instant.ofEpochMilli(2000)))
    }
    @Test fun crossing() { assertEquals(listOf("a|1|CRT"), cross(listOf("a|1|CRT", "b|2|"), 'R')) }
    @Test fun reset() {
        assertEquals("2026-12-13", gameDate(Instant.parse("2026-12-14T01:59:00Z"), 2).toString())
        assertEquals("2026-12-14", gameDate(Instant.parse("2026-12-14T02:00:00Z"), 2).toString())
    }
}
