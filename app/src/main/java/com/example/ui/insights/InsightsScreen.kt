package com.example.ui.insights

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AnalyticsPeriod
import com.example.data.local.ObjectiveOutcome
import com.example.data.local.StudySessionEntity
import com.example.data.local.SubjectEntity
import com.example.data.local.UserProfilePrefs
import com.example.data.repository.ScreenTimeSnapshot
import com.example.data.repository.StudyAnalyticsSummary
import com.example.ui.components.CadenceEmptyState
import com.example.ui.components.CadenceHairlineDivider
import com.example.ui.components.CadenceSectionHeader
import com.example.ui.components.EditorialMetric
import com.example.ui.components.SubjectDot
import com.example.ui.components.formatMinutesReadable
import com.example.ui.theme.CadenceMetricMono

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InsightsScreen(
    profile: UserProfilePrefs,
    analytics: StudyAnalyticsSummary,
    sessions: List<StudySessionEntity>,
    subjects: List<SubjectEntity>,
    studyPeriod: AnalyticsPeriod,
    screenTimePeriod: AnalyticsPeriod,
    screenTimeSnapshot: ScreenTimeSnapshot,
    onSelectStudyPeriod: (AnalyticsPeriod) -> Unit,
    onSelectScreenTimePeriod: (AnalyticsPeriod) -> Unit,
    onRefreshScreenTime: () -> Unit,
    onOpenDailySummary: () -> Unit,
    onAddManualSession: (
        existingId: String?,
        name: String,
        subject: String,
        colorHex: Long,
        topic: String,
        objective: String,
        minutes: Int,
        outcome: ObjectiveOutcome,
        notes: String,
    ) -> Unit,
    onDeleteSession: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var mainTab by remember { mutableIntStateOf(0) } // 0=Study Progress, 1=Screen Time
    var showManualDialog by remember { mutableStateOf(false) }
    var editingSession by remember { mutableStateOf<StudySessionEntity?>(null) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Insights",
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    TextButton(
                        onClick = onOpenDailySummary,
                        modifier = Modifier.testTag("insights_daily_summary_button"),
                    ) {
                        Icon(Icons.Rounded.Summarize, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Daily Summary")
                    }
                }
                Spacer(Modifier.height(10.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf("Study Progress", "Screen Time").forEachIndexed { idx, label ->
                        SegmentedButton(
                            selected = mainTab == idx,
                            onClick = { mainTab = idx },
                            shape = SegmentedButtonDefaults.itemShape(idx, 2),
                            label = { Text(label) },
                        )
                    }
                }
            }

            if (mainTab == 0) {
                // --- STUDY PROGRESS & HISTORY ---
                item {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        AnalyticsPeriod.entries.forEachIndexed { idx, p ->
                            SegmentedButton(
                                selected = studyPeriod == p,
                                onClick = { onSelectStudyPeriod(p) },
                                shape = SegmentedButtonDefaults.itemShape(idx, AnalyticsPeriod.entries.size),
                                label = { Text(p.label) },
                            )
                        }
                    }
                }

                // Key Personal Records & Consistency Strip
                item {
                    val periodTotal = when (studyPeriod) {
                        AnalyticsPeriod.DAY -> analytics.todayMinutes
                        AnalyticsPeriod.WEEK -> analytics.weekMinutes
                        AnalyticsPeriod.MONTH -> analytics.monthMinutes
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        EditorialMetric(
                            label = "${studyPeriod.label} Study",
                            value = formatMinutesReadable(periodTotal),
                            accent = MaterialTheme.colorScheme.primary,
                            subtitle = "${analytics.totalCompletedSessions} sessions total",
                            modifier = Modifier.weight(1f),
                        )
                        EditorialMetric(
                            label = "Daily Avg",
                            value = formatMinutesReadable(analytics.averageDailyMinutes),
                            subtitle = "Longest ${analytics.longestSessionMinutes}m",
                            modifier = Modifier.weight(1f),
                        )
                        EditorialMetric(
                            label = "Streak",
                            value = "${analytics.currentStreakDays}d",
                            accent = MaterialTheme.colorScheme.secondary,
                            subtitle = "Best ${analytics.bestStreakDays}d · ${analytics.targetCompletionRatePercent}%",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    CadenceHairlineDivider()
                }

                // Interactive Study Bar Chart
                item {
                    CadenceSectionHeader(title = "Study Rhythm (${studyPeriod.label})")
                    StudyBarChart(
                        points = analytics.dailyMinutesHistory,
                        targetMinutes = profile.dailyStudyTargetMinutes,
                    )
                }

                // 12-Week Calendar Heatmap
                item {
                    CadenceSectionHeader(title = "Consistency Heatmap (12 Weeks)")
                    StudyHeatmapGrid(
                        days = analytics.heatmapDays,
                        dailyTargetMinutes = profile.dailyStudyTargetMinutes,
                    )
                }

                // Subject-wise Breakdown
                if (analytics.subjectMinutes.isNotEmpty()) {
                    item {
                        CadenceSectionHeader(title = "By Subject")
                        val totalSubj = analytics.subjectMinutes.values.sum().coerceAtLeast(1)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            analytics.subjectMinutes.entries.forEach { (subj, mins) ->
                                val frac = (mins.toFloat() / totalSubj.toFloat()).coerceIn(0f, 1f)
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(subj, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${formatMinutesReadable(mins)} (${(frac * 100).toInt()}%)",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { frac },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(3.dp)),
                                    )
                                }
                            }
                        }
                    }
                }

                // Study Session History + Manual Entry
                item {
                    CadenceSectionHeader(
                        title = "Session History (${sessions.size})",
                        actionLabel = "Log Manual",
                        onAction = {
                            editingSession = null
                            showManualDialog = true
                        },
                    )
                }

                if (sessions.isEmpty()) {
                    item {
                        CadenceEmptyState(
                            icon = Icons.Rounded.HourglassEmpty,
                            title = "No study sessions recorded yet",
                            message = "Complete a focus session or add a manual study record to populate your history, streaks, and heatmap.",
                            actionLabel = "Add manual record",
                            onAction = {
                                editingSession = null
                                showManualDialog = true
                            },
                        )
                    }
                } else {
                    items(sessions.take(25), key = { it.id }) { session ->
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        editingSession = session
                                        showManualDialog = true
                                    }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SubjectDot(colorHex = session.subjectColorHex, sizeDp = 9)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = session.sessionName,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        if (session.isManualEntry) {
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = "MANUAL",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.tertiary,
                                            )
                                        }
                                    }
                                    val outcomeText = ObjectiveOutcome.entries.firstOrNull { it.name == session.outcome }?.label ?: "Completed"
                                    Text(
                                        text = "${session.subjectName} · ${session.dayKey} · $outcomeText",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (session.objective.isNotBlank()) {
                                        Text(
                                            text = session.objective,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Text(
                                    text = formatMinutesReadable(session.actualDurationMinutes),
                                    style = CadenceMetricMono,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                IconButton(onClick = { onDeleteSession(session.id) }) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete session",
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            CadenceHairlineDivider()
                        }
                    }
                }
            } else {
                // --- REAL ANDROID SCREEN-TIME ANALYTICS ---
                item {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        AnalyticsPeriod.entries.forEachIndexed { idx, p ->
                            SegmentedButton(
                                selected = screenTimePeriod == p,
                                onClick = { onSelectScreenTimePeriod(p) },
                                shape = SegmentedButtonDefaults.itemShape(idx, AnalyticsPeriod.entries.size),
                                label = { Text(p.label) },
                            )
                        }
                    }
                }

                if (!screenTimeSnapshot.hasUsagePermission) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhoneAndroid,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp),
                                )
                                Text(
                                    text = "Usage Access required for real screen-time data",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = screenTimeSnapshot.unavailableReason
                                        ?: "Cadence never generates fake usage statistics. Grant Usage Access to inspect real app screen time, hourly activity, and daily limit progress.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = {
                                            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                                        },
                                        modifier = Modifier.testTag("grant_usage_access_button"),
                                    ) {
                                        Text("Open Usage Access")
                                    }
                                    OutlinedButton(onClick = onRefreshScreenTime) {
                                        Text("Refresh")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Screen Time Overview Metrics
                    item {
                        val studyMins = when (screenTimePeriod) {
                            AnalyticsPeriod.DAY -> analytics.todayMinutes
                            AnalyticsPeriod.WEEK -> analytics.weekMinutes
                            AnalyticsPeriod.MONTH -> analytics.monthMinutes
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            EditorialMetric(
                                label = "Screen Time",
                                value = formatMinutesReadable(screenTimeSnapshot.totalScreenTimeMinutes),
                                accent = MaterialTheme.colorScheme.secondary,
                                subtitle = "Limit ${formatMinutesReadable(profile.desiredScreenTimeLimitMinutes * screenTimePeriod.days)}",
                                modifier = Modifier.weight(1f),
                            )
                            EditorialMetric(
                                label = "Study vs Screen",
                                value = formatMinutesReadable(studyMins),
                                accent = MaterialTheme.colorScheme.primary,
                                subtitle = "Focused study",
                                modifier = Modifier.weight(1f),
                            )
                            EditorialMetric(
                                label = "Est. Reclaimed",
                                value = formatMinutesReadable(screenTimeSnapshot.estimatedMinutesReclaimed),
                                subtitle = "Estimate vs baseline",
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        CadenceHairlineDivider()
                    }

                    // Hourly Usage Distribution Chart (Today)
                    if (screenTimeSnapshot.hourlyDistribution.isNotEmpty()) {
                        item {
                            CadenceSectionHeader(title = "Today's Hourly Activity")
                            HourlyUsageChart(points = screenTimeSnapshot.hourlyDistribution.map { it.hour to it.minutes })
                        }
                    }

                    // Multi-day Trend Chart
                    if (screenTimeSnapshot.trendPoints.isNotEmpty()) {
                        item {
                            CadenceSectionHeader(title = "Screen-Time Trend")
                            StudyBarChart(
                                points = screenTimeSnapshot.trendPoints.map { it.label to it.screenTimeMinutes },
                                targetMinutes = profile.desiredScreenTimeLimitMinutes,
                                barColorOverride = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    }

                    // Category Breakdown
                    if (screenTimeSnapshot.categoryBreakdown.isNotEmpty()) {
                        item {
                            CadenceSectionHeader(title = "Category Breakdown")
                            val total = screenTimeSnapshot.categoryBreakdown.values.sum().coerceAtLeast(1)
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                screenTimeSnapshot.categoryBreakdown.entries.forEach { (cat, mins) ->
                                    val frac = (mins.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(cat, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            "${formatMinutesReadable(mins)} (${(frac * 100).toInt()}%)",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            CadenceHairlineDivider()
                        }
                    }

                    // Individual App Usage List + Daily Limit Progress
                    item {
                        CadenceSectionHeader(
                            title = "App Usage (${screenTimeSnapshot.appUsages.size})",
                            actionLabel = "Refresh",
                            onAction = onRefreshScreenTime,
                        )
                    }

                    if (screenTimeSnapshot.appUsages.isEmpty()) {
                        item {
                            Text(
                                text = screenTimeSnapshot.unavailableReason ?: "No foreground app usage recorded yet for this period.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        items(screenTimeSnapshot.appUsages.take(20), key = { it.packageName }) { entry ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(entry.label, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = if (entry.dailyLimitMinutes > 0) {
                                                "${entry.categoryName} · Limit ${entry.dailyLimitMinutes}m/day"
                                            } else {
                                                entry.categoryName
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        text = formatMinutesReadable(entry.usageMinutes),
                                        style = CadenceMetricMono,
                                        color = if (entry.dailyLimitMinutes > 0 && entry.usageMinutes >= entry.dailyLimitMinutes) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                }
                                if (entry.dailyLimitMinutes > 0) {
                                    val ratio = (entry.usageMinutes.toFloat() / entry.dailyLimitMinutes.toFloat()).coerceIn(0f, 1f)
                                    LinearProgressIndicator(
                                        progress = { ratio },
                                        color = if (ratio >= 1f) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(3.dp)),
                                    )
                                }
                                CadenceHairlineDivider(Modifier.padding(top = 4.dp))
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(20.dp)) }
        }
    }

    if (showManualDialog) {
        val current = editingSession
        var name by remember(current) { mutableStateOf(current?.sessionName.orEmpty()) }
        var subject by remember(current) {
            mutableStateOf(current?.subjectName ?: subjects.firstOrNull()?.name ?: "Focused Study")
        }
        var colorHex by remember(current) {
            mutableLongStateOf(current?.subjectColorHex ?: subjects.firstOrNull()?.colorHex ?: 0xFF234B3AL)
        }
        var topic by remember(current) { mutableStateOf(current?.topic.orEmpty()) }
        var objective by remember(current) { mutableStateOf(current?.objective.orEmpty()) }
        var minsInput by remember(current) { mutableStateOf((current?.actualDurationMinutes ?: 45).toString()) }
        var outcome by remember(current) {
            mutableStateOf(ObjectiveOutcome.entries.firstOrNull { it.name == current?.outcome } ?: ObjectiveOutcome.COMPLETED)
        }
        var notes by remember(current) { mutableStateOf(current?.notes.orEmpty()) }

        AlertDialog(
            onDismissRequest = { showManualDialog = false },
            title = { Text(if (current == null) "Log Manual Study Session" else "Edit Study Session") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Manually entered sessions are clearly labeled in your study history.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Session name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (subjects.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            subjects.forEach { subj ->
                                FilterChip(
                                    selected = subject == subj.name,
                                    onClick = {
                                        subject = subj.name
                                        colorHex = subj.colorHex
                                    },
                                    label = { Text(subj.name) },
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = topic,
                        onValueChange = { topic = it },
                        label = { Text("Topic (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = objective,
                        onValueChange = { objective = it },
                        label = { Text("Objective") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = minsInput,
                        onValueChange = { if (it.all(Char::isDigit) && it.length <= 3) minsInput = it },
                        label = { Text("Minutes studied") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ObjectiveOutcome.entries.forEach { opt ->
                            FilterChip(
                                selected = outcome == opt,
                                onClick = { outcome = opt },
                                label = { Text(opt.label) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddManualSession(
                            current?.id,
                            name,
                            subject,
                            colorHex,
                            topic,
                            objective,
                            (minsInput.toIntOrNull() ?: 45).coerceIn(1, 480),
                            outcome,
                            notes,
                        )
                        showManualDialog = false
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showManualDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun StudyBarChart(
    points: List<Pair<String, Int>>,
    targetMinutes: Int,
    barColorOverride: Color? = null,
) {
    if (points.isEmpty()) return
    var selectedIdx by remember(points) { mutableIntStateOf(points.lastIndex) }
    val safeSelected = selectedIdx.coerceIn(0, points.lastIndex)
    val maxVal = maxOf(points.maxOf { it.second }, targetMinutes, 30)
    val barColor = barColorOverride ?: MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = points[safeSelected].first,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = formatMinutesReadable(points[safeSelected].second),
                style = CadenceMetricMono,
                color = barColor,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(136.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            points.forEachIndexed { idx, (_, mins) ->
                val frac = (mins.toFloat() / maxVal.toFloat()).coerceIn(0.04f, 1f)
                val isSelected = idx == safeSelected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(132.dp)
                        .clickable { selectedIdx = idx },
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.74f)
                            .height((128 * frac).dp)
                            .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                            .background(if (isSelected) barColor else barColor.copy(alpha = 0.42f)),
                    )
                }
            }
        }

        // Subtle baseline & first/last labels
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp),
        ) {
            drawLine(trackColor, Offset(0f, 1f), Offset(size.width, 1f), strokeWidth = 2f)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(points.first().first, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(points.last().first, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun HourlyUsageChart(points: List<Pair<Int, Int>>) {
    val maxVal = points.maxOfOrNull { it.second }?.coerceAtLeast(10) ?: 10
    val barColor = MaterialTheme.colorScheme.tertiary
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp),
        ) {
            val count = points.size.coerceAtLeast(1)
            val gap = 3.dp.toPx()
            val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
            points.forEachIndexed { idx, (_, mins) ->
                val h = ((mins.toFloat() / maxVal.toFloat()) * (size.height - 6.dp.toPx())).coerceAtLeast(3.dp.toPx())
                drawRoundRect(
                    color = if (mins > 0) barColor else trackColor,
                    topLeft = Offset(idx * (barW + gap), size.height - h),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("12 AM", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("6 AM", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("12 PM", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("6 PM", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("11 PM", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun StudyHeatmapGrid(
    days: List<Pair<String, Int>>,
    dailyTargetMinutes: Int,
) {
    if (days.isEmpty()) return
    val baseColor = MaterialTheme.colorScheme.primary
    val emptyColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val weeks = days.chunked(7)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        weeks.forEach { week ->
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                week.forEach { (_, mins) ->
                    val ratio = (mins.toFloat() / dailyTargetMinutes.coerceAtLeast(30).toFloat())
                    val cellColor = when {
                        mins <= 0 -> emptyColor
                        ratio < 0.35f -> baseColor.copy(alpha = 0.28f)
                        ratio < 0.7f -> baseColor.copy(alpha = 0.56f)
                        ratio < 1.0f -> baseColor.copy(alpha = 0.80f)
                        else -> baseColor
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(cellColor),
                    )
                }
            }
        }
    }
}
