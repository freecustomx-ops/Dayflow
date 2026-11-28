package app.dayflow

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

class DayflowWidget : AppWidgetProvider() {

    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        ids.forEach { mgr.updateAppWidget(it, build(ctx)) }
    }

    override fun onReceive(ctx: Context, intent: Intent) {
        super.onReceive(ctx, intent)
        if (intent.action == ACTION_WATER) {
            val p = Store.prefs(ctx)
            val root = JSONObject(p.getString("data", "{}") ?: "{}")
            val w = root.optJSONObject("widget") ?: JSONObject()
            val today = Store.today()
            val step = w.optInt("step", 250)
            val base = if (w.optString("date") == today) w.optInt("water") else 0
            w.put("date", today).put("water", base + step)
            root.put("widget", w)
            val prevDelta = if (p.getString("deltaDate", "") == today) p.getInt("delta", 0) else 0
            p.edit().putString("data", root.toString())
                .putInt("delta", prevDelta + step).putString("deltaDate", today).apply()
            refresh(ctx)
        }
    }

    companion object {
        const val ACTION_WATER = "app.dayflow.WATER"

        fun refresh(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx)
            mgr.getAppWidgetIds(ComponentName(ctx, DayflowWidget::class.java))
                .forEach { mgr.updateAppWidget(it, build(ctx)) }
        }

        private fun hm(s: String): Int {
            val a = s.split(":")
            return a[0].toInt() * 60 + a[1].toInt()
        }

        private fun build(ctx: Context): RemoteViews {
            val v = RemoteViews(ctx.packageName, R.layout.widget)
            val root = JSONObject(Store.prefs(ctx).getString("data", "{}") ?: "{}")
            val w = root.optJSONObject("widget") ?: JSONObject()
            val fresh = w.optString("date") == Store.today()

            val slots = if (fresh) w.optJSONArray("slots") ?: JSONArray() else JSONArray()
            val c = Calendar.getInstance()
            val nm = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
            var cur: JSONObject? = null
            var nxt: JSONObject? = null
            for (i in 0 until slots.length()) {
                val s = slots.getJSONObject(i)
                if (hm(s.getString("s")) <= nm && nm < hm(s.getString("e"))) cur = s
                else if (nxt == null && hm(s.getString("s")) > nm) nxt = s
            }
            v.setTextViewText(
                R.id.w_now,
                if (cur != null) "Now · ${cur.getString("t")}" else if (fresh) "Free right now" else "Open Dayflow to sync"
            )
            v.setTextViewText(
                R.id.w_next,
                if (nxt != null) "Next ${nxt.getString("s")} · ${nxt.getString("t")}"
                else if (cur != null) "until ${cur.getString("e")}" else "No more slots today"
            )

            val tasks = if (fresh) w.optJSONArray("tasks") ?: JSONArray() else JSONArray()
            val lines = (0 until tasks.length()).joinToString("\n") { "☐ " + tasks.getString(it) }
            val open = w.optInt("open", 0)
            v.setTextViewText(
                R.id.w_tasks,
                if (lines.isEmpty()) "No open tasks" else lines + if (open > tasks.length()) "\n+${open - tasks.length()} more" else ""
            )

            val water = if (fresh) w.optInt("water") else 0
            v.setTextViewText(R.id.w_water, "💧 $water / ${w.optInt("goal", 2500)} ml")
            v.setTextViewText(R.id.w_add, "+${w.optInt("step", 250)} ml")

            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            v.setOnClickPendingIntent(
                R.id.root, PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java), flags)
            )
            v.setOnClickPendingIntent(
                R.id.w_add,
                PendingIntent.getBroadcast(
                    ctx, 1, Intent(ctx, DayflowWidget::class.java).setAction(ACTION_WATER), flags
                )
            )
            return v
        }
    }
}
