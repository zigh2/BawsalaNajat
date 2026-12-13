package app.bawsala

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class ClockTest {
    @Test fun timer() { assertEquals(145201L, parseTimer("1d 16:20:01")); assertNull(parseTimer("abc")) }
    @Test fun reset() {
        assertEquals("2026-12-13", gameDate(Instant.parse("2026-12-14T01:59:00Z"), 2).toString())
        assertEquals("2026-12-14", gameDate(Instant.parse("2026-12-14T02:00:00Z"), 2).toString())
    }
}
