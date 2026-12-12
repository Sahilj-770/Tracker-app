package com.example.ui.tasks

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.StudyTaskEntity
import com.example.data.local.SubjectEntity
import com.example.data.local.SubtaskEntity
import com.example.data.local.TaskPriority
import com.example.data.local.TaskRecurrence
import com.example.data.repository.CadenceRepository
import com.example.ui.components.CadenceEmptyState
import com.example.ui.components.CadenceHairlineDivider
import com.example.ui.components.SubjectDot

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TasksScreen(
    tasks: List<StudyTaskEntity>,
    subtasks: List<SubtaskEntity>,
    subjects: List<SubjectEntity>,
    onUpsertTask: (
        existingId: String?,
        title: String,
        subjectName: String,
        colorHex: Long,
        dueDayKey: String,
        priority: TaskPriority,
        recurrence: TaskRecurrence,
        estimatedMinutes: Int,
        notes: String,
    ) -> Unit,
    onToggleTask: (StudyTaskEntity) -> Unit,
    onMoveTask: (String, Boolean) -> Unit,
    onDeleteTask: (String) -> Unit,
    onAddSubtask: (String, String) -> Unit,
    onToggleSubtask: (SubtaskEntity) -> Unit,
    onDeleteSubtask: (String) -> Unit,
    onStartFocusFromTask: (StudyTaskEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = CadenceRepository.todayDayKey()
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Today, 1=Upcoming, 2=Completed
    var showTaskDialog by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<StudyTaskEntity?>(null) }
    var expandedTaskId by remember { mutableStateOf<String?>(null) }

    val filteredTasks = remember(tasks, selectedTab, today) {
        when (selectedTab) {
            0 -> tasks.filter { !it.isCompleted && it.dueDayKey <= today }
            1 -> tasks.filter { !it.isCompleted && it.dueDayKey > today }
            else -> tasks.filter { it.isCompleted }
        }
    }

    val subtasksByTask = remember(subtasks) { subtasks.groupBy { it.taskId } }

    Scaffold(
        modifier = modifier,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingTask = null
                    showTaskDialog = true
                },
                modifier = Modifier.testTag("tasks_add_fab"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add study task")
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .padding(horizontal = 20.dp),
            ) {
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Tasks",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(14.dp))

                val tabs = listOf("Today", "Upcoming", "Completed")
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    tabs.forEachIndexed { idx, label ->
                        SegmentedButton(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            shape = SegmentedButtonDefaults.itemShape(idx, tabs.size),
                            label = { Text(label) },
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                if (filteredTasks.isEmpty()) {
                    CadenceEmptyState(
                        icon = Icons.Rounded.TaskAlt,
                        title = when (selectedTab) {
                            0 -> "Nothing due today"
                            1 -> "No upcoming tasks"
                            else -> "No completed tasks yet"
                        },
                        message = "Create study tasks with subjects, subtasks, and time estimates, then launch a focus session directly from any task.",
                        actionLabel = if (selectedTab != 2) "Create task" else null,
                        onAction = if (selectedTab != 2) {
                            {
                                editingTask = null
                                showTaskDialog = true
                            }
                        } else null,
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 84.dp),
                    ) {
                        items(filteredTasks, key = { it.id }) { task ->
                            val taskSubtasks = subtasksByTask[task.id].orEmpty()
                            val expanded = expandedTaskId == task.id
                            var newSubtaskText by remember(task.id) { mutableStateOf("") }

                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            expandedTaskId = if (expanded) null else task.id
                                        }
                                        .padding(vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    IconButton(
                                        onClick = { onToggleTask(task) },
                                        modifier = Modifier.size(48.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (task.isCompleted) {
                                                Icons.Rounded.CheckCircle
                                            } else {
                                                Icons.Rounded.CheckCircleOutline
                                            },
                                            contentDescription = if (task.isCompleted) "Mark incomplete" else "Mark complete",
                                            tint = if (task.isCompleted) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                        )
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = task.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null,
                                            color = if (task.isCompleted) {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(Modifier.height(3.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            SubjectDot(colorHex = task.subjectColorHex, sizeDp = 7)
                                            Spacer(Modifier.width(6.dp))
                                            val priorityLabel = TaskPriority.entries.firstOrNull { it.name == task.priority }?.label ?: "Medium"
                                            val recurSuffix = if (task.recurrence != TaskRecurrence.NONE.name) {
                                                " · ${TaskRecurrence.entries.firstOrNull { it.name == task.recurrence }?.label ?: ""}"
                                            } else ""
                                            val subSuffix = if (taskSubtasks.isNotEmpty()) {
                                                " · ${taskSubtasks.count { it.isCompleted }}/${taskSubtasks.size} steps"
                                            } else ""
                                            Text(
                                                text = "${task.subjectName} · ${task.estimatedMinutes}m · $priorityLabel$recurSuffix$subSuffix",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }

                                    if (!task.isCompleted) {
                                        IconButton(
                                            onClick = { onStartFocusFromTask(task) },
                                            modifier = Modifier.size(48.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PlayArrow,
                                                contentDescription = "Focus on ${task.title}",
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }

                                    Icon(
                                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = if (expanded) "Collapse details" else "Expand details",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                // Smooth expandable subtasks & actions
                                AnimatedVisibility(visible = expanded) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 48.dp, bottom = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        if (task.notes.isNotBlank()) {
                                            Text(
                                                text = task.notes,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }

                                        taskSubtasks.forEach { sub ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Checkbox(
                                                    checked = sub.isCompleted,
                                                    onCheckedChange = { onToggleSubtask(sub) },
                                                )
                                                Text(
                                                    text = sub.title,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    textDecoration = if (sub.isCompleted) TextDecoration.LineThrough else null,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                IconButton(onClick = { onDeleteSubtask(sub.id) }) {
                                                    Icon(
                                                        Icons.Rounded.DeleteOutline,
                                                        contentDescription = "Delete subtask",
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                }
                                            }
                                        }

                                        if (!task.isCompleted) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                OutlinedTextField(
                                                    value = newSubtaskText,
                                                    onValueChange = { newSubtaskText = it },
                                                    placeholder = { Text("Add subtask") },
                                                    singleLine = true,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                TextButton(
                                                    onClick = {
                                                        if (newSubtaskText.isNotBlank()) {
                                                            onAddSubtask(task.id, newSubtaskText)
                                                            newSubtaskText = ""
                                                        }
                                                    },
                                                ) { Text("Add") }
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Row {
                                                if (!task.isCompleted) {
                                                    IconButton(onClick = { onMoveTask(task.id, true) }) {
                                                        Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(18.dp))
                                                    }
                                                    IconButton(onClick = { onMoveTask(task.id, false) }) {
                                                        Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(18.dp))
                                                    }
                                                }
                                            }
                                            Row {
                                                TextButton(
                                                    onClick = {
                                                        editingTask = task
                                                        showTaskDialog = true
                                                    },
                                                ) { Text("Edit") }
                                                TextButton(onClick = { onDeleteTask(task.id) }) {
                                                    Text("Delete", color = MaterialTheme.colorScheme.error)
                                                }
                                            }
                                        }
                                    }
                                }

                                CadenceHairlineDivider()
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTaskDialog) {
        val current = editingTask
        var title by remember(current) { mutableStateOf(current?.title.orEmpty()) }
        var subjectName by remember(current) {
            mutableStateOf(current?.subjectName ?: subjects.firstOrNull()?.name ?: "General")
        }
        var subjectColor by remember(current) {
            mutableLongStateOf(current?.subjectColorHex ?: subjects.firstOrNull()?.colorHex ?: 0xFF234B3AL)
        }
        var dueOffset by remember(current) {
            mutableIntStateOf(
                when {
                    current == null -> 0
                    current.dueDayKey <= today -> 0
                    current.dueDayKey == CadenceRepository.offsetDayKey(1) -> 1
                    else -> 3
                },
            )
        }
        var priority by remember(current) {
            mutableStateOf(TaskPriority.entries.firstOrNull { it.name == current?.priority } ?: TaskPriority.MEDIUM)
        }
        var recurrence by remember(current) {
            mutableStateOf(TaskRecurrence.entries.firstOrNull { it.name == current?.recurrence } ?: TaskRecurrence.NONE)
        }
        var estimatedMins by remember(current) { mutableStateOf((current?.estimatedMinutes ?: 30).toString()) }
        var notes by remember(current) { mutableStateOf(current?.notes.orEmpty()) }

        AlertDialog(
            onDismissRequest = { showTaskDialog = false },
            title = { Text(if (current == null) "New Study Task" else "Edit Study Task") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Task title") },
                        placeholder = { Text("e.g. Solve 10 BST practice problems") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("task_title_input"),
                    )
                    if (subjects.isNotEmpty()) {
                        Text("Subject", style = MaterialTheme.typography.labelMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            subjects.forEach { subj ->
                                FilterChip(
                                    selected = subjectName == subj.name,
                                    onClick = {
                                        subjectName = subj.name
                                        subjectColor = subj.colorHex
                                    },
                                    label = { Text(subj.name) },
                                )
                            }
                        }
                    }
                    Text("Due", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0 to "Today", 1 to "Tomorrow", 3 to "In 3 days", 7 to "Next week").forEach { (off, lbl) ->
                            FilterChip(
                                selected = dueOffset == off,
                                onClick = { dueOffset = off },
                                label = { Text(lbl) },
                            )
                        }
                    }
                    Text("Priority", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TaskPriority.entries.forEach { p ->
                            FilterChip(
                                selected = priority == p,
                                onClick = { priority = p },
                                label = { Text(p.label) },
                            )
                        }
                    }
                    Text("Repeat", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TaskRecurrence.entries.forEach { r ->
                            FilterChip(
                                selected = recurrence == r,
                                onClick = { recurrence = r },
                                label = { Text(r.label) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = estimatedMins,
                        onValueChange = { if (it.all(Char::isDigit) && it.length <= 3) estimatedMins = it },
                        label = { Text("Estimated minutes") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes (optional)") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpsertTask(
                            current?.id,
                            title,
                            subjectName,
                            subjectColor,
                            CadenceRepository.offsetDayKey(dueOffset),
                            priority,
                            recurrence,
                            (estimatedMins.toIntOrNull() ?: 30).coerceIn(5, 360),
                            notes,
                        )
                        showTaskDialog = false
                    },
                    modifier = Modifier.testTag("task_save_button"),
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showTaskDialog = false }) { Text("Cancel") }
            },
        )
    }
}
