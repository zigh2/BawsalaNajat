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

/** 10 minutes before each matching arms-race slot, and 30 minutes before a duel day ends. */
fun goldAlerts(arms: List<String>, duel: List<String>, reset: Int, now: Instant): List<Pair<Instant, String>> =
    (0L..2L).flatMap { n ->
        val date = gameDate(now, reset).plusDays(n)
        val day = date.dayOfWeek.value - 1
        val themes = duel.getOrNull(day) ?: return@flatMap emptyList<Pair<Instant, String>>()
        (0..5).filter { arms[day][it] in themes }.map {
            slotStart(date, reset, it).minusSeconds(600) to "بعد 10 دقائق: ${THEMES[arms[day][it]]} ★"
        } + (slotStart(date, reset, 6).minusSeconds(1800) to "ينتهي يوم المبارزة بعد 30 دقيقة")
    }.filter { it.first > now }

/** منطقة اسم البطل (كنِسب) بحسب موضع رقم القوة: صفحة المهارة أو السمات. */
fun nameArea(x: Float, y: Float): FloatArray? = when {
    y in 0.43f..0.48f && x in 0.40f..0.68f -> floatArrayOf(0.29f, 0.078f, 0.71f, 0.101f)
    y in 0.27f..0.31f && x in 0.60f..0.86f -> floatArrayOf(0.65f, 0.249f, 0.93f, 0.273f)
    else -> null
}
