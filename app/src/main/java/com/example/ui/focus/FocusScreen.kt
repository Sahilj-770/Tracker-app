package com.example.ui.focus

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AmbientSoundType
import com.example.data.local.ObjectiveOutcome
import com.example.data.local.PersistedTimerState
import com.example.data.local.SubjectEntity
import com.example.data.local.TimerMode
import com.example.data.local.TimerVisualizerStyle
import com.example.data.repository.StudyPlannerEngine
import com.example.ui.PendingSessionReflection
import com.example.ui.components.CadenceHairlineDivider
import com.example.ui.components.SubjectDot
import com.example.ui.components.formatMillisAsClock
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusScreen(
    timerState: PersistedTimerState,
    subjects: List<SubjectEntity>,
    pendingReflection: PendingSessionReflection?,
    isFullScreen: Boolean,
    onToggleFullScreen: () -> Unit,
    onConfigureBeforeStart: (
        name: String,
        subject: String,
        colorHex: Long,
        topic: String,
        objective: String,
        durationMins: Int,
        mode: TimerMode,
        strict: Boolean,
    ) -> Unit,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onFinish: () -> Unit,
    onStartBreak: (Int) -> Unit,
    onSelectVisualizer: (TimerVisualizerStyle) -> Unit,
    onSelectMode: (TimerMode) -> Unit,
    onSelectAmbientSound: (AmbientSoundType) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onToggleStrictMode: (Boolean) -> Unit,
    onSubmitReflection: (ObjectiveOutcome, String, Boolean) -> Unit,
    onDismissReflection: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showSessionSetupDialog by remember { mutableStateOf(false) }
    var showSoundDialog by remember { mutableStateOf(false) }

    // Smooth UI clock synced to persisted timestamps (120Hz-friendly, minimal recompositions)
    LaunchedEffect(timerState.isRunning, timerState.lastResumedAtEpochMs) {
        nowMs = System.currentTimeMillis()
        while (timerState.isRunning) {
            delay(250L)
            nowMs = System.currentTimeMillis()
        }
    }

    val elapsedMs = timerState.computeElapsedMs(nowMs)
    val remainingMs = if (timerState.isActive) timerState.computeRemainingMs(nowMs) else timerState.targetDurationMs
    val progress = if (timerState.isActive) {
        when (timerState.mode) {
            TimerMode.COUNTDOWN -> timerState.computeProgress(nowMs)
            TimerMode.COUNT_UP -> (elapsedMs.toFloat() / timerState.targetDurationMs.coerceAtLeast(60_000L).toFloat()).coerceIn(0f, 1f)
            TimerMode.STOPWATCH -> ((elapsedMs % 3_600_000L).toFloat() / 3_600_000f)
        }
    } else 0f

    val displayMillis = when (timerState.mode) {
        TimerMode.COUNTDOWN -> remainingMs
        TimerMode.COUNT_UP, TimerMode.STOPWATCH -> elapsedMs
    }
    val timeLabel = formatMillisAsClock(displayMillis)
    val subLabel = when {
        timerState.isBreak -> "BREAK · ${(timerState.targetDurationMs / 60_000L)}M"
        timerState.isPaused -> "PAUSED · ${formatMillisAsClock(elapsedMs)} STUDIED"
        timerState.isRunning && timerState.mode == TimerMode.COUNTDOWN ->
            "${(progress * 100).toInt()}% COMPLETE"
        timerState.isRunning -> "ELAPSED · ${timerState.mode.label.uppercase()}"
        else -> "${timerState.mode.label.uppercase()} · ${(timerState.targetDurationMs / 60_000L)}M TARGET"
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 580.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar: Session title/subject + Fullscreen / Sound / Edit controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(enabled = !timerState.isActive) { showSessionSetupDialog = true },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SubjectDot(colorHex = timerState.subjectColorHex, sizeDp = 10)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (timerState.isBreak) "Restorative Break" else timerState.subjectName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = timerState.sessionName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (!timerState.isActive) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit session details",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { showSoundDialog = true },
                        modifier = Modifier.testTag("focus_ambient_sound_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = "Ambient sound: ${timerState.ambientSound.label}",
                            tint = if (timerState.ambientSound != AmbientSoundType.OFF) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    IconButton(
                        onClick = onToggleFullScreen,
                        modifier = Modifier.testTag("focus_fullscreen_button"),
                    ) {
                        Icon(
                            imageVector = if (isFullScreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                            contentDescription = if (isFullScreen) "Exit minimal full-screen mode" else "Enter minimal full-screen mode",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (timerState.objective.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = timerState.objective,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(16.dp))

            // Visualizer style selector (hidden in ultra-minimal fullscreen mode)
            AnimatedVisibility(visible = !isFullScreen) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TimerVisualizerStyle.entries.forEach { style ->
                        FilterChip(
                            selected = timerState.visualizerStyle == style,
                            onClick = { onSelectVisualizer(style) },
                            label = { Text(style.label) },
                            modifier = Modifier.testTag("visualizer_${style.name.lowercase()}"),
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // Main Animated Visualizer Centerpiece
            AnimatedContent(
                targetState = timerState.visualizerStyle,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "timer_visualizer_switch",
            ) { style ->
                when (style) {
                    TimerVisualizerStyle.HOURGLASS -> HourglassVisualizer(
                        progress = progress,
                        isRunning = timerState.isRunning,
                        timeLabel = timeLabel,
                        subLabel = subLabel,
                    )
                    TimerVisualizerStyle.MINIMAL_DIGITAL -> MinimalDigitalVisualizer(
                        progress = progress,
                        timeLabel = timeLabel,
                        subLabel = subLabel,
                    )
                    TimerVisualizerStyle.CIRCULAR_RING -> CircularRingVisualizer(
                        progress = progress,
                        timeLabel = timeLabel,
                        subLabel = subLabel,
                    )
                    TimerVisualizerStyle.FLIP_CLOCK -> FlipClockVisualizer(
                        displayMillis = displayMillis,
                        subLabel = subLabel,
                    )
                    TimerVisualizerStyle.AMBIENT -> AmbientHorizonVisualizer(
                        progress = progress,
                        isRunning = timerState.isRunning,
                        timeLabel = timeLabel,
                        subLabel = subLabel,
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            // Primary Timer Controls
            if (!timerState.isActive) {
                Button(
                    onClick = {
                        if (timerState.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onStart()
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("focus_start_button"),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Begin Focus Session", style = MaterialTheme.typography.labelLarge)
                }

                Spacer(Modifier.height(14.dp))

                // Mode Switcher (Countdown / Count-up / Stopwatch)
                AnimatedVisibility(visible = !isFullScreen) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            TimerMode.entries.forEachIndexed { idx, mode ->
                                SegmentedButton(
                                    selected = timerState.mode == mode,
                                    onClick = { onSelectMode(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(idx, TimerMode.entries.size),
                                    label = { Text(mode.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                )
                            }
                        }

                        // Quick duration presets
                        if (timerState.mode != TimerMode.STOPWATCH) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                listOf(15, 25, 30, 45, 50, 60, 90, 120).forEach { mins ->
                                    val selected = (timerState.targetDurationMs / 60_000L).toInt() == mins && !timerState.isBreak
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            onConfigureBeforeStart(
                                                timerState.sessionName,
                                                timerState.subjectName,
                                                timerState.subjectColorHex,
                                                timerState.topic,
                                                timerState.objective,
                                                mins,
                                                timerState.mode,
                                                timerState.strictMode,
                                            )
                                        },
                                        label = { Text("${mins}m") },
                                    )
                                }
                            }
                        }

                        CadenceHairlineDivider()

                        // Quick toggles: Strict Focus, Haptics, Short Break
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text("Strict Focus Mode", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Disables early stop & rule edits",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Switch(
                                checked = timerState.strictMode,
                                onCheckedChange = onToggleStrictMode,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Vibration,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(10.dp))
                                Text("Haptic feedback", style = MaterialTheme.typography.titleSmall)
                            }
                            Switch(
                                checked = timerState.hapticsEnabled,
                                onCheckedChange = onToggleHaptics,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = { showSessionSetupDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Session details")
                            }
                            OutlinedButton(
                                onClick = { onStartBreak(10) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("10m Break")
                            }
                        }
                    }
                }
            } else {
                // Active session controls
                if (timerState.strictMode && timerState.mode == TimerMode.COUNTDOWN) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Strict Focus active · Stay with this session until it concludes",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        FilledTonalButton(
                            onClick = {
                                if (timerState.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (timerState.isPaused) onResume() else onPause()
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("focus_pause_resume_button"),
                        ) {
                            Icon(
                                imageVector = if (timerState.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                contentDescription = null,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(if (timerState.isPaused) "Resume" else "Pause")
                        }

                        Button(
                            onClick = {
                                if (timerState.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onFinish()
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("focus_finish_button"),
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Complete")
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    // Named Session Setup Dialog
    if (showSessionSetupDialog) {
        SessionSetupDialog(
            initialState = timerState,
            subjects = subjects,
            onDismiss = { showSessionSetupDialog = false },
            onConfirm = { name, subj, color, topic, obj, mins, strict ->
                onConfigureBeforeStart(name, subj, color, topic, obj, mins, timerState.mode, strict)
                showSessionSetupDialog = false
            },
        )
    }

    // Ambient Sound Dialog
    if (showSoundDialog) {
        AlertDialog(
            onDismissRequest = { showSoundDialog = false },
            title = { Text("Ambient Sound") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AmbientSoundType.entries.forEach { sound ->
                        val selected = timerState.ambientSound == sound
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectAmbientSound(sound)
                                    showSoundDialog = false
                                }
                                .padding(vertical = 12.dp, horizontal = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(sound.label, style = MaterialTheme.typography.bodyLarge)
                            if (selected) {
                                Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSoundDialog = false }) { Text("Done") }
            },
        )
    }

    // Session Completion Reflection Dialog
    if (pendingReflection != null) {
        SessionReflectionDialog(
            reflection = pendingReflection,
            onSubmit = onSubmitReflection,
            onDismiss = onDismissReflection,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SessionSetupDialog(
    initialState: PersistedTimerState,
    subjects: List<SubjectEntity>,
    onDismiss: () -> Unit,
    onConfirm: (String, String, Long, String, String, Int, Boolean) -> Unit,
) {
    var sessionName by remember { mutableStateOf(initialState.sessionName) }
    var selectedSubject by remember { mutableStateOf(initialState.subjectName) }
    var selectedColor by remember { mutableLongStateOf(initialState.subjectColorHex) }
    var topic by remember { mutableStateOf(initialState.topic) }
    var objective by remember { mutableStateOf(initialState.objective) }
    var durationInput by remember { mutableStateOf((initialState.targetDurationMs / 60_000L).toInt().toString()) }
    var strict by remember { mutableStateOf(initialState.strictMode) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Configure Study Session") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = sessionName,
                    onValueChange = { sessionName = it },
                    label = { Text("Session name") },
                    placeholder = { Text("e.g. Binary Search Trees") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (subjects.isNotEmpty()) {
                    Text("Subject", style = MaterialTheme.typography.labelMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        subjects.forEach { subj ->
                            FilterChip(
                                selected = selectedSubject == subj.name,
                                onClick = {
                                    selectedSubject = subj.name
                                    selectedColor = subj.colorHex
                                },
                                label = { Text(subj.name) },
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it },
                    label = { Text("Topic or chapter (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = objective,
                    onValueChange = { objective = it },
                    label = { Text("Study objective") },
                    placeholder = { Text("e.g. Complete revision & solve 10 questions") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = durationInput,
                    onValueChange = { if (it.all(Char::isDigit) && it.length <= 3) durationInput = it },
                    label = { Text("Duration (minutes)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StudyPlannerEngine.studyDurationPresets.take(6).forEach { preset ->
                        FilterChip(
                            selected = durationInput.toIntOrNull() == preset,
                            onClick = { durationInput = preset.toString() },
                            label = { Text("${preset}m") },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Strict Focus Mode", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = strict, onCheckedChange = { strict = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val mins = (durationInput.toIntOrNull() ?: 45).coerceIn(1, 240)
                    onConfirm(sessionName, selectedSubject, selectedColor, topic, objective, mins, strict)
                },
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun SessionReflectionDialog(
    reflection: PendingSessionReflection,
    onSubmit: (ObjectiveOutcome, String, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var outcome by remember { mutableStateOf(ObjectiveOutcome.COMPLETED) }
    var notes by remember { mutableStateOf("") }
    var completeLinkedTask by remember { mutableStateOf(reflection.linkedTaskId != null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Session Complete · ${reflection.actualDurationMinutes}m") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "${reflection.subjectName} — ${reflection.sessionName}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (reflection.objective.isNotBlank()) {
                    Text(
                        text = "Objective: ${reflection.objective}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text("How did your objective go?", style = MaterialTheme.typography.labelMedium)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ObjectiveOutcome.entries.forEach { option ->
                        FilterChip(
                            selected = outcome == option,
                            onClick = { outcome = option },
                            label = { Text(option.label) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Reflection notes (optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (reflection.linkedTaskId != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { completeLinkedTask = !completeLinkedTask },
                    ) {
                        Checkbox(checked = completeLinkedTask, onCheckedChange = { completeLinkedTask = it })
                        Spacer(Modifier.width(8.dp))
                        Text("Mark linked task completed", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(outcome, notes, completeLinkedTask) },
                modifier = Modifier.testTag("save_session_reflection_button"),
            ) {
                Text("Save to History")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Quick Save") }
        },
    )
}
