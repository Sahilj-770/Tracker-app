package com.example.ui.settings

import android.content.Intent
import android.os.Build
import android.provider.Settings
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.AppearancePrefs
import com.example.data.local.NotificationPrefs
import com.example.data.local.SubjectEntity
import com.example.data.local.UserProfilePrefs
import com.example.ui.components.CadenceHairlineDivider
import com.example.ui.components.CadenceSectionHeader
import com.example.ui.components.formatMinutesReadable
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.SubjectPalette
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    profile: UserProfilePrefs,
    appearance: AppearancePrefs,
    notificationPrefs: NotificationPrefs,
    subjects: List<SubjectEntity>,
    onBack: () -> Unit,
    onUpdateProfile: (UserProfilePrefs) -> Unit,
    onUpdateAppearance: (AppearancePrefs) -> Unit,
    onUpdateNotifications: (NotificationPrefs) -> Unit,
    onAddSubject: (String, Long) -> Unit,
    onDeleteSubject: (String) -> Unit,
    onExportJson: suspend () -> String,
    onImportJson: (String) -> Unit,
    onClearAllData: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var displayName by remember(profile.displayName) { mutableStateOf(profile.displayName) }
    var examName by remember(profile.examName) { mutableStateOf(profile.examName) }
    var dailyTargetMins by remember(profile.dailyStudyTargetMinutes) { mutableIntStateOf(profile.dailyStudyTargetMinutes) }
    var screenLimitMins by remember(profile.desiredScreenTimeLimitMinutes) { mutableIntStateOf(profile.desiredScreenTimeLimitMinutes) }

    var newSubjectName by remember { mutableStateOf("") }
    var showImportDialog by remember { mutableStateOf(false) }
    var showPrivacyPolicyDialog by remember { mutableStateOf(false) }
    var showClearConfirmDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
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
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                // Appearance (Light / Dark / OLED Black / Dynamic Color)
                item {
                    CadenceSectionHeader(title = "Appearance")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        AppThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = appearance.themeMode == mode,
                                onClick = { onUpdateAppearance(appearance.copy(themeMode = mode)) },
                                label = { Text(mode.label) },
                                modifier = Modifier.testTag("theme_${mode.name.lowercase()}"),
                            )
                        }
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Dynamic Material You color", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Adapt palette from your Pixel / Android wallpaper",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = appearance.dynamicColor,
                                onCheckedChange = { onUpdateAppearance(appearance.copy(dynamicColor = it)) },
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    CadenceHairlineDivider()
                }

                // Study Profile & Daily Goals
                item {
                    CadenceSectionHeader(title = "Study Goals & Profile")
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { displayName = it },
                            label = { Text("Display name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = examName,
                            onValueChange = { examName = it },
                            label = { Text("Target examination or milestone") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Column {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Daily study target", style = MaterialTheme.typography.bodyMedium)
                                Text(formatMinutesReadable(dailyTargetMins), style = MaterialTheme.typography.labelLarge)
                            }
                            Slider(
                                value = dailyTargetMins.toFloat(),
                                onValueChange = { dailyTargetMins = (it / 15f).roundToInt() * 15 },
                                valueRange = 30f..720f,
                            )
                        }
                        Column {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Daily screen-time limit", style = MaterialTheme.typography.bodyMedium)
                                Text(formatMinutesReadable(screenLimitMins), style = MaterialTheme.typography.labelLarge)
                            }
                            Slider(
                                value = screenLimitMins.toFloat(),
                                onValueChange = { screenLimitMins = (it / 15f).roundToInt() * 15 },
                                valueRange = 30f..360f,
                            )
                        }
                        Button(
                            onClick = {
                                onUpdateProfile(
                                    profile.copy(
                                        displayName = displayName,
                                        examName = examName,
                                        dailyStudyTargetMinutes = dailyTargetMins,
                                        desiredScreenTimeLimitMinutes = screenLimitMins,
                                    ),
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("settings_save_profile_button"),
                        ) {
                            Text("Save Goals")
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    CadenceHairlineDivider()
                }

                // Subjects Management
                item {
                    CadenceSectionHeader(title = "Subjects (${subjects.size})")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        subjects.forEach { subj ->
                            FilterChip(
                                selected = true,
                                onClick = { if (subjects.size > 1) onDeleteSubject(subj.id) },
                                label = { Text("${subj.name} ×") },
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = newSubjectName,
                            onValueChange = { newSubjectName = it },
                            label = { Text("New subject") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedButton(
                            onClick = {
                                if (newSubjectName.isNotBlank()) {
                                    val color = SubjectPalette[subjects.size % SubjectPalette.size]
                                    onAddSubject(newSubjectName, color)
                                    newSubjectName = ""
                                }
                            },
                            modifier = Modifier.height(54.dp),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add subject")
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    CadenceHairlineDivider()
                }

                // Granular Notification Categories
                item {
                    CadenceSectionHeader(title = "Notifications & Reminders")
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SettingsSwitchRow("Upcoming study sessions", notificationPrefs.upcomingSessionAlerts) {
                            onUpdateNotifications(notificationPrefs.copy(upcomingSessionAlerts = it))
                        }
                        SettingsSwitchRow("Session completion alerts", notificationPrefs.sessionCompleteAlerts) {
                            onUpdateNotifications(notificationPrefs.copy(sessionCompleteAlerts = it))
                        }
                        SettingsSwitchRow("Break completion alerts", notificationPrefs.breakCompleteAlerts) {
                            onUpdateNotifications(notificationPrefs.copy(breakCompleteAlerts = it))
                        }
                        SettingsSwitchRow("Screen-time limit warnings", notificationPrefs.screenTimeWarningsEnabled) {
                            onUpdateNotifications(notificationPrefs.copy(screenTimeWarningsEnabled = it))
                        }
                        SettingsSwitchRow("Daily progress summary (${notificationPrefs.dailySummaryHour}:00)", notificationPrefs.dailySummaryEnabled) {
                            onUpdateNotifications(notificationPrefs.copy(dailySummaryEnabled = it))
                        }
                        if (notificationPrefs.dailySummaryEnabled) {
                            Slider(
                                value = notificationPrefs.dailySummaryHour.toFloat(),
                                onValueChange = {
                                    onUpdateNotifications(notificationPrefs.copy(dailySummaryHour = it.roundToInt()))
                                },
                                valueRange = 17f..23f,
                                steps = 5,
                            )
                        }
                        SettingsSwitchRow("Friend & study room invitations", notificationPrefs.friendInvitesEnabled) {
                            onUpdateNotifications(notificationPrefs.copy(friendInvitesEnabled = it))
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    CadenceHairlineDivider()
                }

                // Reliability, Battery, Data Export/Import, Privacy
                item {
                    CadenceSectionHeader(title = "Reliability, Data & Privacy")
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Rounded.BatteryAlert, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Battery optimization settings (timer reliability)")
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        val json = onExportJson()
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/json"
                                            putExtra(Intent.EXTRA_SUBJECT, "Cadence Study Data Backup")
                                            putExtra(Intent.EXTRA_TEXT, json)
                                        }
                                        context.startActivity(Intent.createChooser(share, "Export Cadence Backup"))
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.Upload, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Export JSON")
                            }
                            OutlinedButton(
                                onClick = { showImportDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Import JSON")
                            }
                        }

                        OutlinedButton(
                            onClick = { showPrivacyPolicyDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Rounded.Policy, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Privacy Policy & Data Storage")
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Local Mode active: All study sessions, schedules, tasks, and blocking rules are stored privately on-device using Room and DataStore.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp),
                            )
                        }

                        Button(
                            onClick = { showClearConfirmDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Rounded.DeleteForever, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Clear All Local Data")
                        }
                    }
                }

                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }

    if (showImportDialog) {
        var jsonInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("Import Cadence Backup") },
            text = {
                OutlinedTextField(
                    value = jsonInput,
                    onValueChange = { jsonInput = it },
                    label = { Text("Paste exported JSON backup") },
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onImportJson(jsonInput)
                        showImportDialog = false
                    },
                ) { Text("Restore") }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showPrivacyPolicyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyPolicyDialog = false },
            title = { Text("Cadence Privacy Commitment") },
            text = {
                Text(
                    "1. On-Device Storage: Study history, tasks, notes, and blocking preferences are stored locally in encrypted device storage.\n\n" +
                        "2. Screen-Time Usage Access: Read-only usage statistics from Android UsageStatsManager are processed exclusively on-device and never transmitted.\n\n" +
                        "3. Accessibility Service: Used strictly to observe window package changes (canRetrieveWindowContent = false) so blocked apps can show your focus intervention screen. Cadence never reads screen text, keystrokes, or messages.\n\n" +
                        "4. Full Data Control: Export your data as JSON or delete all records permanently at any time.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(onClick = { showPrivacyPolicyDialog = false }) { Text("Understood") }
            },
        )
    }

    if (showClearConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showClearConfirmDialog = false },
            title = { Text("Clear all local data?") },
            text = {
                Text("This permanently removes your study history, tasks, schedules, blocking rules, and resets onboarding. Export a JSON backup first if you want to keep a copy.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onClearAllData()
                        showClearConfirmDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("Delete Everything") }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirmDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
