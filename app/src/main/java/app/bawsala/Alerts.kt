package app.bawsala

import android.app.*
import android.content.*
import android.os.Build
import org.json.JSONObject
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

class AlertReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        i.getStringExtra("text")?.let { show(c, it) }
        scheduleAlerts(c)
    }
}

private fun show(c: Context, text: String) {
    val nm = c.getSystemService(NotificationManager::class.java)
    nm.createNotificationChannel(NotificationChannel("a", "تنبيهات", NotificationManager.IMPORTANCE_HIGH))
    val open = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
    nm.notify(text.hashCode(), Notification.Builder(c, "a").setSmallIcon(android.R.drawable.ic_popup_reminder)
        .setContentTitle("بوصلة النجاة").setContentText(text).setContentIntent(open).setAutoCancel(true).build())
}

fun SharedPreferences.items(key: String): Set<String> = getStringSet(key, emptySet())!!.toSet()

fun putTimer(p: SharedPreferences, name: String, end: Long) =
    p.edit().putStringSet("timers", p.items("timers").filterNot { it.substringAfter('|') == name }.toSet() + "$end|$name").apply()

fun loadData(c: Context) = JSONObject(c.assets.open("data.json").bufferedReader().use { it.readText() })

/** كل ما هو قادم. lead = مقدّم تنبيه الأطوار، و alerts يحترم مفاتيح الإيقاف. */
fun upcoming(p: SharedPreferences, data: JSONObject, now: Instant, lead: Long, alerts: Boolean): List<Pair<Instant, String>> {
    val arms = data.getJSONArray("arms").let { a -> List(a.length()) { a.getString(it) } }
    val duel = data.getJSONArray("duel").let { a -> List(a.length()) { a.getJSONArray(it).getString(1) } }
    fun on(k: String) = !alerts || p.getBoolean(k, true)
    val gold = if (on("n_gold")) goldAlerts(arms, duel, p.getInt("reset", data.getInt("resetUtcHour")), now, lead) else emptyList()
    val timers = if (on("n_timer")) p.items("timers").map {
        Instant.ofEpochSecond(it.substringBefore('|').toLong()) to "انتهى: ${it.substringAfter('|')}"
    } else emptyList()
    val tasks = if (on("n_task")) p.items("tasks").flatMap {
        val (time, days, name) = it.split('|', limit = 3)
        taskTimes(LocalTime.parse(time), days, now, ZoneId.systemDefault()).map { at -> at to name }
    } else emptyList()
    return (gold + timers + tasks).filter { it.first > now }.sortedBy { it.first }
}

fun scheduleAlerts(c: Context) {
    val all = upcoming(c.getSharedPreferences("p", Context.MODE_PRIVATE), loadData(c), Instant.now(), 600, true).take(50)
    val am = c.getSystemService(AlarmManager::class.java)
    val base = Intent(c, AlertReceiver::class.java)
    for (n in 0 until 50) PendingIntent.getBroadcast(c, n, base, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)?.let { am.cancel(it) }
    all.forEachIndexed { n, (at, text) ->
        val pi = PendingIntent.getBroadcast(c, n, Intent(base).putExtra("text", text), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toEpochMilli(), pi)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toEpochMilli(), pi)
    }
}
