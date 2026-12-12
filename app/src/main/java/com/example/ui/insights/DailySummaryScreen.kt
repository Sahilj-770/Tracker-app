package com.example.ui.insights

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.data.repository.DailySummaryReport
import com.example.ui.components.CadenceHairlineDivider
import com.example.ui.components.CadenceSectionHeader
import com.example.ui.components.EditorialMetric
import com.example.ui.components.formatMinutesLong
import com.example.ui.components.formatMinutesReadable
import com.example.ui.theme.CadenceTimerMonoMedium

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailySummaryScreen(
    summary: DailySummaryReport,
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Daily Summary") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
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
                    Text(
                        text = summary.dayKey,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${formatMinutesLong(summary.actualStudyMinutes)} studied",
                        style = CadenceTimerMonoMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(6.dp))
                    val deltaSign = if (summary.deltaVsPreviousDayMinutes >= 0) "+" else ""
                    Text(
                        text = "${summary.completionPercent}% of ${formatMinutesReadable(summary.targetMinutes)} target · $deltaSign${summary.deltaVsPreviousDayMinutes}m vs yesterday",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { (summary.completionPercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                    )
                }

                item {
                    CadenceHairlineDivider()
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        EditorialMetric(
                            label = "Sessions",
                            value = "${summary.completedSessionsCount}",
                            modifier = Modifier.weight(1f),
                        )
                        EditorialMetric(
                            label = "Tasks Done",
                            value = "${summary.completedTasksCount}",
                            modifier = Modifier.weight(1f),
                        )
                        EditorialMetric(
                            label = "Emergency",
                            value = "${summary.emergencyUnlocksUsed}",
                            subtitle = "unlocks used",
                            modifier = Modifier.weight(1f),
                        )
                        EditorialMetric(
                            label = "Screen Time",
                            value = summary.totalScreenTimeMinutes?.let { formatMinutesReadable(it) } ?: "—",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    CadenceHairlineDivider()
                }

                if (summary.subjectsStudied.isNotEmpty()) {
                    item {
                        CadenceSectionHeader(title = "Subjects Studied")
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            summary.subjectsStudied.forEach { (subject, mins) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(subject, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        formatMinutesReadable(mins),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }

                if (summary.topDistractingApps.isNotEmpty()) {
                    item {
                        CadenceSectionHeader(title = "Most-Used Apps Today")
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            summary.topDistractingApps.forEach { app ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(app.label, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        formatMinutesReadable(app.usageMinutes),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    CadenceSectionHeader(title = "Suggestions for Tomorrow")
                }

                items(summary.suggestionsForTomorrow) { tip ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = tip,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }

                item { Spacer(Modifier.height(20.dp)) }
            }
        }
    }
}
