package app.bawsala

import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import java.time.*
import java.time.format.DateTimeFormatter

/** مهمة يومية، وأيام المبارزة التي تُحسب فيها (فارغ = بلا نقاط معروفة). */
private val DAILY = listOf("مهام الرادار" to "135", "الشاحنة UR" to "26", "المهمة السرية UR" to "26",
    "الحيوية المجانية" to "", "مساعدة التحالف" to "", "الصندوق الذهبي (18 شارة)" to "")

private fun duelItems(data: JSONObject, day: Int): List<String> =
    data.getJSONArray("items").optJSONArray(day)?.let { a -> List(a.length()) { a.getString(it) } } ?: emptyList()

private fun line(item: String) = item.split('|').let { "• ${it[0]}: ${it[1]}" }

private fun clock(i: Instant) = DateTimeFormatter.ofPattern("HH:mm").format(i.atZone(ZoneId.systemDefault()))

@Composable
private fun Slot(data: JSONObject, date: LocalDate, reset: Int, i: Int, now: Instant) {
    val day = date.dayOfWeek.value - 1
    val theme = data.getJSONArray("arms").getString(day)[i]
    val match = cross(duelItems(data, day), theme)
    val current = now >= slotStart(date, reset, i) && now < slotStart(date, reset, i + 1)
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor =
        if (match.isNotEmpty()) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(12.dp)) {
            Text("${clock(slotStart(date, reset, i))}  ${THEMES[theme]}${if (match.isNotEmpty()) "  ★" else ""}${if (current) "  ← الآن" else ""}",
                style = MaterialTheme.typography.titleMedium)
            match.forEach { Text(line(it)) }
            if (theme == 'C') Text("سباق التسلح: قوة +1 = نقطة، دقيقة تسريع = 10", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun Head(text: String) = Text(text, style = MaterialTheme.typography.titleLarge)

@Composable
fun Home(data: JSONObject, prefs: SharedPreferences, now: Instant, changed: () -> Unit) {
    val reset = prefs.getInt("reset", data.getInt("resetUtcHour"))
    val date = gameDate(now, reset)
    val day = date.dayOfWeek.value - 1
    val slot = (Duration.between(slotStart(date, reset, 0), now).seconds / 14400).toInt().coerceIn(0, 5)
    val items = duelItems(data, day)
    val arms = data.getJSONArray("arms").getString(day)

    Head("مبارزة اليوم: ${data.getJSONArray("duel").optJSONArray(day)?.getString(0) ?: "لا توجد"}")
    Text("ينتهي الطور الحالي بعد ${fmt(Duration.between(now, slotStart(date, reset, slot + 1)).seconds)}")
    Slot(data, date, reset, slot, now)
    (slot + 1..5).firstOrNull { cross(items, arms[it]).isNotEmpty() }?.let {
        Text("التقاطع التالي:")
        Slot(data, date, reset, it, now)
    }

    Head("التالي")
    events(data, prefs, now, 12).filter { it.at > now }.take(4).forEach { TRow(it, now) }

    Head("مهام اليوم")
    val done = prefs.items("done").filter { it.startsWith("$date|") }.toSet()
    val mine = prefs.items("tasks").map { it.split('|', limit = 3) }
        .filter { it[1].isEmpty() || "${day + 1}" in it[1] }.map { it[2] to "" }
    (DAILY + mine).forEach { (name, days) ->
        val key = "$date|$name"
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(key in done, { on -> prefs.edit().putStringSet("done", if (on) done + key else done - key).apply(); changed() })
            Column {
                Text(name)
                if (days.isNotEmpty()) Text(
                    if ("${day + 1}" in days) "★ تُحسب في المبارزة اليوم" else "نقاطها أيام: ${days.map { DAYS[it - '1'] }.joinToString("، ")}",
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }

    Head("أقرب المؤقتات")
    val timers = prefs.items("timers").map { it.substringBefore('|').toLong() to it.substringAfter('|') }
        .filter { it.first > now.epochSecond }.sortedBy { it.first }
    if (timers.isEmpty()) Text("لا مؤقتات، أضفها من «مؤقتاتي».")
    timers.take(3).forEach { Text("${it.second}: ${fmt(it.first - now.epochSecond)}") }

    Head("الموسم")
    val season = data.getJSONArray("season")
    for (i in 0 until season.length()) {
        val e = season.getJSONArray(i)
        val d = java.time.temporal.ChronoUnit.DAYS.between(date, LocalDate.parse(e.getString(1)))
        if (d >= 0) Text("${e.getString(0)}: ${if (d == 0L) "اليوم" else "بعد $d يوم"}")
    }
    fun shift(by: Int) { prefs.edit().putInt("reset", (reset + by).mod(24)).apply(); changed() }
    Text("بداية يوم اللعبة: ${clock(slotStart(date, reset, 0))}")
    Row { TextButton({ shift(-1) }) { Text("−ساعة") }; TextButton({ shift(1) }) { Text("+ساعة") } }
}

@Composable
fun Cross(data: JSONObject, prefs: SharedPreferences, now: Instant) {
    val reset = prefs.getInt("reset", data.getInt("resetUtcHour"))
    val today = gameDate(now, reset)
    var day by remember { mutableIntStateOf(today.dayOfWeek.value - 1) }
    val date = today.plusDays((day - (today.dayOfWeek.value - 1)).mod(7).toLong())
    Chips(DAYS, { it == day }) { day = it }
    Head(data.getJSONArray("duel").optJSONArray(day)?.getString(0) ?: "لا توجد مبارزة")
    for (i in 0..5) Slot(data, date, reset, i, now)
    val any = duelItems(data, day).filter { it.endsWith('|') }
    if (any.isNotEmpty()) {
        Head("نقاط المبارزة في أي وقت")
        any.forEach { Text(line(it)) }
    }
    Text("التقاطع مبني على اسم الطور. جدول نقاط السباق المؤكد متوفر لبناء المدينة فقط.", style = MaterialTheme.typography.bodySmall)
}

private class Ev(val at: Instant, val text: String, val kind: Int)

/** كل ما يحدث من بداية الطور الحالي حتى [hours] ساعة: أطوار، نقاط المبارزة، مؤقتات، مهام، الموسم. */
private fun events(data: JSONObject, prefs: SharedPreferences, now: Instant, hours: Long): List<Ev> {
    val reset = prefs.getInt("reset", data.getInt("resetUtcHour"))
    val arms = data.getJSONArray("arms"); val duel = data.getJSONArray("duel")
    val gd = gameDate(now, reset)
    val out = mutableListOf<Ev>()
    for (n in -1L..3L) {
        val date = gd.plusDays(n); val day = date.dayOfWeek.value - 1
        val items = duelItems(data, day)
        for (i in 0..5) {
            val t = arms.getString(day)[i]; val m = cross(items, t)
            out += Ev(slotStart(date, reset, i), "${THEMES[t]}" + if (m.isEmpty()) "" else " ★ " + m.joinToString("، ") { it.substringBefore('|') }, if (m.isEmpty()) 0 else 1)
        }
        out += Ev(slotStart(date, reset, 0), "بداية يوم المبارزة: ${duel.optJSONArray(day)?.getString(0) ?: "راحة"}", 4)
    }
    prefs.items("timers").forEach { out += Ev(Instant.ofEpochSecond(it.substringBefore('|').toLong()), "ينتهي: ${it.substringAfter('|')}", 2) }
    prefs.items("tasks").forEach {
        val (time, days, name) = it.split('|', limit = 3)
        taskTimes(LocalTime.parse(time), days, now, ZoneId.systemDefault()).forEach { at -> out += Ev(at, name, 3) }
    }
    val season = data.getJSONArray("season")
    for (i in 0 until season.length()) season.getJSONArray(i).let { out += Ev(slotStart(LocalDate.parse(it.getString(1)), reset, 0), "الموسم: ${it.getString(0)}", 4) }
    val slot = (Duration.between(slotStart(gd, reset, 0), now).seconds / 14400).toInt().coerceIn(0, 5)
    return out.filter { it.at >= slotStart(gd, reset, slot) && it.at < now.plusSeconds(hours * 3600) }.sortedBy { it.at }
}

@Composable
private fun TRow(e: Ev, now: Instant) {
    val zone = ZoneId.systemDefault()
    val past = e.at <= now
    val c = MaterialTheme.colorScheme
    val color = when (e.kind) { 1 -> c.primary; 2 -> c.error; 3 -> c.tertiary; 4 -> c.secondary; else -> c.outline }
    val t = e.at.atZone(zone)
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(DateTimeFormatter.ofPattern("HH:mm").format(t) + if (t.toLocalDate() != LocalDate.now(zone)) "\n" + DAYS[t.dayOfWeek.value - 1] else "", Modifier.width(56.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("●", color = color)
            Box(Modifier.width(2.dp).weight(1f).background(color.copy(alpha = 0.4f)))
        }
        Column(Modifier.padding(bottom = 12.dp)) {
            Text(e.text + if (past) "  ← الآن" else "")
            if (!past) Text("بعد ${fmt(Duration.between(now, e.at).seconds)}", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun Timeline(data: JSONObject, prefs: SharedPreferences, now: Instant) {
    Head("الخط الزمني: الـ36 ساعة القادمة")
    Text("● أزرق: طور ★ يتقاطع مع المبارزة   ● أحمر: مؤقت   ● آخر: مهمة   ● ثانوي: يوم جديد أو الموسم", style = MaterialTheme.typography.bodySmall)
    events(data, prefs, now, 36).forEach { TRow(it, now) }
}
