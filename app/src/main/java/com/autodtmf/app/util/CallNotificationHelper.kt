package com.autodtmf.app.util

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
import com.autodtmf.app.MainActivity
import com.autodtmf.app.R
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

object CallNotificationHelper {

    private const val CHANNEL_ID = "autodtmf_call_stage"
    private const val CHANNEL_NAME = "自动应答阶段通知"
    private const val CHANNEL_DESC = "显示自动接听、发送 DTMF 按键与挂断的实时处理进度"

    private val notificationIdCounter = AtomicInteger(1000)

    fun nextNotificationId(): Int = notificationIdCounter.incrementAndGet()

    fun hasNotificationPermission(context: Context): Boolean {
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return runtimeGranted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = CHANNEL_DESC
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }
        manager.createNotificationChannel(channel)
    }

    fun updateStage(
        context: Context,
        notificationId: Int,
        title: String,
        content: String,
        ongoing: Boolean
    ) {
        if (!hasNotificationPermission(context)) return

        runCatching {
            ensureChannel(context)

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val contentIntent = PendingIntent.getActivity(
                context,
                notificationId,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_call)
                .setContentTitle(title)
                .setContentText(content)
                .setStyle(NotificationCompat.BigTextStyle().bigText(content))
                .setContentIntent(contentIntent)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setOngoing(ongoing)
                .setAutoCancel(!ongoing)
                .build()

            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }

    fun formatDelay(ms: Long): String {
        return if (ms % 1000L == 0L) {
            "${ms / 1000L}s"
        } else {
            String.format(Locale.getDefault(), "%.1fs", ms / 1000.0)
        }
    }
}
