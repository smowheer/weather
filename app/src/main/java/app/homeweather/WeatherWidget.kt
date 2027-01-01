package app.homeweather

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import java.time.Instant
import java.time.ZoneId

class WeatherWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, m: AppWidgetManager, ids: IntArray) {
        ids.forEach { m.updateAppWidget(it, build(ctx, m.getAppWidgetOptions(it))) }
        UpdateWorker.schedule(ctx)
        val at = Repo.loadCached(ctx)?.fetchedAt
        if (at == null || at < Instant.now().minusSeconds(20 * 60)) UpdateWorker.once(ctx)
    }

    override fun onAppWidgetOptionsChanged(ctx: Context, m: AppWidgetManager, id: Int, o: Bundle) = m.updateAppWidget(id, build(ctx, o))

    companion object {
        fun updateAll(ctx: Context) {
            val m = AppWidgetManager.getInstance(ctx) ?: return
            m.getAppWidgetIds(ComponentName(ctx, WeatherWidget::class.java)).forEach { m.updateAppWidget(it, build(ctx, m.getAppWidgetOptions(it))) }
        }

        fun build(ctx: Context, o: Bundle?): RemoteViews {
            val w = o?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)?.takeIf { it > 0 } ?: 250
            val h = o?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)?.takeIf { it > 0 } ?: 110
            val v = RemoteViews(ctx.packageName, R.layout.widget)
            v.setOnClickPendingIntent(R.id.w_root, Notifier.openApp(ctx))
            v.removeAllViews(R.id.w_hours)
            val s = Repo.loadCached(ctx)
            if (s == null) {
                if (Prefs(ctx).place == null) v.setTextViewText(R.id.w_range, ctx.getString(R.string.tap_setup))
                return v
            }
            val now = Instant.now()
            val cur = s.now(now)
            v.setImageViewResource(R.id.w_icon, Fmt.icon(cur?.icon))
            v.setTextViewText(R.id.w_temp, Fmt.temp(cur?.temp))
            v.setViewVisibility(R.id.w_side, if (w < 160) View.GONE else View.VISIBLE)
            // The update time is on the widget so that old data is never mistaken for current data.
            v.setTextViewText(R.id.w_place, "${s.place.name} · ${if (s.fetchedAt < now.minusSeconds(18 * 3600)) Fmt.dayTime(s.fetchedAt) else Fmt.time(s.fetchedAt)}")
            val today = Logic.days(s.hours, ZoneId.systemDefault()).firstOrNull { it.date == now.atZone(ZoneId.systemDefault()).toLocalDate() }
            v.setTextViewText(R.id.w_range, listOfNotNull(today?.let { "${Fmt.temp(it.max)} / ${Fmt.temp(it.min)}" }, cur?.icon?.let { ctx.getString(Fmt.iconText(it)) }).joinToString(" · "))
            val snow = Logic.snowOutlook(s.hours, now)?.takeIf { it.cm >= 1 }
            val note = s.activeAlerts(now).firstOrNull()?.let { "⚠ " + it.event.lowercase().replaceFirstChar(Char::uppercase) }
                ?: snow?.let { ctx.getString(R.string.widget_snow, Fmt.cm(it.cm), Fmt.dayTime(it.from)) }
            v.setViewVisibility(R.id.w_note, if (note != null && h >= 70) View.VISIBLE else View.GONE)
            v.setTextViewText(R.id.w_note, note ?: "")
            val showHours = h >= 105 && w >= 160
            v.setViewVisibility(R.id.w_hours, if (showHours) View.VISIBLE else View.GONE)
            if (showHours) s.upcoming(now).filterIndexed { i, _ -> i % 2 == 0 }.take((w / 48).coerceIn(3, 7)).forEach { x ->
                v.addView(R.id.w_hours, RemoteViews(ctx.packageName, R.layout.widget_hour).apply {
                    setTextViewText(R.id.h_time, Fmt.time(x.time))
                    setImageViewResource(R.id.h_icon, Fmt.icon(x.icon))
                    setTextViewText(R.id.h_temp, Fmt.temp(x.temp))
                })
            }
            return v
        }
    }
}
