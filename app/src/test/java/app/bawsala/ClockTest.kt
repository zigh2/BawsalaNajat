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
    @Test fun pages() { assertNotNull(nameArea(0.54f, 0.455f)); assertNull(nameArea(0.5f, 0.9f)) }
    @Test fun reset() {
        assertEquals("2026-12-13", gameDate(Instant.parse("2026-12-14T01:59:00Z"), 2).toString())
        assertEquals("2026-12-14", gameDate(Instant.parse("2026-12-14T02:00:00Z"), 2).toString())
    }
}
