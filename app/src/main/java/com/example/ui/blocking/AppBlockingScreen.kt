package com.example.ui.blocking

import android.content.Intent
import android.provider.Settings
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Preview
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.blocking.BlockDecision
import com.example.blocking.BlockingInterventionActivity
import com.example.data.local.BlockedAppRuleEntity
import com.example.data.local.BlockingPrefs
import com.example.data.local.BlockingScheduleEntity
import com.example.data.local.EmergencyUnlockLogEntity
import com.example.data.repository.InstalledAppInfo
import com.example.data.repository.StudyPlannerEngine
import com.example.ui.components.CadenceHairlineDivider
import com.example.ui.components.CadenceSectionHeader
import com.example.ui.components.formatMinutesReadable
import com.example.ui.theme.CadenceMetricMono
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AppBlockingScreen(
    installedApps: List<InstalledAppInfo>,
    blockedRules: List<BlockedAppRuleEntity>,
    schedules: List<BlockingScheduleEntity>,
    blockingPrefs: BlockingPrefs,
    todayUnlocks: List<EmergencyUnlockLogEntity>,
    isAccessibilityEnabled: Boolean,
    hasUsagePermission: Boolean,
    onBack: () -> Unit,
    onRefreshPermissions: () -> Unit,
    onUpsertAppRule: (String, String, Boolean, Int, Boolean) -> Unit,
    onRemoveAppRule: (String) -> Unit,
    onAddSchedule: (String, Int, Int, Set<Int>) -> Unit,
    onToggleSchedule: (BlockingScheduleEntity) -> Unit,
    onDeleteSchedule: (String) -> Unit,
    onUpdateBlockingPrefs: (BlockingPrefs) -> Unit,
) {
    val context = LocalContext.current
    var showAppPicker by remember { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<BlockedAppRuleEntity?>(null) }
    var showScheduleDialog by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val unlocksRemaining = (blockingPrefs.dailyEmergencyUnlockLimit - todayUnlocks.size).coerceAtLeast(0)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Focus Shield") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            val previewDecision = BlockDecision(
                                shouldBlock = true,
                                packageName = blockedRules.firstOrNull()?.packageName.orEmpty(),
                                appLabel = blockedRules.firstOrNull()?.appLabel ?: "Instagram",
                                reasonTitle = "Paused during active study session",
                                encouragingSubtitle = "You're 18 minutes away from completing your study session.",
                                currentObjective = "Binary Search Trees · Complete revision & 10 questions",
                                remainingSessionMinutes = 18,
                                emergencyUnlocksRemaining = unlocksRemaining,
                                emergencyDurationMinutes = blockingPrefs.emergencyUnlockDurationMinutes,
                                emergencyWaitSeconds = blockingPrefs.emergencyWaitDelaySeconds,
                            )
                            context.startActivity(
                                BlockingInterventionActivity.createIntent(context, previewDecision, isPreview = true),
                            )
                        },
                        modifier = Modifier.testTag("blocking_preview_button"),
                    ) {
                        Icon(Icons.Rounded.Preview, contentDescription = "Preview intervention screen")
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
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // System Permission Status Card (Accessibility + Usage Access)
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(
                                        imageVector = if (isAccessibilityEnabled) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = if (isAccessibilityEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text("App Blocking Service", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = if (isAccessibilityEnabled) {
                                                "Cadence Focus Shield is active"
                                            } else {
                                                "Enable in Accessibility Settings to intercept distracting apps"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                TextButton(
                                    onClick = {
                                        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                                    },
                                ) {
                                    Text(if (isAccessibilityEnabled) "Manage" else "Enable")
                                }
                            }

                            CadenceHairlineDivider()

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(
                                        imageVector = if (hasUsagePermission) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = if (hasUsagePermission) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text("Usage Access (Daily Limits)", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = if (hasUsagePermission) {
                                                "Tracking real daily app usage"
                                            } else {
                                                "Required to enforce per-app daily usage limits"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                TextButton(
                                    onClick = {
                                        context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                                    },
                                ) {
                                    Text(if (hasUsagePermission) "Manage" else "Grant")
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Emergency calls & system utilities are always accessible.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = onRefreshPermissions) {
                                    Text("Refresh")
                                }
                            }
                        }
                    }
                }

                // Core Blocking Modes
                item {
                    CadenceSectionHeader(title = "Blocking Behavior")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Block during study sessions", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Automatically shield selected apps whenever a focus timer runs",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = blockingPrefs.blockDuringStudySessions,
                            onCheckedChange = { onUpdateBlockingPrefs(blockingPrefs.copy(blockDuringStudySessions = it)) },
                        )
                    }
                    CadenceHairlineDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Strict Focus Mode by default", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Prevent early cancellation or editing blocking rules during active sessions",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = blockingPrefs.strictFocusModeDefault,
                            onCheckedChange = { onUpdateBlockingPrefs(blockingPrefs.copy(strictFocusModeDefault = it)) },
                        )
                    }
                }

                // Managed Distracting Apps & Daily Limits
                item {
                    CadenceSectionHeader(
                        title = "Shielded Apps & Daily Limits (${blockedRules.size})",
                        actionLabel = "Add Apps",
                        onAction = { showAppPicker = true },
                    )
                }

                if (blockedRules.isEmpty()) {
                    item {
                        OutlinedButton(
                            onClick = { showAppPicker = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("add_blocked_apps_button"),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Select distracting apps from this device")
                        }
                    }
                } else {
                    items(blockedRules, key = { it.packageName }) { rule ->
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { editingRule = rule }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rule.appLabel, style = MaterialTheme.typography.titleMedium)
                                    val detail = buildList {
                                        if (rule.isAllowlisted) add("Allowlisted")
                                        else if (rule.blockDuringSessions) add("Blocked in sessions")
                                        if (rule.dailyLimitMinutes > 0) add("Daily limit: ${formatMinutesReadable(rule.dailyLimitMinutes)}")
                                    }.joinToString(" · ").ifBlank { "Tap to configure" }
                                    Text(
                                        text = detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { onRemoveAppRule(rule.packageName) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove ${rule.appLabel}")
                                }
                            }
                            CadenceHairlineDivider()
                        }
                    }
                }

                // Recurring Blocking Schedules
                item {
                    CadenceSectionHeader(
                        title = "Scheduled Blocking (${schedules.size})",
                        actionLabel = "Add Schedule",
                        onAction = { showScheduleDialog = true },
                    )
                }

                if (schedules.isEmpty()) {
                    item {
                        Text(
                            text = "Create recurring distraction-free windows, e.g. Weekdays 9:00 AM – 12:00 PM.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    items(schedules, key = { it.id }) { schedule ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Rounded.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(schedule.name, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = "${StudyPlannerEngine.formatMinutesOfDay(schedule.startMinutesOfDay)} – ${StudyPlannerEngine.formatMinutesOfDay(schedule.endMinutesOfDay)} · ${formatDaysCsv(schedule.daysOfWeekCsv)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Switch(
                                    checked = schedule.enabled,
                                    onCheckedChange = { onToggleSchedule(schedule) },
                                )
                                IconButton(onClick = { onDeleteSchedule(schedule.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete schedule")
                                }
                            }
                        }
                    }
                }

                // Emergency Access Configuration
                item {
                    CadenceSectionHeader(title = "Emergency Access")
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("Remaining today", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "$unlocksRemaining / ${blockingPrefs.dailyEmergencyUnlockLimit}",
                                    style = CadenceMetricMono,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Column {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Daily emergency unlocks", style = MaterialTheme.typography.bodyMedium)
                                    Text("${blockingPrefs.dailyEmergencyUnlockLimit}/day", style = MaterialTheme.typography.labelMedium)
                                }
                                Slider(
                                    value = blockingPrefs.dailyEmergencyUnlockLimit.toFloat(),
                                    onValueChange = {
                                        onUpdateBlockingPrefs(blockingPrefs.copy(dailyEmergencyUnlockLimit = it.roundToInt()))
                                    },
                                    valueRange = 0f..6f,
                                    steps = 5,
                                )
                            }
                            Column {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Temporary access duration", style = MaterialTheme.typography.bodyMedium)
                                    Text("${blockingPrefs.emergencyUnlockDurationMinutes} min", style = MaterialTheme.typography.labelMedium)
                                }
                                Slider(
                                    value = blockingPrefs.emergencyUnlockDurationMinutes.toFloat(),
                                    onValueChange = {
                                        onUpdateBlockingPrefs(blockingPrefs.copy(emergencyUnlockDurationMinutes = it.roundToInt()))
                                    },
                                    valueRange = 1f..15f,
                                    steps = 13,
                                )
                            }
                            Column {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Calm pause before unlocking", style = MaterialTheme.typography.bodyMedium)
                                    Text("${blockingPrefs.emergencyWaitDelaySeconds}s", style = MaterialTheme.typography.labelMedium)
                                }
                                Slider(
                                    value = blockingPrefs.emergencyWaitDelaySeconds.toFloat(),
                                    onValueChange = {
                                        onUpdateBlockingPrefs(blockingPrefs.copy(emergencyWaitDelaySeconds = it.roundToInt()))
                                    },
                                    valueRange = 0f..30f,
                                    steps = 5,
                                )
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }

    // Installed Apps Picker Dialog
    if (showAppPicker) {
        val existingPkgs = blockedRules.map { it.packageName }.toSet()
        val filtered = installedApps.filter {
            searchQuery.isBlank() || it.label.contains(searchQuery, ignoreCase = true)
        }
        AlertDialog(
            onDismissRequest = { showAppPicker = false },
            title = { Text("Select Apps to Shield") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Search installed apps") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    LazyColumn(modifier = Modifier.height(300.dp)) {
                        items(filtered, key = { it.packageName }) { app ->
                            val isAdded = app.packageName in existingPkgs
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (isAdded) {
                                            onRemoveAppRule(app.packageName)
                                        } else {
                                            onUpsertAppRule(app.packageName, app.label, true, 30, false)
                                        }
                                    }
                                    .padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(app.label, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        app.categoryName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (isAdded) {
                                    Icon(Icons.Rounded.Shield, contentDescription = "Shielded", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                            CadenceHairlineDivider()
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showAppPicker = false }) { Text("Done") }
            },
        )
    }

    // Edit Individual App Rule Dialog
    val ruleToEdit = editingRule
    if (ruleToEdit != null) {
        var blockSessions by remember(ruleToEdit.packageName) { mutableStateOf(ruleToEdit.blockDuringSessions) }
        var allowlisted by remember(ruleToEdit.packageName) { mutableStateOf(ruleToEdit.isAllowlisted) }
        var dailyLimitInput by remember(ruleToEdit.packageName) { mutableStateOf(ruleToEdit.dailyLimitMinutes.toString()) }

        AlertDialog(
            onDismissRequest = { editingRule = null },
            title = { Text(ruleToEdit.appLabel) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Block during study sessions")
                        Switch(checked = blockSessions, onCheckedChange = { blockSessions = it })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Essential allowlist (never block)")
                        Switch(checked = allowlisted, onCheckedChange = { allowlisted = it })
                    }
                    OutlinedTextField(
                        value = dailyLimitInput,
                        onValueChange = { if (it.all(Char::isDigit) && it.length <= 3) dailyLimitInput = it },
                        label = { Text("Daily usage limit (min, 0 = none)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0, 15, 30, 45, 60).forEach { mins ->
                            FilterChip(
                                selected = dailyLimitInput.toIntOrNull() == mins,
                                onClick = { dailyLimitInput = mins.toString() },
                                label = { Text(if (mins == 0) "No limit" else "${mins}m") },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpsertAppRule(
                            ruleToEdit.packageName,
                            ruleToEdit.appLabel,
                            blockSessions,
                            dailyLimitInput.toIntOrNull() ?: 0,
                            allowlisted,
                        )
                        editingRule = null
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingRule = null }) { Text("Cancel") }
            },
        )
    }

    // Add Recurring Schedule Dialog
    if (showScheduleDialog) {
        var name by remember { mutableStateOf("Morning Deep Work") }
        var startHour by remember { mutableIntStateOf(9) }
        var endHour by remember { mutableIntStateOf(12) }
        val selectedDays = remember { mutableStateListOf(1, 2, 3, 4, 5) }
        val dayLabels = listOf(1 to "M", 2 to "T", 3 to "W", 4 to "T", 5 to "F", 6 to "S", 7 to "S")

        AlertDialog(
            onDismissRequest = { showScheduleDialog = false },
            title = { Text("New Blocking Schedule") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Schedule name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Start: ${StudyPlannerEngine.formatMinutesOfDay(startHour * 60)}")
                        Text("End: ${StudyPlannerEngine.formatMinutesOfDay(endHour * 60)}")
                    }
                    Slider(
                        value = startHour.toFloat(),
                        onValueChange = {
                            startHour = it.roundToInt()
                            if (endHour <= startHour) endHour = (startHour + 1).coerceAtMost(23)
                        },
                        valueRange = 5f..22f,
                        steps = 16,
                    )
                    Slider(
                        value = endHour.toFloat(),
                        onValueChange = { endHour = it.roundToInt().coerceAtLeast(startHour + 1) },
                        valueRange = 6f..23f,
                        steps = 16,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        dayLabels.forEach { (dayNum, label) ->
                            val chosen = dayNum in selectedDays
                            FilterChip(
                                selected = chosen,
                                onClick = {
                                    if (chosen && selectedDays.size > 1) selectedDays.remove(dayNum)
                                    else if (!chosen) selectedDays.add(dayNum)
                                },
                                label = { Text(label) },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddSchedule(name, startHour * 60, endHour * 60, selectedDays.toSet())
                        showScheduleDialog = false
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showScheduleDialog = false }) { Text("Cancel") }
            },
        )
    }
}

private fun formatDaysCsv(csv: String): String {
    val days = csv.split(",").mapNotNull { it.trim().toIntOrNull() }.sorted()
    if (days == listOf(1, 2, 3, 4, 5)) return "Weekdays"
    if (days == listOf(6, 7)) return "Weekends"
    if (days.size == 7) return "Every day"
    val map = mapOf(1 to "Mon", 2 to "Tue", 3 to "Wed", 4 to "Thu", 5 to "Fri", 6 to "Sat", 7 to "Sun")
    return days.mapNotNull { map[it] }.joinToString(", ")
}
