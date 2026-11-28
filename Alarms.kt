package app.dayflow

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject

object AlarmScheduler {
    private fun pi(ctx: Context, id: String, title: String, body: String): PendingIntent {
        val i = Intent(ctx, AlarmReceiver::class.java)
            .putExtra("id", id).putExtra("title", title).putExtra("body", body)
        return PendingIntent.getBroadcast(
            ctx, id.hashCode(), i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun schedule(ctx: Context, json: String) {
        val p = Store.prefs(ctx)
        val am = ctx.getSystemService(AlarmManager::class.java)
        p.getStringSet("ids", emptySet())!!.toList().forEach { am.cancel(pi(ctx, it, "", "")) }

        val ev = JSONObject(json).optJSONArray("events") ?: JSONArray()
        val canExact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        val ids = mutableSetOf<String>()
        val now = System.currentTimeMillis()
        for (i in 0 until ev.length()) {
            val e = ev.getJSONObject(i)
            val at = e.getLong("at")
            if (at <= now) continue
            val id = e.getString("id")
            ids.add(id)
            val intent = pi(ctx, id, e.getString("title"), e.optString("body"))
            if (canExact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
        }
        p.edit().putStringSet("ids", ids).apply()
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val ch = NotificationChannel("dayflow", "Dayflow alarms & reminders", NotificationManager.IMPORTANCE_HIGH)
        ch.setSound(
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()
        )
        ch.enableVibration(true)
        nm.createNotificationChannel(ch)

        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val n = Notification.Builder(ctx, "dayflow")
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(intent.getStringExtra("title"))
            .setContentText(intent.getStringExtra("body"))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_ALARM)
            .build()
        try { nm.notify(intent.getStringExtra("id").hashCode(), n) } catch (_: SecurityException) {}
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val json = Store.prefs(ctx).getString("data", null) ?: return
        AlarmScheduler.schedule(ctx, json)
        DayflowWidget.refresh(ctx)
    }
}
