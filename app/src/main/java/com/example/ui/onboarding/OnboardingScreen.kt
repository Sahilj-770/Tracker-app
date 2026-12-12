package com.example.ui.onboarding

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.PrepGoalType
import com.example.data.repository.InstalledAppInfo
import com.example.data.repository.ScreenTimeSnapshot
import com.example.data.repository.StudyPlannerEngine
import com.example.ui.components.CadenceHairlineDivider
import com.example.ui.components.formatMinutesLong
import com.example.ui.components.formatMinutesReadable
import com.example.ui.theme.CadenceMetricMono
import java.util.Calendar
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    installedApps: List<InstalledAppInfo>,
    screenTimeSnapshot: ScreenTimeSnapshot,
    onRefreshPermissions: () -> Unit,
    onComplete: (
        displayName: String,
        prepGoalType: PrepGoalType,
        examName: String,
        examDateEpochMs: Long?,
        subjectNames: List<String>,
        currentScreenTimeMinutes: Int,
        desiredScreenTimeLimitMinutes: Int,
        dailyStudyTargetMinutes: Int,
        preferredStudyDurationMinutes: Int,
        preferredBreakDurationMinutes: Int,
        selectedDistractingApps: List<InstalledAppInfo>,
        prefersStudyingWithFriends: Boolean,
    ) -> Unit,
) {
    val context = LocalContext.current
    var step by remember { mutableIntStateOf(0) }
    val totalSteps = 7

    var displayName by remember { mutableStateOf("") }
    var prepGoalType by remember { mutableStateOf(PrepGoalType.COLLEGE_EXAMS) }
    var examName by remember { mutableStateOf("") }
    var examDaysAway by remember { mutableStateOf("") }

    val selectedSubjects = remember { mutableStateListOf("Mathematics", "Data Structures") }
    var customSubjectInput by remember { mutableStateOf("") }

    var currentScreenTimeMinutes by remember { mutableIntStateOf(180) }
    var desiredScreenLimitMinutes by remember { mutableIntStateOf(120) }

    var dailyTargetHours by remember { mutableIntStateOf(4) }
    var dailyTargetExtraMins by remember { mutableIntStateOf(0) }
    var preferredStudyMinutes by remember { mutableIntStateOf(45) }
    var preferredBreakMinutes by remember { mutableIntStateOf(10) }

    val selectedBlockPackages = remember { mutableStateListOf<String>() }
    var prefersFriends by remember { mutableStateOf(false) }

    // Automatically fill actual daily screen time when Usage Access is granted
    LaunchedEffect(screenTimeSnapshot.hasUsagePermission, screenTimeSnapshot.totalScreenTimeMinutes) {
        if (screenTimeSnapshot.hasUsagePermission && screenTimeSnapshot.totalScreenTimeMinutes > 0) {
            currentScreenTimeMinutes = screenTimeSnapshot.totalScreenTimeMinutes
            desiredScreenLimitMinutes = (screenTimeSnapshot.totalScreenTimeMinutes * 0.7f)
                .roundToInt()
                .coerceIn(30, 360)
        }
    }

    val dailyStudyTargetTotal = (dailyTargetHours * 60 + dailyTargetExtraMins).coerceAtLeast(30)
    val suggestedSubjects = listOf(
        "Mathematics", "Physics", "Chemistry", "Biology", "Data Structures",
        "Algorithms", "History", "Economics", "Literature", "Medicine", "Law", "Design",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .padding(horizontal = 24.dp),
        ) {
            // Top bar with subtle progress hairline
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (step > 0) {
                    IconButton(
                        onClick = { step-- },
                        modifier = Modifier.testTag("onboarding_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Previous step",
                        )
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.HourglassTop,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "CADENCE",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Text(
                    text = "${step + 1} / $totalSteps",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { (step + 1).toFloat() / totalSteps.toFloat() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.outlineVariant,
            )

            // Main step content
            AnimatedContent(
                targetState = step,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                transitionSpec = {
                    val forward = targetState > initialState
                    (slideInHorizontally(tween(260)) { if (forward) it / 4 else -it / 4 } + fadeIn(tween(220)))
                        .togetherWith(
                            slideOutHorizontally(tween(220)) { if (forward) -it / 5 else it / 5 } + fadeOut(tween(180)),
                        )
                },
                label = "onboarding_step",
            ) { currentStep ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    when (currentStep) {
                        0 -> {
                            Text(
                                text = "Design a calmer\nstudy rhythm.",
                                style = MaterialTheme.typography.displaySmall,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = "Tell Cadence what you are working toward so it can shape your daily blocks, focus shield, and study targets.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedTextField(
                                value = displayName,
                                onValueChange = { displayName = it },
                                label = { Text("Your first name") },
                                placeholder = { Text("e.g. Maya") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_name_input"),
                            )
                            Text(
                                text = "WHAT ARE YOU PREPARING FOR?",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                PrepGoalType.entries.forEach { goal ->
                                    val selected = prepGoalType == goal
                                    Surface(
                                        onClick = { prepGoalType = goal },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                        } else {
                                            MaterialTheme.colorScheme.surface
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                        ),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 14.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = goal.label,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            if (selected) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = "Selected",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = examName,
                                onValueChange = { examName = it },
                                label = { Text("Examination or milestone name (optional)") },
                                placeholder = { Text("e.g. Finals, MCAT, AWS Solutions Architect") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = examDaysAway,
                                onValueChange = { if (it.all(Char::isDigit) && it.length <= 3) examDaysAway = it },
                                label = { Text("Days until exam date (optional)") },
                                placeholder = { Text("e.g. 45") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        1 -> {
                            Text(
                                text = "Your current subjects",
                                style = MaterialTheme.typography.headlineLarge,
                            )
                            Text(
                                text = "Choose the subjects you study most often. You can add or rename them anytime.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                suggestedSubjects.forEach { subj ->
                                    val chosen = selectedSubjects.any { it.equals(subj, ignoreCase = true) }
                                    FilterChip(
                                        selected = chosen,
                                        onClick = {
                                            if (chosen) {
                                                selectedSubjects.removeAll { it.equals(subj, ignoreCase = true) }
                                            } else {
                                                selectedSubjects.add(subj)
                                            }
                                        },
                                        label = { Text(subj) },
                                    )
                                }
                            }
                            CadenceHairlineDivider()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedTextField(
                                    value = customSubjectInput,
                                    onValueChange = { customSubjectInput = it },
                                    label = { Text("Add another subject") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedButton(
                                    onClick = {
                                        val clean = customSubjectInput.trim()
                                        if (clean.isNotBlank() && selectedSubjects.none { it.equals(clean, ignoreCase = true) }) {
                                            selectedSubjects.add(clean)
                                            customSubjectInput = ""
                                        }
                                    },
                                    modifier = Modifier.height(54.dp),
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Add subject")
                                }
                            }
                            if (selectedSubjects.isNotEmpty()) {
                                Text(
                                    text = "Selected: ${selectedSubjects.joinToString(" · ")}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }

                        2 -> {
                            Text(
                                text = "Screen-time baseline",
                                style = MaterialTheme.typography.headlineLarge,
                            )
                            Text(
                                text = "Grant Usage Access so Cadence can read your real Android screen time instead of guessing, and enforce daily app limits accurately.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = if (screenTimeSnapshot.hasUsagePermission) {
                                            "Usage Access connected"
                                        } else {
                                            "Optional: Connect Android Usage Access"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (screenTimeSnapshot.hasUsagePermission) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                    Text(
                                        text = if (screenTimeSnapshot.hasUsagePermission) {
                                            "Detected today's screen time: ${formatMinutesLong(screenTimeSnapshot.totalScreenTimeMinutes)}"
                                        } else {
                                            "Read-only on-device statistics. Never shared with friends or third parties."
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = {
                                                context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                                            },
                                        ) {
                                            Text(if (screenTimeSnapshot.hasUsagePermission) "Manage permission" else "Open Usage Access")
                                        }
                                        TextButton(onClick = onRefreshPermissions) {
                                            Text("Refresh")
                                        }
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("Current daily screen time", style = MaterialTheme.typography.titleMedium)
                                    Text(formatMinutesReadable(currentScreenTimeMinutes), style = CadenceMetricMono)
                                }
                                Slider(
                                    value = currentScreenTimeMinutes.toFloat(),
                                    onValueChange = { currentScreenTimeMinutes = it.roundToInt() },
                                    valueRange = 30f..480f,
                                    steps = 29,
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("Desired daily screen-time limit", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        formatMinutesReadable(desiredScreenLimitMinutes),
                                        style = CadenceMetricMono,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Slider(
                                    value = desiredScreenLimitMinutes.toFloat(),
                                    onValueChange = { desiredScreenLimitMinutes = it.roundToInt() },
                                    valueRange = 30f..360f,
                                    steps = 21,
                                )
                            }
                        }

                        3 -> {
                            Text(
                                text = "Daily study target & rhythm",
                                style = MaterialTheme.typography.headlineLarge,
                            )
                            Text(
                                text = "Cadence divides your daily target into balanced focus blocks with restorative breaks.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Daily study target", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    formatMinutesLong(dailyStudyTargetTotal),
                                    style = CadenceMetricMono,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Slider(
                                value = dailyTargetHours.toFloat(),
                                onValueChange = { dailyTargetHours = it.roundToInt() },
                                valueRange = 1f..12f,
                                steps = 10,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(0, 15, 30, 45).forEach { extra ->
                                    FilterChip(
                                        selected = dailyTargetExtraMins == extra,
                                        onClick = { dailyTargetExtraMins = extra },
                                        label = { Text("+${extra}m") },
                                    )
                                }
                            }

                            CadenceHairlineDivider()

                            Text("Preferred study session duration", style = MaterialTheme.typography.titleMedium)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                StudyPlannerEngine.studyDurationPresets.forEach { preset ->
                                    FilterChip(
                                        selected = preferredStudyMinutes == preset,
                                        onClick = { preferredStudyMinutes = preset },
                                        label = { Text("${preset}m") },
                                    )
                                }
                            }

                            Text("Preferred break duration", style = MaterialTheme.typography.titleMedium)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                StudyPlannerEngine.breakDurationPresets.forEach { preset ->
                                    FilterChip(
                                        selected = preferredBreakMinutes == preset,
                                        onClick = { preferredBreakMinutes = preset },
                                        label = { Text("${preset}m") },
                                    )
                                }
                            }
                        }

                        4 -> {
                            Text(
                                text = "Protect your attention",
                                style = MaterialTheme.typography.headlineLarge,
                            )
                            Text(
                                text = "Select installed apps you want Cadence to shield during study sessions. Essential calling and system apps are always accessible.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (installedApps.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.width(12.dp))
                                        Text(
                                            text = "You can configure app blocking rules and daily limits anytime inside Focus Shield.",
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    }
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    installedApps.take(16).forEach { appInfo ->
                                        val checked = appInfo.packageName in selectedBlockPackages
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    if (checked) selectedBlockPackages.remove(appInfo.packageName)
                                                    else selectedBlockPackages.add(appInfo.packageName)
                                                }
                                                .padding(vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(appInfo.label, style = MaterialTheme.typography.titleMedium)
                                                Text(
                                                    appInfo.categoryName,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            Checkbox(
                                                checked = checked,
                                                onCheckedChange = { isChecked ->
                                                    if (isChecked) {
                                                        if (appInfo.packageName !in selectedBlockPackages) selectedBlockPackages.add(appInfo.packageName)
                                                    } else {
                                                        selectedBlockPackages.remove(appInfo.packageName)
                                                    }
                                                },
                                            )
                                        }
                                        CadenceHairlineDivider()
                                    }
                                }
                            }
                        }

                        5 -> {
                            Text(
                                text = "How do you study best?",
                                style = MaterialTheme.typography.headlineLarge,
                            )
                            Text(
                                text = "Cadence works completely offline on your device in Local Mode, and lets you connect with friends via private shareable study codes whenever you choose.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            listOf(
                                Triple(false, "Quiet solo focus", "Minimal interface centered on your own rhythm and streaks."),
                                Triple(true, "Accountability with friends", "Share live study status, join study rooms, and celebrate consistency."),
                            ).forEach { (withFriends, title, desc) ->
                                val selected = prefersFriends == withFriends
                                Surface(
                                    onClick = { prefersFriends = withFriends },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = if (withFriends) Icons.Rounded.Group else Icons.Rounded.Person,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                        Spacer(Modifier.width(14.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(title, style = MaterialTheme.typography.titleMedium)
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                desc,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Local-first privacy", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Your sessions, tasks, and notes stay stored locally in Room on this device. You can export or restore a full JSON backup anytime in Settings.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        6 -> {
                            val blocksCount = ((dailyStudyTargetTotal + preferredStudyMinutes - 1) / preferredStudyMinutes).coerceAtLeast(1)
                            val reclaimedEstimate = (currentScreenTimeMinutes - desiredScreenLimitMinutes).coerceAtLeast(0)
                            Text(
                                text = "Your personalised plan",
                                style = MaterialTheme.typography.headlineLarge,
                            )
                            Text(
                                text = "Everything below is tailored to your preferences and can be refined anytime.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            CadenceHairlineDivider()
                            PlanSummaryRow("Goal", examName.ifBlank { prepGoalType.label })
                            CadenceHairlineDivider()
                            PlanSummaryRow("Daily study target", formatMinutesLong(dailyStudyTargetTotal))
                            CadenceHairlineDivider()
                            PlanSummaryRow("Session cadence", "$blocksCount × ${preferredStudyMinutes}m focus · ${preferredBreakMinutes}m breaks")
                            CadenceHairlineDivider()
                            PlanSummaryRow("Subjects", selectedSubjects.ifEmpty { listOf("Core Study") }.joinToString(", "))
                            CadenceHairlineDivider()
                            PlanSummaryRow(
                                "Screen-time goal",
                                "${formatMinutesReadable(desiredScreenLimitMinutes)}/day" +
                                    if (reclaimedEstimate > 0) " (est. ${formatMinutesReadable(reclaimedEstimate)} reclaimed)" else "",
                            )
                            CadenceHairlineDivider()
                            PlanSummaryRow(
                                "Shielded apps",
                                if (selectedBlockPackages.isEmpty()) "Configure later" else "${selectedBlockPackages.size} selected",
                            )
                        }
                    }
                }
            }

            // Bottom action bar
            CadenceHairlineDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (step < totalSteps - 1) {
                    TextButton(
                        onClick = { step = totalSteps - 1 },
                        modifier = Modifier.testTag("onboarding_skip_button"),
                    ) {
                        Text("Skip to summary")
                    }
                    Button(
                        onClick = { step++ },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("onboarding_next_button"),
                    ) {
                        Text("Continue", modifier = Modifier.padding(horizontal = 12.dp))
                    }
                } else {
                    Button(
                        onClick = {
                            val days = examDaysAway.toIntOrNull()
                            val examEpoch = if (days != null && days > 0) {
                                Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, days) }.timeInMillis
                            } else null
                            val blockedApps = installedApps.filter { it.packageName in selectedBlockPackages }
                            onComplete(
                                displayName,
                                prepGoalType,
                                examName,
                                examEpoch,
                                selectedSubjects.toList(),
                                currentScreenTimeMinutes,
                                desiredScreenLimitMinutes,
                                dailyStudyTargetTotal,
                                preferredStudyMinutes,
                                preferredBreakMinutes,
                                blockedApps,
                                prefersFriends,
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("onboarding_finish_button"),
                    ) {
                        Text("Begin studying", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanSummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
