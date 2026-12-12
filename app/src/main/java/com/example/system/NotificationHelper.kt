package com.example.system

import android.Manifest
import android.app.Notification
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
import com.example.MainActivity
import com.example.R
import com.example.data.local.PersistedTimerState
import com.example.data.local.TimerMode
import com.example.timer.FocusTimerService
import com.example.ui.components.formatMillisAsClock

object NotificationHelper {
    const val CHANNEL_TIMER = "cadence_active_timer"
    const val CHANNEL_ALERTS = "cadence_session_alerts"
    const val CHANNEL_SUMMARY = "cadence_daily_summary"
    const val CHANNEL_LIMITS = "cadence_screen_limits"

    const val NOTIF_ID_TIMER = 1001
    const val NOTIF_ID_SESSION_COMPLETE = 1002
    const val NOTIF_ID_DAILY_SUMMARY = 1003
    const val NOTIF_ID_LIMIT_WARNING = 1004

    const val EXTRA_NAV_DESTINATION = "extra_nav_destination"
    const val DEST_FOCUS = "focus"
    const val DEST_SUMMARY = "summary"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val timerChannel = NotificationChannel(
            CHANNEL_TIMER,
            context.getString(R.string.notification_channel_timer_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.notification_channel_timer_desc)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setShowBadge(false)
        }

        val alertsChannel = NotificationChannel(
            CHANNEL_ALERTS,
            context.getString(R.string.notification_channel_alerts_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.notification_channel_alerts_desc)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val summaryChannel = NotificationChannel(
            CHANNEL_SUMMARY,
            context.getString(R.string.notification_channel_summary_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.notification_channel_summary_desc)
        }

        val limitsChannel = NotificationChannel(
            CHANNEL_LIMITS,
            context.getString(R.string.notification_channel_limits_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.notification_channel_limits_desc)
        }

        nm.createNotificationChannels(listOf(timerChannel, alertsChannel, summaryChannel, limitsChannel))
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun buildOngoingTimerNotification(
        context: Context,
        state: PersistedTimerState,
        nowMs: Long = System.currentTimeMillis(),
    ): Notification {
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NAV_DESTINATION, DEST_FOCUS)
        }
        val contentPi = PendingIntent.getActivity(
            context,
            101,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val elapsed = state.computeElapsedMs(nowMs)
        val remaining = state.computeRemainingMs(nowMs)
        val timeDisplay = when (state.mode) {
            TimerMode.COUNTDOWN -> "${formatMillisAsClock(remaining)} remaining"
            TimerMode.COUNT_UP, TimerMode.STOPWATCH -> "${formatMillisAsClock(elapsed)} elapsed"
        }

        val titlePrefix = if (state.isBreak) "Break" else state.subjectName
        val title = "$titlePrefix · ${state.sessionName}"
        val statusSuffix = if (state.isPaused) " (Paused)" else ""
        val contentText = "$timeDisplay$statusSuffix"

        val builder = NotificationCompat.Builder(context, CHANNEL_TIMER)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(contentText)
            .setSubText(if (state.strictMode) "Strict focus active" else "Cadence")
            .setContentIntent(contentPi)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)

        if (state.mode == TimerMode.COUNTDOWN && state.targetDurationMs > 0L) {
            val progressPct = (state.computeProgress(nowMs) * 100f).toInt().coerceIn(0, 100)
            builder.setProgress(100, progressPct, false)
        }

        // Pause / Resume action when allowed
        if (!state.strictMode) {
            val toggleAction = if (state.isPaused) FocusTimerService.ACTION_RESUME else FocusTimerService.ACTION_PAUSE
            val toggleLabel = if (state.isPaused) "Resume" else "Pause"
            val toggleIntent = Intent(context, FocusTimerService::class.java).apply { action = toggleAction }
            val togglePi = PendingIntent.getService(
                context,
                102,
                toggleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(0, toggleLabel, togglePi)

            val stopIntent = Intent(context, FocusTimerService::class.java).apply {
                action = FocusTimerService.ACTION_COMPLETE_EARLY
            }
            val stopPi = PendingIntent.getService(
                context,
                103,
                stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(0, "Finish", stopPi)
        }

        return builder.build()
    }

    fun showSessionCompleteNotification(
        context: Context,
        title: String,
        body: String,
    ) {
        if (!hasNotificationPermission(context)) return
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NAV_DESTINATION, DEST_FOCUS)
        }
        val pi = PendingIntent.getActivity(
            context,
            201,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_SESSION_COMPLETE, notification)
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }

    fun showDailySummaryNotification(
        context: Context,
        title: String,
        body: String,
    ) {
        if (!hasNotificationPermission(context)) return
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NAV_DESTINATION, DEST_SUMMARY)
        }
        val pi = PendingIntent.getActivity(
            context,
            202,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_SUMMARY)
            .setSmallIcon(android.R.drawable.ic_menu_my_calendar)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_DAILY_SUMMARY, notification)
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }
}
