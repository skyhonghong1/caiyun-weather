package io.github.caiyunweather.notify

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import io.github.caiyunweather.R
import io.github.caiyunweather.core.RainRule
import io.github.caiyunweather.core.Weather
import io.github.caiyunweather.data.Repository
import io.github.caiyunweather.ui.MainActivity
import io.github.caiyunweather.widget.WeatherWidget
import java.util.concurrent.TimeUnit

/**
 * Periodic refresh of the selected place for the widget and reminders. A GPS place keeps the
 * coordinates of the last foreground fix: the app does not ask for background location.
 */
class RefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val repository = Repository(applicationContext)
        if (repository.store.intervalHours == 0) return Result.success()
        val location = repository.store.current ?: return Result.success()
        // No immediate retry: every attempt costs one call of the user's quota.
        val snapshot = runCatching { repository.refresh(location) }.getOrNull() ?: return Result.success()
        WeatherWidget.update(applicationContext)
        if (repository.store.notify) notify(repository, location.name, snapshot.weather)
        return Result.success()
    }

    private fun notify(repository: Repository, place: String, weather: Weather) {
        val store = repository.store
        val now = System.currentTimeMillis()
        val rain = RainRule.message(weather)
        if (rain != null && now - store.lastRainNotice > TimeUnit.HOURS.toMillis(6)) {
            if (show(1, "$place 降雨提醒", rain)) store.lastRainNotice = now
        }
        val alerts = weather.alerts ?: return
        val seen = store.notifiedAlerts
        val shown = alerts.filter { it.id !in seen && show(it.id.hashCode(), it.title, it.description) }
        // Forget alerts that are no longer active.
        store.notifiedAlerts = alerts.map { it.id }.filter { it in seen }.toSet() + shown.map { it.id }
    }

    @SuppressLint("MissingPermission") // checked right below
    private fun show(id: Int, title: String, text: String): Boolean {
        val context = applicationContext
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) return false
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return false
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "天气提醒", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        manager.notify(
            id,
            NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
        )
        return true
    }

    companion object {
        private const val CHANNEL = "weather"
        private const val NAME = "refresh"

        /** Runs only while something needs it, to spare the API quota. */
        fun schedule(context: Context) {
            val store = Repository(context).store
            val manager = WorkManager.getInstance(context)
            if (store.intervalHours == 0 || (!store.notify && !WeatherWidget.exists(context))) {
                manager.cancelUniqueWork(NAME)
                return
            }
            val request = PeriodicWorkRequestBuilder<RefreshWorker>(
                store.intervalHours.toLong(), TimeUnit.HOURS
            )
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            manager.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }
}
