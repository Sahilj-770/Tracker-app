package com.example.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.example.CadenceApplication
import com.example.MainActivity
import com.example.data.repository.CadenceRepository
import com.example.system.NotificationHelper
import com.example.ui.components.formatMinutesReadable

private data class WidgetSnapshot(
    val completedMinutes: Int,
    val targetMinutes: Int,
    val remainingMinutes: Int,
    val progressPercent: Int,
    val upcomingSessionTitle: String,
    val upcomingSessionMeta: String,
    val pendingTasksCount: Int,
    val firstTaskTitle: String,
    val screenTimeSummary: String,
    val activeFocusRunning: Boolean,
)

private suspend fun loadWidgetSnapshot(context: Context): WidgetSnapshot {
    val app = context.applicationContext as? CadenceApplication
    if (app == null) {
        return WidgetSnapshot(0, 240, 240, 0, "No sessions planned", "Tap to plan", 0, "All caught up", "Usage access off", false)
    }
    val today = CadenceRepository.todayDayKey()
    val profile = app.prefs.getProfileOnce()
    val timer = app.prefs.getTimerStateOnce()
    val sessions = app.database.studySessionDao().getSessionsForDayOnce(today)
    val blocks = app.database.plannedBlockDao().getBlocksForDayOnce(today)
    val tasks = app.database.taskDao().getAllTasksOnce().filter { !it.isCompleted }

    val completed = sessions.sumOf { it.actualDurationMinutes }
    val target = profile.dailyStudyTargetMinutes.coerceAtLeast(15)
    val remaining = (target - completed).coerceAtLeast(0)
    val pct = ((completed * 100f) / target).toInt().coerceIn(0, 100)

    val nextBlock = blocks.firstOrNull { it.status == "PENDING" && !it.isBreak }
    val upcomingTitle = nextBlock?.title ?: "Ready for deep focus"
    val upcomingMeta = nextBlock?.let { "${it.subjectName} · ${it.durationMinutes}m" }
        ?: "${profile.preferredStudyDurationMinutes}m session"

    val screenTimeText = if (app.screenTimeRepository.hasUsageStatsPermission()) {
        val snap = app.screenTimeRepository.loadScreenTimeSnapshot(
            period = com.example.data.local.AnalyticsPeriod.DAY,
            blockedRules = emptyList(),
            desiredDailyLimitMinutes = profile.desiredScreenTimeLimitMinutes,
            baselineScreenTimeMinutes = profile.currentScreenTimeMinutes,
        )
        "Screen time: ${formatMinutesReadable(snap.totalScreenTimeMinutes)}"
    } else {
        "Enable usage access for screen time"
    }

    return WidgetSnapshot(
        completedMinutes = completed,
        targetMinutes = target,
        remainingMinutes = remaining,
        progressPercent = pct,
        upcomingSessionTitle = upcomingTitle,
        upcomingSessionMeta = upcomingMeta,
        pendingTasksCount = tasks.size,
        firstTaskTitle = tasks.firstOrNull()?.title ?: "No pending tasks",
        screenTimeSummary = screenTimeText,
        activeFocusRunning = timer.isRunning,
    )
}

private fun launchAppIntent(context: Context, openFocus: Boolean): Intent {
    return Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        if (openFocus) {
            putExtra(NotificationHelper.EXTRA_NAV_DESTINATION, NotificationHelper.DEST_FOCUS)
        }
    }
}

class CadenceSmallWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snap = loadWidgetSnapshot(context)
        provideContent {
            GlanceTheme {
                SmallWidgetContent(context, snap)
            }
        }
    }
}

@Composable
private fun SmallWidgetContent(context: Context, snap: WidgetSnapshot) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.surface)
            .cornerRadius(20.dp)
            .clickable(actionStartActivity(launchAppIntent(context, openFocus = false)))
            .padding(14.dp),
        verticalAlignment = Alignment.Vertical.CenterVertically,
    ) {
        Text(
            text = "CADENCE",
            style = TextStyle(
                color = GlanceTheme.colors.primary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            ),
        )
        Spacer(GlanceModifier.height(6.dp))
        Text(
            text = formatMinutesReadable(snap.completedMinutes),
            style = TextStyle(
                color = GlanceTheme.colors.onSurface,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
            ),
        )
        Text(
            text = "of ${formatMinutesReadable(snap.targetMinutes)}",
            style = TextStyle(
                color = GlanceTheme.colors.onSurfaceVariant,
                fontSize = 12.sp,
            ),
        )
        Spacer(GlanceModifier.height(8.dp))
        Text(
            text = "${snap.progressPercent}% complete",
            style = TextStyle(
                color = GlanceTheme.colors.secondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            ),
        )
    }
}

class CadenceMediumWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snap = loadWidgetSnapshot(context)
        provideContent {
            GlanceTheme {
                MediumWidgetContent(context, snap)
            }
        }
    }
}

@Composable
private fun MediumWidgetContent(context: Context, snap: WidgetSnapshot) {
    Row(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.surface)
            .cornerRadius(20.dp)
            .clickable(actionStartActivity(launchAppIntent(context, openFocus = false)))
            .padding(16.dp),
        verticalAlignment = Alignment.Vertical.CenterVertically,
    ) {
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = "TODAY'S FOCUS",
                style = TextStyle(
                    color = GlanceTheme.colors.primary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
            Spacer(GlanceModifier.height(4.dp))
            Text(
                text = "${formatMinutesReadable(snap.completedMinutes)} / ${formatMinutesReadable(snap.targetMinutes)}",
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
            Spacer(GlanceModifier.height(2.dp))
            Text(
                text = "${formatMinutesReadable(snap.remainingMinutes)} remaining · ${snap.progressPercent}%",
                style = TextStyle(
                    color = GlanceTheme.colors.onSurfaceVariant,
                    fontSize = 12.sp,
                ),
            )
        }
        Spacer(GlanceModifier.width(12.dp))
        Box(
            modifier = GlanceModifier
                .background(GlanceTheme.colors.primary)
                .cornerRadius(12.dp)
                .clickable(actionStartActivity(launchAppIntent(context, openFocus = true)))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (snap.activeFocusRunning) "Open" else "Focus",
                style = TextStyle(
                    color = GlanceTheme.colors.onPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }
    }
}

class CadenceLargeWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snap = loadWidgetSnapshot(context)
        provideContent {
            GlanceTheme {
                LargeWidgetContent(context, snap)
            }
        }
    }
}

@Composable
private fun LargeWidgetContent(context: Context, snap: WidgetSnapshot) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.surface)
            .cornerRadius(22.dp)
            .clickable(actionStartActivity(launchAppIntent(context, openFocus = false)))
            .padding(16.dp),
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = "CADENCE · TODAY",
                    style = TextStyle(
                        color = GlanceTheme.colors.primary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                Text(
                    text = "${formatMinutesReadable(snap.completedMinutes)} studied (${snap.progressPercent}%)",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                Text(
                    text = "${formatMinutesReadable(snap.remainingMinutes)} left of ${formatMinutesReadable(snap.targetMinutes)} target",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 12.sp,
                    ),
                )
            }
            Box(
                modifier = GlanceModifier
                    .background(GlanceTheme.colors.primary)
                    .cornerRadius(12.dp)
                    .clickable(actionStartActivity(launchAppIntent(context, openFocus = true)))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(
                    text = "Start",
                    style = TextStyle(
                        color = GlanceTheme.colors.onPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
        }

        Spacer(GlanceModifier.height(12.dp))
        Text(
            text = "NEXT SESSION",
            style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 10.sp, fontWeight = FontWeight.Bold),
        )
        Text(
            text = "${snap.upcomingSessionTitle} · ${snap.upcomingSessionMeta}",
            style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Medium),
        )

        Spacer(GlanceModifier.height(10.dp))
        Text(
            text = "TASKS (${snap.pendingTasksCount} PENDING)",
            style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 10.sp, fontWeight = FontWeight.Bold),
        )
        Text(
            text = snap.firstTaskTitle,
            style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 13.sp),
        )

        Spacer(GlanceModifier.height(10.dp))
        Text(
            text = snap.screenTimeSummary,
            style = TextStyle(color = GlanceTheme.colors.secondary, fontSize = 12.sp, fontWeight = FontWeight.Medium),
        )
    }
}

class CadenceSmallWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CadenceSmallWidget()
}

class CadenceMediumWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CadenceMediumWidget()
}

class CadenceLargeWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CadenceLargeWidget()
}

suspend fun updateAllCadenceWidgets(context: Context) {
    try {
        CadenceSmallWidget().updateAll(context)
        CadenceMediumWidget().updateAll(context)
        CadenceLargeWidget().updateAll(context)
    } catch (_: Exception) {
        // Ignore if no widgets are currently pinned
    }
}
