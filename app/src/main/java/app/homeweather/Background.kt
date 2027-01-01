package app.homeweather

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.app.Notification
import androidx.work.*
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.TimeUnit

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Notifier.channels(this)
    }
}

class UpdateWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        Repo.loadCached(ctx)
        val ok = Repo.refresh(ctx)
        WeatherWidget.updateAll(ctx)
        if (!ok) return if (runAttemptCount < 3) Result.retry() else Result.failure()
        Prefs(ctx).lastCheck = System.currentTimeMillis()
        Repo.snapshot.value?.let { Notifier.check(ctx, it) }
        return Result.success()
    }

    companion object {
        private val net = Constraints(requiredNetworkType = NetworkType.CONNECTED)
        fun schedule(ctx: Context) {
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("update", ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<UpdateWorker>(30, TimeUnit.MINUTES).setConstraints(net)
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 2, TimeUnit.MINUTES).build())
        }
        fun once(ctx: Context) {
            WorkManager.getInstance(ctx).enqueueUniqueWork("once", ExistingWorkPolicy.KEEP, OneTimeWorkRequestBuilder<UpdateWorker>().setConstraints(net).build())
        }
    }
}

object Notifier {
    private const val SEVERE = "severe"
    private const val NORMAL = "normal"

    fun channels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(SEVERE, ctx.getString(R.string.ch_severe), NotificationManager.IMPORTANCE_HIGH))
        nm.createNotificationChannel(NotificationChannel(NORMAL, ctx.getString(R.string.ch_normal), NotificationManager.IMPORTANCE_DEFAULT))
    }

    fun enabled(ctx: Context) = ctx.getSystemService(NotificationManager::class.java).areNotificationsEnabled()

    fun check(ctx: Context, s: Snapshot, now: Instant = Instant.now()) {
        // Nothing is marked as seen while notifications are off, so it still arrives once they are allowed.
        if (!enabled(ctx)) return
        val prefs = Prefs(ctx)
        val zone = ZoneId.systemDefault()
        if (prefs.officialOn) {
            val seen = prefs.seen.toMutableList()
            s.activeAlerts(now).filter { Logic.wantsAlert(it, prefs.alertLevel) }.forEach { a ->
                val key = Logic.alertKey(a, zone)
                if (key !in seen) {
                    val until = a.expires?.let { " " + ctx.getString(R.string.until, Fmt.dayTime(it)) }.orEmpty()
                    post(ctx, key.hashCode(), if (a.level >= 2) SEVERE else NORMAL, a.headline, "${s.place.name}: ${Fmt.dayTime(a.onset)}$until\n${a.description}")
                    seen += key
                }
            }
            prefs.seen = seen
        }
        val snow = Logic.snowOutlook(s.hours, now)
        if (prefs.snowOn && snow != null && Logic.shouldNotifySnow(snow.cm, prefs.snowCm, prefs.lastSnowAt, prefs.lastSnowCm, now.toEpochMilli())) {
            post(ctx, 1, NORMAL, ctx.getString(R.string.snow_title, Fmt.cm(snow.cm)), ctx.getString(R.string.snow_text, s.place.name, Fmt.dayTime(snow.from)))
            prefs.lastSnowAt = now.toEpochMilli(); prefs.lastSnowCm = snow.cm
        }
    }

    fun test(ctx: Context) = post(ctx, 2, NORMAL, ctx.getString(R.string.test_title), ctx.getString(R.string.test_text))

    fun openApp(ctx: Context): PendingIntent =
        PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun post(ctx: Context, id: Int, channel: String, title: String, text: String) {
        ctx.getSystemService(NotificationManager::class.java).notify(id, Notification.Builder(ctx, channel)
            .setSmallIcon(R.drawable.ic_notify).setContentTitle(title).setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text)).setContentIntent(openApp(ctx)).setAutoCancel(true).build())
    }
}
