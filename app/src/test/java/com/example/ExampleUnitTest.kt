package com.example

import com.example.data.local.PersistedTimerState
import com.example.data.local.SubjectEntity
import com.example.data.local.TimerMode
import com.example.data.repository.StudyPlannerEngine
import com.example.ui.components.formatMillisAsClock
import com.example.ui.components.formatMinutesLong
import com.example.ui.components.formatMinutesReadable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    private val sampleSubjects = listOf(
        SubjectEntity("s1", "Data Structures", 0xFF234B3AL, 1L),
        SubjectEntity("s2", "Operating Systems", 0xFFC45C3AL, 2L),
    )

    @Test
    fun generateDailyPlan_splitsTargetIntoStudyAndDistinctBreaks() {
        val blocks = StudyPlannerEngine.generateDailyPlan(
            dayKey = "2026-05-01",
            remainingStudyTargetMinutes = 180,
            studySessionMinutes = 45,
            shortBreakMinutes = 10,
            longBreakMinutes = 20,
            subjects = sampleSubjects,
            startMinuteOfDay = 9 * 60,
        )

        val studyBlocks = blocks.filter { !it.isBreak }
        val breakBlocks = blocks.filter { it.isBreak }

        assertEquals(4, studyBlocks.size)
        assertEquals(180, studyBlocks.sumOf { it.durationMinutes })
        assertEquals(3, breakBlocks.size)
        // After 3rd study block, long break should be 20 minutes
        assertEquals(20, breakBlocks[2].durationMinutes)
        assertEquals("Long Restorative Break", breakBlocks[2].title)
        assertEquals(9 * 60, blocks.first().scheduledStartMinutesOfDay)
    }

    @Test
    fun recalculateRemainingSchedule_compensatesForSkippedBlock() {
        val initial = StudyPlannerEngine.generateDailyPlan(
            dayKey = "2026-05-01",
            remainingStudyTargetMinutes = 120,
            studySessionMinutes = 40,
            shortBreakMinutes = 5,
            subjects = sampleSubjects,
        )
        val firstStudyIndex = initial.indexOfFirst { !it.isBreak }
        val updated = initial.mapIndexed { idx, block ->
            if (idx == firstStudyIndex) block.copy(status = "SKIPPED") else block
        }

        val recalculated = StudyPlannerEngine.recalculateRemainingSchedule(
            dayKey = "2026-05-01",
            existingBlocks = updated,
            completedStudyMinutesToday = 0,
            dailyStudyTargetMinutes = 120,
            preferredStudyMinutes = 40,
            preferredBreakMinutes = 5,
            subjects = sampleSubjects,
        )

        val pendingStudyMinutes = recalculated
            .filter { it.status == "PENDING" && !it.isBreak }
            .sumOf { it.durationMinutes }
        assertEquals(120, pendingStudyMinutes)
    }

    @Test
    fun reorderBlocks_swapsItemsAndUpdatesTimestamps() {
        val blocks = StudyPlannerEngine.generateDailyPlan(
            dayKey = "2026-05-01",
            remainingStudyTargetMinutes = 90,
            studySessionMinutes = 45,
            shortBreakMinutes = 10,
            subjects = sampleSubjects,
            startMinuteOfDay = 8 * 60,
        )
        val reordered = StudyPlannerEngine.reorderBlocks(blocks, fromIndex = 0, toIndex = 2)
        assertEquals(blocks[0].id, reordered[2].id)
        assertEquals(0, reordered[0].sortOrder)
        assertEquals(1, reordered[1].sortOrder)
        assertEquals(2, reordered[2].sortOrder)
        assertEquals(8 * 60, reordered[0].scheduledStartMinutesOfDay)
        assertTrue(reordered[1].scheduledStartMinutesOfDay!! > reordered[0].scheduledStartMinutesOfDay!!)
    }

    @Test
    fun persistedTimerState_computesAccurateElapsedRemainingAndProgress() {
        val start = 1_000_000L
        val runningState = PersistedTimerState(
            mode = TimerMode.COUNTDOWN,
            targetDurationMs = 30 * 60_000L,
            isRunning = true,
            isPaused = false,
            sessionStartedAtEpochMs = start,
            lastResumedAtEpochMs = start + 5 * 60_000L,
            accumulatedElapsedMs = 5 * 60_000L,
        )

        val now = start + 15 * 60_000L // +10m since resume + 5m accumulated = 15m elapsed
        assertEquals(15 * 60_000L, runningState.computeElapsedMs(now))
        assertEquals(15 * 60_000L, runningState.computeRemainingMs(now))
        assertEquals(0.5f, runningState.computeProgress(now), 0.001f)

        val pausedState = runningState.copy(
            isRunning = false,
            isPaused = true,
            accumulatedElapsedMs = 15 * 60_000L,
        )
        assertEquals(15 * 60_000L, pausedState.computeElapsedMs(now + 600_000L))
    }

    @Test
    fun durationFormatters_formatCleanly() {
        assertEquals("45m", formatMinutesReadable(45))
        assertEquals("2h", formatMinutesReadable(120))
        assertEquals("3h 45m", formatMinutesReadable(225))
        assertEquals("3 hr 45 min", formatMinutesLong(225))
        assertEquals("05:09", formatMillisAsClock((5 * 60 + 9) * 1000L))
        assertEquals("1:05:09", formatMillisAsClock((3600 + 5 * 60 + 9) * 1000L))
    }
}
