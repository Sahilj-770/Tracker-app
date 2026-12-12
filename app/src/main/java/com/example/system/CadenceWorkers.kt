package com.example.system

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.CadenceApplication
import com.example.data.local.AnalyticsPeriod
import com.example.data.repository.CadenceRepository
import com.example.ui.components.formatMinutesReadable
import com.example.widget.updateAllCadenceWidgets
import java.util.Calendar
import java.util.concurrent.TimeUnit

class DailySummaryWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? CadenceApplication ?: return Result.success()
        val notifPrefs = app.prefs.getNotificationPrefsOnce()
        if (!notifPrefs.dailySummaryEnabled) return Result.success()

        val profile = app.prefs.getProfileOnce()
        val today = CadenceRepository.todayDayKey()
        val sessions = app.database.studySessionDao().getAllSessionsOnce()
        val tasks = app.database.taskDao().getAllTasksOnce()
        val unlocks = app.database.blockingDao().getUnlockLogsForDayOnce(today)
        val screenTime = if (app.screenTimeRepository.hasUsageStatsPermission()) {
            app.screenTimeRepository.loadScreenTimeSnapshot(
                period = AnalyticsPeriod.DAY,
                blockedRules = app.database.blockingDao().getAppRulesOnce(),
                desiredDailyLimitMinutes = profile.desiredScreenTimeLimitMinutes,
                baselineScreenTimeMinutes = profile.currentScreenTimeMinutes,
            )
        } else null

        val report = app.repository.buildDailySummary(
            dayKey = today,
            profile = profile,
            sessions = sessions,
            tasks = tasks,
            unlockLogs = unlocks,
            screenTimeSnapshot = screenTime,
        )

        val suggestion = report.suggestionsForTomorrow.firstOrNull().orEmpty()
        NotificationHelper.showDailySummaryNotification(
            context = applicationContext,
            title = "Daily summary · ${formatMinutesReadable(report.actualStudyMinutes)} (${report.completionPercent}%)",
            body = "${report.completedSessionsCount} sessions, ${report.completedTasksCount} tasks completed. $suggestion",
        )
        return Result.success()
    }
}

class WidgetRefreshWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        updateAllCadenceWidgets(applicationContext)
        return Result.success()
    }
}

object CadenceWorkScheduler {
    private const val DAILY_SUMMARY_WORK = "cadence_daily_summary_work"
    private const val WIDGET_REFRESH_WORK = "cadence_widget_refresh_work"

    fun scheduleDailySummary(context: Context, enabled: Boolean, hour: Int, minute: Int) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(DAILY_SUMMARY_WORK)
            return
        }
        val now = Calendar.getInstance()
        val next = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            if (before(now)) add(Calendar.DAY_OF_YEAR, 1)
        }
        val initialDelayMs = (next.timeInMillis - now.timeInMillis).coerceAtLeast(60_000L)

        val request = PeriodicWorkRequestBuilder<DailySummaryWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelayMs, TimeUnit.MILLISECONDS)
            .build()

        wm.enqueueUniquePeriodicWork(
            DAILY_SUMMARY_WORK,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    fun scheduleWidgetRefresh(context: Context) {
        val request = PeriodicWorkRequestBuilder<WidgetRefreshWorker>(30, TimeUnit.MINUTES).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WIDGET_REFRESH_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }
}
