package com.example.data.repository

import com.example.data.local.PlannedBlockEntity
import com.example.data.local.SubjectEntity
import java.util.UUID

object StudyPlannerEngine {

    val studyDurationPresets = listOf(15, 25, 30, 45, 50, 60, 90, 120)
    val breakDurationPresets = listOf(2, 5, 10, 15, 30)

    /**
     * Automatically divides the remaining daily study target into structured study blocks
     * interleaved with short breaks and a long break after every 3 study blocks.
     */
    fun generateDailyPlan(
        dayKey: String,
        remainingStudyTargetMinutes: Int,
        studySessionMinutes: Int,
        shortBreakMinutes: Int,
        longBreakMinutes: Int = (shortBreakMinutes * 2).coerceAtMost(30),
        subjects: List<SubjectEntity>,
        startMinuteOfDay: Int = 9 * 60,
    ): List<PlannedBlockEntity> {
        val target = remainingStudyTargetMinutes.coerceAtLeast(15)
        val sessionLen = studySessionMinutes.coerceIn(10, 180)
        val shortBreak = shortBreakMinutes.coerceIn(2, 30)
        val longBreak = longBreakMinutes.coerceIn(shortBreak, 45)
        val availableSubjects = subjects.ifEmpty {
            listOf(SubjectEntity("default_subj", "Focused Study", 0xFF234B3AL, System.currentTimeMillis()))
        }

        val result = mutableListOf<PlannedBlockEntity>()
        var remaining = target
        var cursorMinute = startMinuteOfDay
        var studyIndex = 0
        var sortOrder = 0

        while (remaining > 0) {
            val blockDuration = if (remaining < sessionLen && remaining < 15 && result.isNotEmpty()) {
                // Merge tiny leftover into previous study block
                val lastStudyIdx = result.indexOfLast { !it.isBreak }
                if (lastStudyIdx >= 0) {
                    val prev = result[lastStudyIdx]
                    result[lastStudyIdx] = prev.copy(durationMinutes = prev.durationMinutes + remaining)
                }
                break
            } else {
                minOf(sessionLen, remaining)
            }

            val subject = availableSubjects[studyIndex % availableSubjects.size]
            result += PlannedBlockEntity(
                id = UUID.randomUUID().toString(),
                dayKey = dayKey,
                sortOrder = sortOrder++,
                title = "${subject.name} Block ${studyIndex + 1}",
                subjectName = subject.name,
                subjectColorHex = subject.colorHex,
                topic = "",
                objective = "Focused study block for ${subject.name}",
                durationMinutes = blockDuration,
                isBreak = false,
                scheduledStartMinutesOfDay = cursorMinute % (24 * 60),
                status = "PENDING",
            )
            cursorMinute += blockDuration
            remaining -= blockDuration
            studyIndex++

            if (remaining > 0) {
                val isLongBreak = studyIndex % 3 == 0
                val breakDur = if (isLongBreak) longBreak else shortBreak
                result += PlannedBlockEntity(
                    id = UUID.randomUUID().toString(),
                    dayKey = dayKey,
                    sortOrder = sortOrder++,
                    title = if (isLongBreak) "Long Restorative Break" else "Short Break",
                    subjectName = "Break",
                    subjectColorHex = 0xFF475B6BL,
                    durationMinutes = breakDur,
                    isBreak = true,
                    scheduledStartMinutesOfDay = cursorMinute % (24 * 60),
                    status = "PENDING",
                )
                cursorMinute += breakDur
            }
        }
        return result
    }

    /**
     * Recalculates remaining pending blocks when a session is skipped, shortened, or extended
     * so total planned + completed study time stays aligned with the daily target.
     */
    fun recalculateRemainingSchedule(
        dayKey: String,
        existingBlocks: List<PlannedBlockEntity>,
        completedStudyMinutesToday: Int,
        dailyStudyTargetMinutes: Int,
        preferredStudyMinutes: Int,
        preferredBreakMinutes: Int,
        subjects: List<SubjectEntity>,
    ): List<PlannedBlockEntity> {
        val finishedOrSkipped = existingBlocks.filter { it.status != "PENDING" }
        val pending = existingBlocks.filter { it.status == "PENDING" }.toMutableList()

        val remainingNeeded = (dailyStudyTargetMinutes - completedStudyMinutesToday).coerceAtLeast(0)
        val currentlyPlannedPendingStudy = pending.filter { !it.isBreak }.sumOf { it.durationMinutes }

        if (remainingNeeded > currentlyPlannedPendingStudy + 10) {
            val deficit = remainingNeeded - currentlyPlannedPendingStudy
            val lastStart = existingBlocks.lastOrNull()?.let {
                (it.scheduledStartMinutesOfDay ?: 540) + it.durationMinutes
            } ?: 540
            val extra = generateDailyPlan(
                dayKey = dayKey,
                remainingStudyTargetMinutes = deficit,
                studySessionMinutes = preferredStudyMinutes,
                shortBreakMinutes = preferredBreakMinutes,
                subjects = subjects,
                startMinuteOfDay = lastStart,
            )
            pending.addAll(extra)
        } else if (remainingNeeded == 0) {
            // Keep existing pending blocks intact if user manually added extra, just normalize schedule times
        }

        // Re-sequence sort orders and scheduled timestamps seamlessly
        val combined = (finishedOrSkipped + pending)
        var cursor = combined.firstOrNull()?.scheduledStartMinutesOfDay ?: (9 * 60)
        return combined.mapIndexed { index, block ->
            val updated = block.copy(
                sortOrder = index,
                scheduledStartMinutesOfDay = cursor % (24 * 60),
            )
            if (block.status != "SKIPPED") {
                cursor += block.durationMinutes
            }
            updated
        }
    }

    fun reorderBlocks(blocks: List<PlannedBlockEntity>, fromIndex: Int, toIndex: Int): List<PlannedBlockEntity> {
        if (fromIndex !in blocks.indices || toIndex !in blocks.indices || fromIndex == toIndex) return blocks
        val mutable = blocks.toMutableList()
        val item = mutable.removeAt(fromIndex)
        mutable.add(toIndex, item)
        var cursor = blocks.firstOrNull()?.scheduledStartMinutesOfDay ?: (9 * 60)
        return mutable.mapIndexed { idx, block ->
            val updated = block.copy(sortOrder = idx, scheduledStartMinutesOfDay = cursor % (24 * 60))
            cursor += block.durationMinutes
            updated
        }
    }

    fun formatMinutesOfDay(minutesOfDay: Int?): String {
        if (minutesOfDay == null) return "Flexible"
        val normalized = ((minutesOfDay % 1440) + 1440) % 1440
        val h24 = normalized / 60
        val m = normalized % 60
        val amPm = if (h24 < 12) "AM" else "PM"
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        return String.format("%d:%02d %s", h12, m, amPm)
    }
}
