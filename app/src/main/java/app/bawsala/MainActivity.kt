package app.bawsala

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.time.*
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

class MainActivity : ComponentActivity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val data = JSONObject(assets.open("data.json").bufferedReader().readText())
        if (android.os.Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        val prefs = getSharedPreferences("p", MODE_PRIVATE)
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme(darkColorScheme()) {
                    Surface(Modifier.fillMaxSize()) { Screen(data, prefs) }
                }
            }
        }
    }
}

@Composable
fun Screen(data: JSONObject, prefs: android.content.SharedPreferences) {
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) { while (true) { now = Instant.now(); delay(1000) } }
    var reset by remember { mutableIntStateOf(prefs.getInt("reset", data.getInt("resetUtcHour"))) }
    var timers by remember { mutableStateOf(prefs.getStringSet("timers", emptySet())!!.toSet()) }
    var name by remember { mutableStateOf("") }
    var left by remember { mutableStateOf("") }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(reset, timers) { scheduleAlerts(ctx) }
    fun save(t: Set<String>) { timers = t; prefs.edit().putStringSet("timers", t).apply() }
    fun shift(by: Int) { reset = (reset + by).mod(24); prefs.edit().putInt("reset", reset).apply() }

    val date = gameDate(now, reset)
    val day = date.dayOfWeek.value - 1
    val duel = data.getJSONArray("duel").optJSONArray(day)
    val arms = data.getJSONArray("arms").getString(day)
    val hm = DateTimeFormatter.ofPattern("HH:mm")
    fun local(i: Instant) = hm.format(i.atZone(ZoneId.systemDefault()))

    LazyColumn(Modifier.safeDrawingPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text("بوصلة النجاة", style = MaterialTheme.typography.headlineMedium)
            Text("مبارزة اليوم: ${duel?.getString(0) ?: "لا توجد"}")
            Text("نهاية اليوم بعد ${fmt(Duration.between(now, slotStart(date, reset, 6)).seconds)}")
            Row {
                Text("بداية اليوم: ${local(slotStart(date, reset, 0))}  ", Modifier.padding(top = 12.dp))
                TextButton({ shift(-1) }) { Text("−ساعة") }
                TextButton({ shift(1) }) { Text("+ساعة") }
            }
        }
        items(6) { i ->
            val from = slotStart(date, reset, i)
            val to = slotStart(date, reset, i + 1)
            val gold = duel != null && arms[i] in duel.getString(1)
            val current = now >= from && now < to
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(
                containerColor = if (gold) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)) {
                Text("${local(from)}  ${THEMES[arms[i]]}${if (gold) "  ★" else ""}${if (current) "  ← الآن" else ""}", Modifier.padding(12.dp))
            }
        }
        item { Text("الموسم VII", style = MaterialTheme.typography.titleLarge) }
        val season: JSONArray = data.getJSONArray("season")
        items(season.length()) { i ->
            val e = season.getJSONArray(i)
            val d = ChronoUnit.DAYS.between(date, LocalDate.parse(e.getString(1)))
            if (d >= 0) Text("${e.getString(0)}: ${if (d == 0L) "اليوم" else "بعد $d يوم"}")
        }
        item {
            Text("مؤقتاتي", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(name, { name = it }, label = { Text("الاسم") })
            OutlinedTextField(left, { left = it }, label = { Text("المتبقي 1d 16:20:01") })
            Button({
                parseTimer(left)?.let { save(timers + "${Instant.now().epochSecond + it}|$name"); name = ""; left = "" }
            }, enabled = parseTimer(left) != null) { Text("إضافة") }
        }
        item { CaptureSection() }
        timers.sortedBy { it.substringBefore('|').toLong() }.forEach { t ->
            item {
                val s = t.substringBefore('|').toLong() - now.epochSecond
                Row {
                    Text("${t.substringAfter('|')}: ${if (s > 0) fmt(s) else "انتهى"}", Modifier.weight(1f).padding(top = 12.dp))
                    TextButton({ save(timers - t) }) { Text("حذف") }
                }
            }
        }
    }
}
