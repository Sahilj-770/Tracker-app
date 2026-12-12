package com.example.ui.planner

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.PlannedBlockEntity
import com.example.data.local.PlannerPresetMode
import com.example.data.local.SubjectEntity
import com.example.data.local.UserProfilePrefs
import com.example.data.repository.StudyPlannerEngine
import com.example.ui.components.CadenceEmptyState
import com.example.ui.components.CadenceHairlineDivider
import com.example.ui.components.EditorialMetric
import com.example.ui.components.SubjectDot
import com.example.ui.components.formatMinutesReadable

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StudyPlannerScreen(
    profile: UserProfilePrefs,
    subjects: List<SubjectEntity>,
    blocks: List<PlannedBlockEntity>,
    completedTodayMinutes: Int,
    onBack: () -> Unit,
    onAutoGenerate: (PlannerPresetMode?, Int?, Int?) -> Unit,
    onAddManualBlock: (
        title: String,
        subject: String,
        colorHex: Long,
        topic: String,
        objective: String,
        durationMins: Int,
        isBreak: Boolean,
        startMinsOfDay: Int?,
        notes: String,
    ) -> Unit,
    onStartBlock: (PlannedBlockEntity) -> Unit,
    onAdjustDuration: (PlannedBlockEntity, Int) -> Unit,
    onSkipBlock: (PlannedBlockEntity) -> Unit,
    onMoveBlock: (Int, Int) -> Unit,
    onDeleteBlock: (String) -> Unit,
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var showAutoPlanDialog by remember { mutableStateOf(false) }

    val plannedStudyMinutes = blocks.filter { !it.isBreak && it.status != "SKIPPED" }.sumOf { it.durationMinutes }
    val plannedBreakMinutes = blocks.filter { it.isBreak && it.status != "SKIPPED" }.sumOf { it.durationMinutes }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Study Planner") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(
                        onClick = { showAutoPlanDialog = true },
                        modifier = Modifier.testTag("planner_auto_generate_button"),
                    ) {
                        Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Auto-Plan")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                modifier = Modifier.testTag("planner_add_block_fab"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add study block")
            }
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
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Distinct Study Time vs Break Time summary strip
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        EditorialMetric(
                            label = "Daily Target",
                            value = formatMinutesReadable(profile.dailyStudyTargetMinutes),
                            modifier = Modifier.weight(1f),
                        )
                        EditorialMetric(
                            label = "Planned Study",
                            value = formatMinutesReadable(plannedStudyMinutes),
                            accent = MaterialTheme.colorScheme.primary,
                            subtitle = "${formatMinutesReadable(completedTodayMinutes)} done",
                            modifier = Modifier.weight(1f),
                        )
                        EditorialMetric(
                            label = "Break Time",
                            value = formatMinutesReadable(plannedBreakMinutes),
                            accent = MaterialTheme.colorScheme.tertiary,
                            subtitle = "separate from study",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    CadenceHairlineDivider()
                }

                // Quick mode presets
                item {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        PlannerPresetMode.entries.forEach { preset ->
                            FilterChip(
                                selected = false,
                                onClick = { onAutoGenerate(preset, null, null) },
                                label = { Text("${preset.label} (${preset.studyMins}/${preset.shortBreakMins}m)") },
                            )
                        }
                    }
                }

                if (blocks.isEmpty()) {
                    item {
                        CadenceEmptyState(
                            icon = Icons.Rounded.AutoFixHigh,
                            title = "No blocks scheduled today",
                            message = "Tap Auto-Plan to divide your ${formatMinutesReadable(profile.dailyStudyTargetMinutes)} target into structured focus sessions and breaks.",
                            actionLabel = "Generate Today's Plan",
                            onAction = { onAutoGenerate(null, null, null) },
                        )
                    }
                } else {
                    itemsIndexed(blocks, key = { _, b -> b.id }) { index, block ->
                        val isSkipped = block.status == "SKIPPED"
                        val isDone = block.status == "COMPLETED"

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = when {
                                block.isBreak -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.6f)
                                isDone -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                                else -> MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (block.isBreak) {
                                        Icon(
                                            imageVector = Icons.Rounded.Coffee,
                                            contentDescription = "Break",
                                            tint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    } else {
                                        SubjectDot(colorHex = block.subjectColorHex, sizeDp = 10)
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = block.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            textDecoration = if (isSkipped || isDone) TextDecoration.LineThrough else null,
                                            color = if (isSkipped) {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${StudyPlannerEngine.formatMinutesOfDay(block.scheduledStartMinutesOfDay)} · ${block.durationMinutes}m · ${if (block.isBreak) "Break" else block.subjectName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        if (block.objective.isNotBlank() && !block.isBreak) {
                                            Text(
                                                text = block.objective,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }

                                    if (isDone) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Completed",
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    } else if (!isSkipped) {
                                        IconButton(onClick = { onStartBlock(block) }) {
                                            Icon(
                                                imageVector = Icons.Rounded.PlayArrow,
                                                contentDescription = "Start ${block.title}",
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                }

                                // Quick inline controls: shorten/extend, skip (recalculates), reorder, delete
                                if (!isDone) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            OutlinedButton(
                                                onClick = { onAdjustDuration(block, -5) },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                                modifier = Modifier.height(32.dp),
                                            ) {
                                                Text("-5m", style = MaterialTheme.typography.labelSmall)
                                            }
                                            OutlinedButton(
                                                onClick = { onAdjustDuration(block, +10) },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                                modifier = Modifier.height(32.dp),
                                            ) {
                                                Text("+10m", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }

                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (index > 0) {
                                                IconButton(
                                                    onClick = { onMoveBlock(index, index - 1) },
                                                    modifier = Modifier.size(36.dp),
                                                ) {
                                                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(18.dp))
                                                }
                                            }
                                            if (index < blocks.lastIndex) {
                                                IconButton(
                                                    onClick = { onMoveBlock(index, index + 1) },
                                                    modifier = Modifier.size(36.dp),
                                                ) {
                                                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(18.dp))
                                                }
                                            }
                                            if (!isSkipped) {
                                                IconButton(
                                                    onClick = { onSkipBlock(block) },
                                                    modifier = Modifier.size(36.dp),
                                                ) {
                                                    Icon(Icons.Rounded.SkipNext, contentDescription = "Skip and recalculate", modifier = Modifier.size(18.dp))
                                                }
                                            }
                                            IconButton(
                                                onClick = { onDeleteBlock(block.id) },
                                                modifier = Modifier.size(36.dp),
                                            ) {
                                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete block", modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(72.dp)) }
            }
        }
    }

    if (showAutoPlanDialog) {
        var studyMinsInput by remember { mutableStateOf(profile.preferredStudyDurationMinutes.toString()) }
        var breakMinsInput by remember { mutableStateOf(profile.preferredBreakDurationMinutes.toString()) }

        AlertDialog(
            onDismissRequest = { showAutoPlanDialog = false },
            title = { Text("Auto-Plan Today's Sessions") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Divides your remaining daily target into study sessions with short and long breaks.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = studyMinsInput,
                        onValueChange = { if (it.all(Char::isDigit) && it.length <= 3) studyMinsInput = it },
                        label = { Text("Study block duration (min)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StudyPlannerEngine.studyDurationPresets.forEach { p ->
                            FilterChip(
                                selected = studyMinsInput.toIntOrNull() == p,
                                onClick = { studyMinsInput = p.toString() },
                                label = { Text("${p}m") },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = breakMinsInput,
                        onValueChange = { if (it.all(Char::isDigit) && it.length <= 2) breakMinsInput = it },
                        label = { Text("Short break duration (min)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StudyPlannerEngine.breakDurationPresets.forEach { p ->
                            FilterChip(
                                selected = breakMinsInput.toIntOrNull() == p,
                                onClick = { breakMinsInput = p.toString() },
                                label = { Text("${p}m") },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAutoGenerate(
                            null,
                            (studyMinsInput.toIntOrNull() ?: 45).coerceIn(10, 180),
                            (breakMinsInput.toIntOrNull() ?: 10).coerceIn(2, 30),
                        )
                        showAutoPlanDialog = false
                    },
                ) {
                    Text("Generate")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAutoPlanDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var selectedSubject by remember { mutableStateOf(subjects.firstOrNull()?.name ?: "Focused Study") }
        var selectedColor by remember { mutableLongStateOf(subjects.firstOrNull()?.colorHex ?: 0xFF234B3AL) }
        var topic by remember { mutableStateOf("") }
        var objective by remember { mutableStateOf("") }
        var durationInput by remember { mutableStateOf(profile.preferredStudyDurationMinutes.toString()) }
        var isBreak by remember { mutableStateOf(false) }
        var notes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Planned Session") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("This is a break interval")
                        Switch(checked = isBreak, onCheckedChange = { isBreak = it })
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(if (isBreak) "Break label" else "Session name") },
                        placeholder = { Text(if (isBreak) "Walk & hydrate" else "e.g. Organic Chemistry Mechanisms") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (!isBreak && subjects.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                        OutlinedTextField(
                            value = topic,
                            onValueChange = { topic = it },
                            label = { Text("Topic / Chapter") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = objective,
                            onValueChange = { objective = it },
                            label = { Text("Objective") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    OutlinedTextField(
                        value = durationInput,
                        onValueChange = { if (it.all(Char::isDigit) && it.length <= 3) durationInput = it },
                        label = { Text("Duration (minutes)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes (optional)") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddManualBlock(
                            title,
                            selectedSubject,
                            selectedColor,
                            topic,
                            objective,
                            (durationInput.toIntOrNull() ?: 45).coerceIn(1, 240),
                            isBreak,
                            null,
                            notes,
                        )
                        showAddDialog = false
                    },
                ) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            },
        )
    }
}
