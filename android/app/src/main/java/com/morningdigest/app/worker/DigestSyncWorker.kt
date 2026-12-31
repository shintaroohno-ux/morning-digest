package com.morningdigest.app.worker

import android.Manifest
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
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.morningdigest.app.MainActivity
import com.morningdigest.app.data.DigestRepository
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

class DigestSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val repository = DigestRepository(applicationContext)
        val result = repository.loadDigest(forceRemote = true)
        val digest = result.digest

        val newsCount = digest.newsCategories.sumOf { it.items.size }
        val noteCount = digest.notePicks.size
        val trendCount = digest.googleTrends.size

        val bodyText = digest.briefing.ifBlank {
            "ニュース${newsCount}件・note${noteCount}件・トレンド${trendCount}件が届きました。"
        }

        DigestNotifier.showMorningNotification(
            context = applicationContext,
            title = "☀️ ${digest.date} の朝刊ダイジェスト",
            body = bodyText
        )

        return Result.success()
    }
}

object DigestNotifier {
    const val CHANNEL_ID = "morning_digest_daily"
    private const val NOTIFICATION_ID = 6001

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "毎朝のダイジェスト配信",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "毎朝6時にニュース・note・Googleトレンドの更新をお知らせします"
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    fun showMorningNotification(context: Context, title: String, body: String) {
        ensureChannel(context)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }
}

object DigestScheduler {
    private const val UNIQUE_WORK_NAME = "morning_digest_daily_6am"

    /**
     * 毎日指定時刻（デフォルト朝6:00）に最新ダイジェストを取得し、ローカル通知を配信するようスケジュールします。
     */
    fun scheduleDaily(context: Context, hour: Int = 6, minute: Int = 0) {
        val now = ZonedDateTime.now()
        var nextRun = now.withHour(hour).withMinute(minute).withSecond(0).withNano(0)
        if (!nextRun.isAfter(now)) {
            nextRun = nextRun.plusDays(1)
        }
        val initialDelayMinutes = Duration.between(now, nextRun).toMinutes().coerceAtLeast(1)

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<DigestSyncWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelayMinutes, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }
}
