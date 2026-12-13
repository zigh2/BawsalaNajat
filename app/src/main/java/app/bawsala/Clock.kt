package app.bawsala

import java.time.*

val THEMES = mapOf('C' to "بناء المدينة", 'T' to "تدريب القوات", 'R' to "بحث التقنية", 'H' to "ترقية البطل", 'D' to "تعزيز الدرون")

fun gameDate(now: Instant, resetUtc: Int): LocalDate = now.minusSeconds(resetUtc * 3600L).atZone(ZoneOffset.UTC).toLocalDate()
fun slotStart(date: LocalDate, resetUtc: Int, i: Int): Instant = date.atTime(resetUtc, 0).toInstant(ZoneOffset.UTC).plusSeconds(i * 14400L)

fun parseTimer(s: String): Long? {
    val m = Regex("""(?:(\d+)d\s*)?(\d{1,2}):([0-5]\d):([0-5]\d)""").matchEntire(s.trim()) ?: return null
    val (d, h, min, sec) = m.destructured
    return (d.toLongOrNull() ?: 0) * 86400 + h.toLong() * 3600 + min.toLong() * 60 + sec.toLong()
}

fun fmt(s: Long): String {
    val t = "%02d:%02d:%02d".format(java.util.Locale.US, s % 86400 / 3600, s % 3600 / 60, s % 60)
    return if (s >= 86400) "${s / 86400}d $t" else t
}
