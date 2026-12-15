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
fun goldAlerts(arms: List<String>, duel: List<String>, reset: Int, now: Instant, lead: Long = 600): List<Pair<Instant, String>> =
    (0L..2L).flatMap { n ->
        val date = gameDate(now, reset).plusDays(n)
        val day = date.dayOfWeek.value - 1
        val themes = duel.getOrNull(day) ?: return@flatMap emptyList<Pair<Instant, String>>()
        (0..5).filter { arms[day][it] in themes }.map {
            slotStart(date, reset, it).minusSeconds(lead) to "${if (lead > 0) "بعد 10 دقائق: " else ""}${THEMES[arms[day][it]]} ★"
        } + (slotStart(date, reset, 6).minusSeconds(lead * 3) to if (lead > 0) "ينتهي يوم المبارزة بعد 30 دقيقة" else "نهاية يوم المبارزة")
    }.filter { it.first > now }

/** 1162001 تعني 1d 16:20:01، ويقبل الصيغة الكاملة أيضاً. */
fun quickTimer(input: String): Long? {
    val s = latinDigits(input).trim()
    if (':' in s) return parseTimer(s)
    if (s.isEmpty() || s.length > 9 || !s.all { it in '0'..'9' }) return null
    val p = s.padStart(6, '0')
    val h = p.dropLast(4).takeLast(2).toInt()
    val m = p.dropLast(2).takeLast(2).toInt()
    val sec = p.takeLast(2).toInt()
    if (h > 23 || m > 59 || sec > 59) return null
    return ((p.dropLast(6).toLongOrNull() ?: 0) * 86400 + h * 3600 + m * 60 + sec).takeIf { it > 0 }
}

fun findDurations(text: String): List<String> =
    Regex("""(?:\d+\s*d\s*)?\d{1,2}:[0-5]\d:[0-5]\d""").findAll(text).map { it.value }.toList()

/** الموعدان التاليان لمهمة متكررة. days أرقام الأيام (1 = الإثنين)، والفارغ يعني يومياً. */
fun taskTimes(time: LocalTime, days: String, now: Instant, zone: ZoneId): List<Instant> =
    (0L..14L).map { now.atZone(zone).toLocalDate().plusDays(it) }
        .filter { days.isEmpty() || it.dayOfWeek.value.toString() in days }
        .map { it.atTime(time).atZone(zone).toInstant() }.filter { it > now }.take(2)

/** لوحة المفاتيح العربية قد تكتب ٠-٩. */
fun latinDigits(s: String) = s.map { if (it.isDigit()) it.digitToInt().digitToChar() else it }.joinToString("")

/** يقبل 21:30 أو 2130. */
fun parseClock(input: String): LocalTime? {
    val s = latinDigits(input).trim()
    val full = when {
        ':' in s -> s
        s.length in 3..4 -> s.dropLast(2) + ":" + s.takeLast(2)
        else -> return null
    }
    return runCatching { LocalTime.parse(full.padStart(5, '0')) }.getOrNull()
}

fun dueAlerts(planned: Set<String>, now: Instant): List<String> = planned
    .filter { now.toEpochMilli() - it.substringBefore('|').toLong() in 0L..3_600_000L }
    .sorted().map { it.substringAfter('|') }

/** عناصر المبارزة "الاسم|النقاط|الأطوار" التي تتقاطع مع طور سباق التسلح. */
fun cross(items: List<String>, theme: Char) = items.filter { theme in it.substringAfterLast('|') }
