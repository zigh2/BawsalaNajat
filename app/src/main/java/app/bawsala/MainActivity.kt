package app.bawsala

import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.time.*
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

val SLOTS = listOf("بنّاء 1", "بنّاء 2", "بنّاء 3", "بنّاء 4", "بحث 1", "بحث 2", "بحث 3", "تدريب", "آخر")
val DAYS = listOf("إثن", "ثلا", "أرب", "خمي", "جمع", "سبت", "أحد")

class MainActivity : ComponentActivity() {
    private var shared by mutableStateOf<Uri?>(null)

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        if (android.os.Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        val data = loadData(this)
        val prefs = getSharedPreferences("p", MODE_PRIVATE)
        if (state == null) shared = imageOf(intent)
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme(darkColorScheme()) {
                    Surface(Modifier.fillMaxSize()) {
                        Box(Modifier.safeDrawingPadding()) {
                            val uri = shared
                            if (uri != null) ShareScreen(uri, prefs) { shared = null } else Planner(data, prefs)
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        shared = imageOf(intent)
    }

    @Suppress("DEPRECATION")
    private fun imageOf(i: Intent?): Uri? = if (i?.action == Intent.ACTION_SEND) i.getParcelableExtra(Intent.EXTRA_STREAM) else null
}

@Composable
fun Chips(labels: List<String>, on: (Int) -> Boolean, click: (Int) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        labels.forEachIndexed { i, l -> FilterChip(on(i), { click(i) }, { Text(l) }) }
    }
}

@Composable
fun Line(text: String, action: String? = null, click: () -> Unit = {}) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f).padding(vertical = 6.dp))
        if (action != null) TextButton(click) { Text(action) }
    }
}

@Composable
fun Planner(data: JSONObject, prefs: SharedPreferences) {
    val ctx = LocalContext.current
    var now by remember { mutableStateOf(Instant.now()) }
    var version by remember { mutableIntStateOf(0) }
    var tab by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { now = Instant.now(); delay(1000) } }
    LaunchedEffect(version) { scheduleAlerts(ctx) }
    Column {
        ScrollableTabRow(tab, edgePadding = 8.dp) { listOf("الرئيسية", "الخط الزمني", "التقاطع", "مؤقتاتي", "مهامي", "الأبطال", "المباني", "الحقيبة", "الموارد").forEachIndexed { i, t -> Tab(tab == i, { tab = i }, text = { Text(t) }) } }
        key(tab) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                version.let {
                    when (tab) {
                        0 -> Home(data, prefs, now) { version++ }
                        1 -> Timeline(data, prefs, now)
                        2 -> Cross(data, prefs, now)
                        3 -> Timers(prefs, now, version) { version++ }
                        4 -> Tasks(prefs, version) { version++ }
                        5 -> Catalog("heroes", prefs)
                        6 -> Catalog("buildings", prefs)
                        7 -> Catalog("bag", prefs)
                        else -> Catalog("resources", prefs)
                    }
                }
            }
        }
    }
}

@Composable
fun Timers(prefs: SharedPreferences, now: Instant, version: Int, changed: () -> Unit) {
    var slot by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf("") }
    var digits by remember { mutableStateOf("") }
    val timers = remember(version) { prefs.items("timers").sortedBy { it.substringBefore('|').toLong() } }
    val value = quickTimer(digits)
    val title = if (SLOTS[slot] == "آخر") name.trim() else SLOTS[slot]

    Chips(SLOTS, { it == slot }) { slot = it }
    if (SLOTS[slot] == "آخر") OutlinedTextField(name, { name = it }, label = { Text("الاسم") })
    OutlinedTextField(digits, { digits = it }, label = { Text("المتبقي، مثل 1162001") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
    if (value != null) Text("= ${fmt(value)}")
    Button({ putTimer(prefs, title, Instant.now().epochSecond + value!!); digits = ""; changed() },
        enabled = value != null && title.isNotEmpty()) { Text("إضافة") }
    Text("أو شارك لقطة من اللعبة مع «بوصلة النجاة».")

    fun remove(t: String) { prefs.edit().putStringSet("timers", prefs.items("timers") - t).apply(); changed() }
    timers.forEach { t ->
        val left = t.substringBefore('|').toLong() - now.epochSecond
        Line("${t.substringAfter('|')}: ${if (left > 0) fmt(left) else "انتهى"}", "حذف") { remove(t) }
    }
    val busy = timers.filter { it.substringBefore('|').toLong() > now.epochSecond }.map { it.substringAfter('|') }
    val free = SLOTS.dropLast(1) - busy.toSet()
    if (free.isNotEmpty()) Text("فارغ: ${free.joinToString("، ")}", color = MaterialTheme.colorScheme.error)
}

@Composable
fun Tasks(prefs: SharedPreferences, version: Int, changed: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var time by remember { mutableStateOf("") }
    var days by remember { mutableStateOf("") }
    val tasks = remember(version) { prefs.items("tasks").sorted() }
    val parsed = parseClock(time)

    OutlinedTextField(name, { name = it }, label = { Text("المهمة، مثل: مهام الرادار") })
    OutlinedTextField(time, { time = it }, label = { Text("الوقت، مثل 21:30") })
    Text("الأيام (دون اختيار = يومياً)")
    Chips(DAYS, { "${it + 1}" in days }) { val d = "${it + 1}"; days = if (d in days) days.replace(d, "") else days + d }
    Button({
        prefs.edit().putStringSet("tasks", prefs.items("tasks") + "$parsed|$days|${name.trim()}").apply()
        name = ""; changed()
    }, enabled = parsed != null && name.isNotBlank()) { Text("إضافة") }
    tasks.forEach { t ->
        val (at, on, what) = t.split('|', limit = 3)
        val when_ = if (on.isEmpty()) "يومياً" else on.map { DAYS[it - '1'] }.joinToString("، ")
        Line("$at  $what ($when_)", "حذف") { prefs.edit().putStringSet("tasks", prefs.items("tasks") - t).apply(); changed() }
    }
    Text("التنبيهات", style = MaterialTheme.typography.titleMedium)
    listOf("n_gold" to "أطوار ★", "n_timer" to "المؤقتات", "n_task" to "المهام").forEach { (k, label) ->
        val on = remember(version) { prefs.getBoolean(k, true) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f))
            Switch(on, { prefs.edit().putBoolean(k, it).apply(); changed() })
        }
    }
}
