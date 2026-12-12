package com.example.ui.dashboard

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.PersistedTimerState
import com.example.data.local.PlannedBlockEntity
import com.example.data.local.StudyTaskEntity
import com.example.data.local.UserProfilePrefs
import com.example.data.repository.ScreenTimeSnapshot
import com.example.data.repository.StudyAnalyticsSummary
import com.example.data.repository.StudyPlannerEngine
import com.example.ui.components.CadenceHairlineDivider
import com.example.ui.components.CadenceSectionHeader
import com.example.ui.components.EditorialMetric
import com.example.ui.components.SubjectDot
import com.example.ui.components.formatMinutesLong
import com.example.ui.components.formatMinutesReadable
import com.example.ui.components.springPressScale
import com.example.ui.theme.CadenceTimerMonoLarge
import java.util.Calendar
import java.util.concurrent.TimeUnit

@Composable
fun TodayDashboardScreen(
    profile: UserProfilePrefs,
    analytics: StudyAnalyticsSummary,
    todayBlocks: List<PlannedBlockEntity>,
    pendingTasks: List<StudyTaskEntity>,
    screenTimeSnapshot: ScreenTimeSnapshot,
    timerState: PersistedTimerState,
    onQuickStartFocus: () -> Unit,
    onStartBlock: (PlannedBlockEntity) -> Unit,
    onStartTaskFocus: (StudyTaskEntity) -> Unit,
    onToggleTask: (StudyTaskEntity) -> Unit,
    onOpenPlanner: () -> Unit,
    onOpenAppBlocking: () -> Unit,
    onOpenDailySummary: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTasksTab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val targetMinutes = profile.dailyStudyTargetMinutes.coerceAtLeast(15)
    val completedMinutes = analytics.todayMinutes
    val remainingMinutes = (targetMinutes - completedMinutes).coerceAtLeast(0)
    val rawProgress = (completedMinutes.toFloat() / targetMinutes.toFloat()).coerceIn(0f, 1f)

    val nextSession = todayBlocks.firstOrNull { it.status == "PENDING" && !it.isBreak }
    val greeting = greetingForCurrentHour()
    val daysToExam = profile.examDateEpochMs?.let { examMs ->
        val diff = examMs - System.currentTimeMillis()
        if (diff > 0L) TimeUnit.MILLISECONDS.toDays(diff).toInt() + 1 else null
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // Minimal Editorial Header: Greeting + Exam countdown + Settings / Shield / Summary icons
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "$greeting, ${profile.displayName}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val subtitle = buildString {
                            if (profile.examName.isNotBlank()) {
                                append(profile.examName)
                                if (daysToExam != null) append(" · $daysToExam days remaining")
                            } else if (daysToExam != null) {
                                append("$daysToExam days until target exam")
                            } else {
                                append(profile.prepGoalType.label)
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onOpenAppBlocking,
                            modifier = Modifier.testTag("dashboard_shield_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = "Focus Shield & App Blocking",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = onOpenDailySummary,
                            modifier = Modifier.testTag("dashboard_summary_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Summarize,
                                contentDescription = "Daily Summary",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("dashboard_settings_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Settings",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Main Visual Centerpiece: Animated Daily Study Arc + Target / Completed / Remaining
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    DailyProgressArc(
                        progress = rawProgress,
                        completedMinutes = completedMinutes,
                        targetMinutes = targetMinutes,
                        remainingMinutes = remainingMinutes,
                        streakDays = analytics.currentStreakDays,
                    )

                    Spacer(Modifier.height(20.dp))

                    // Primary 1-tap Focus CTA
                    Button(
                        onClick = onQuickStartFocus,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("dashboard_quick_start_focus"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (timerState.isActive) {
                                "Return to active session · ${timerState.subjectName}"
                            } else if (nextSession != null) {
                                "Start ${nextSession.subjectName} (${nextSession.durationMinutes}m)"
                            } else {
                                "Start ${profile.preferredStudyDurationMinutes}m focus session"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Editorial Metric Strip (No repetitive card boxes — clean typography + hairline dividers)
            item {
                CadenceHairlineDivider()
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    EditorialMetric(
                        label = "Completed",
                        value = formatMinutesReadable(completedMinutes),
                        accent = MaterialTheme.colorScheme.primary,
                        subtitle = "of ${formatMinutesReadable(targetMinutes)}",
                        modifier = Modifier.weight(1f),
                    )
                    EditorialMetric(
                        label = "Remaining",
                        value = formatMinutesReadable(remainingMinutes),
                        subtitle = "${(rawProgress * 100).toInt()}% reached",
                        modifier = Modifier.weight(1f),
                    )
                    EditorialMetric(
                        label = "Screen Time",
                        value = if (screenTimeSnapshot.hasUsagePermission) {
                            formatMinutesReadable(screenTimeSnapshot.totalScreenTimeMinutes)
                        } else {
                            "—"
                        },
                        accent = if (screenTimeSnapshot.hasUsagePermission &&
                            screenTimeSnapshot.totalScreenTimeMinutes > profile.desiredScreenTimeLimitMinutes
                        ) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        subtitle = if (screenTimeSnapshot.hasUsagePermission) {
                            "limit ${formatMinutesReadable(profile.desiredScreenTimeLimitMinutes)}"
                        } else {
                            "grant in Insights"
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(14.dp))
                CadenceHairlineDivider()
            }

            // Upcoming Study Session + Link to Intelligent Study Planner
            item {
                CadenceSectionHeader(
                    title = "Upcoming Session",
                    actionLabel = "Study Planner",
                    onAction = onOpenPlanner,
                )
                if (nextSession != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .springPressScale { onStartBlock(nextSession) }
                            .testTag("dashboard_upcoming_session_card"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SubjectDot(colorHex = nextSession.subjectColorHex, sizeDp = 10)
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = nextSession.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "${nextSession.subjectName} · ${nextSession.durationMinutes}m · ${StudyPlannerEngine.formatMinutesOfDay(nextSession.scheduledStartMinutesOfDay)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (nextSession.objective.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = nextSession.objective,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Start upcoming session",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenPlanner)
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = "All planned sessions completed. Tap to plan more.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Pending Tasks (Progressive Disclosure: top 3 most relevant)
            item {
                CadenceSectionHeader(
                    title = "Pending Tasks (${pendingTasks.size})",
                    actionLabel = "View all",
                    onAction = onOpenTasksTab,
                )
            }

            if (pendingTasks.isEmpty()) {
                item {
                    Text(
                        text = "No pending tasks for today. Add tasks in the Tasks tab to link them to study sessions.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }
            } else {
                items(pendingTasks.take(3), key = { it.id }) { task ->
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = { onToggleTask(task) },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircleOutline,
                                    contentDescription = "Complete ${task.title}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    SubjectDot(colorHex = task.subjectColorHex, sizeDp = 6)
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "${task.subjectName} · ${task.estimatedMinutes}m",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onStartTaskFocus(task) },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Start focus for ${task.title}",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        CadenceHairlineDivider()
                    }
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun DailyProgressArc(
    progress: Float,
    completedMinutes: Int,
    targetMinutes: Int,
    remainingMinutes: Int,
    streakDays: Int,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "daily_progress_arc",
    )
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    val activeColor = MaterialTheme.colorScheme.primary
    val accentDotColor = MaterialTheme.colorScheme.secondary

    Box(
        modifier = Modifier
            .size(244.dp)
            .padding(8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 14.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            val topLeft = Offset(inset, inset)
            val startAngle = 135f
            val sweepTotal = 270f

            // Subtle architectural graduation ticks
            val radius = (size.minDimension - strokePx) / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            for (i in 0..12) {
                val deg = startAngle + (sweepTotal * i / 12f)
                val rad = Math.toRadians(deg.toDouble())
                val inner = radius - 14.dp.toPx()
                val outer = radius - 10.dp.toPx()
                drawLine(
                    color = trackColor,
                    start = Offset(
                        center.x + (inner * kotlin.math.cos(rad)).toFloat(),
                        center.y + (inner * kotlin.math.sin(rad)).toFloat(),
                    ),
                    end = Offset(
                        center.x + (outer * kotlin.math.cos(rad)).toFloat(),
                        center.y + (outer * kotlin.math.sin(rad)).toFloat(),
                    ),
                    strokeWidth = 1.5.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            // Track arc
            drawArc(
                color = trackColor,
                startAngle = startAngle,
                sweepAngle = sweepTotal,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )

            // Active study progress arc
            if (animatedProgress > 0.002f) {
                drawArc(
                    color = activeColor,
                    startAngle = startAngle,
                    sweepAngle = sweepTotal * animatedProgress,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }

            // Warm terracotta tip dot
            val tipAngle = Math.toRadians((startAngle + sweepTotal * animatedProgress).toDouble())
            drawCircle(
                color = accentDotColor,
                radius = 4.dp.toPx(),
                center = Offset(
                    center.x + (radius * kotlin.math.cos(tipAngle)).toFloat(),
                    center.y + (radius * kotlin.math.sin(tipAngle)).toFloat(),
                ),
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "TODAY'S TARGET · ${formatMinutesReadable(targetMinutes)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = formatMinutesReadable(completedMinutes),
                style = CadenceTimerMonoLarge.copy(fontSize = androidx.compose.ui.unit.TextUnit(38f, androidx.compose.ui.unit.TextUnitType.Sp)),
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (remainingMinutes > 0) {
                    "${formatMinutesLong(remainingMinutes)} remaining"
                } else {
                    "Daily target reached"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.LocalFireDepartment,
                    contentDescription = "Study streak",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "$streakDays day streak",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }
    }
}

private fun greetingForCurrentHour(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Quiet focus"
    }
}
