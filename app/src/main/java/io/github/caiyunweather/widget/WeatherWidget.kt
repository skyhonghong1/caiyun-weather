package io.github.caiyunweather.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import io.github.caiyunweather.R
import io.github.caiyunweather.core.Text
import io.github.caiyunweather.data.Repository
import io.github.caiyunweather.notify.RefreshWorker
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Shows cached data only; it never calls the API by itself. */
class WeatherWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = update(context)
    override fun onEnabled(context: Context) = RefreshWorker.schedule(context)
    override fun onDisabled(context: Context) = RefreshWorker.schedule(context)

    companion object {
        private fun ids(context: Context) = AppWidgetManager.getInstance(context)
            .getAppWidgetIds(ComponentName(context, WeatherWidget::class.java))

        fun exists(context: Context) = ids(context).isNotEmpty()

        fun update(context: Context) {
            val ids = ids(context)
            if (ids.isEmpty()) return
            val repository = Repository(context)
            val location = repository.store.current
            val snapshot = location?.let(repository::cached)
            val views = RemoteViews(context.packageName, R.layout.widget_weather)
            val weather = snapshot?.weather
            val now = weather?.realtime
            val today = weather?.daily?.firstOrNull()?.all?.temperature
            views.setTextViewText(R.id.widget_place, location?.name ?: "彩云天气")
            views.setTextViewText(
                R.id.widget_temp,
                if (now == null) "--" else "${Text.icon(now.skycon)} ${Text.num(now.temperature)}°"
            )
            views.setTextViewText(
                R.id.widget_detail,
                if (snapshot == null) "打开应用获取天气" else {
                    val time = SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(snapshot.fetchedAt))
                    "${Text.sky(now?.skycon)}  ${Text.num(today?.min)}° / ${Text.num(today?.max)}°  $time 更新"
                }
            )
            val open = context.packageManager.getLaunchIntentForPackage(context.packageName)
                ?: Intent()
            views.setOnClickPendingIntent(
                R.id.widget_root,
                PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_IMMUTABLE)
            )
            AppWidgetManager.getInstance(context).updateAppWidget(ids, views)
        }
    }
}
