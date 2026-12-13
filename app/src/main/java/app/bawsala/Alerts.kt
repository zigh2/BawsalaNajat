package app.bawsala

import android.app.*
import android.content.*
import android.os.Build
import org.json.JSONObject
import java.time.Instant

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

fun scheduleAlerts(c: Context) {
    val data = JSONObject(c.assets.open("data.json").bufferedReader().use { it.readText() })
    val prefs = c.getSharedPreferences("p", Context.MODE_PRIVATE)
    val arms = data.getJSONArray("arms").let { a -> List(a.length()) { a.getString(it) } }
    val duel = data.getJSONArray("duel").let { a -> List(a.length()) { a.getJSONArray(it).getString(1) } }
    val now = Instant.now()
    val timers = prefs.getStringSet("timers", emptySet())!!.map {
        Instant.ofEpochSecond(it.substringBefore('|').toLong()) to "انتهى المؤقت: ${it.substringAfter('|')}"
    }
    val all = (goldAlerts(arms, duel, prefs.getInt("reset", data.getInt("resetUtcHour")), now) + timers)
        .filter { it.first > now }.sortedBy { it.first }.take(50)
    val am = c.getSystemService(AlarmManager::class.java)
    val base = Intent(c, AlertReceiver::class.java)
    for (n in 0 until 50) PendingIntent.getBroadcast(c, n, base, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)?.let { am.cancel(it) }
    all.forEachIndexed { n, (at, text) ->
        val pi = PendingIntent.getBroadcast(c, n, Intent(base).putExtra("text", text), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toEpochMilli(), pi)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toEpochMilli(), pi)
    }
}
