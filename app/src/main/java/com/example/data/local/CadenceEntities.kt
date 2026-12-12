package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
enum class PrepGoalType(val label: String) {
    SCHOOL_EXAMS("School examinations"),
    COLLEGE_EXAMS("College examinations"),
    COMPETITIVE_EXAMS("Competitive examinations"),
    ENTRANCE_TESTS("Entrance tests"),
    CERTIFICATIONS("Professional certifications"),
    PERSONAL_LEARNING("Personal learning"),
}

@Serializable
enum class TimerMode(val label: String) {
    COUNTDOWN("Countdown"),
    COUNT_UP("Count-up"),
    STOPWATCH("Stopwatch"),
}

@Serializable
enum class PlannerPresetMode(val label: String, val studyMins: Int, val shortBreakMins: Int, val longBreakMins: Int) {
    POMODORO("Pomodoro", 25, 5, 15),
    DEEP_WORK("Deep Work", 50, 10, 20),
    LONG_FLOW("Extended Flow", 90, 15, 30),
    FLEXIBLE("Flexible", 45, 10, 15),
}

@Serializable
enum class TimerVisualizerStyle(val label: String) {
    HOURGLASS("Hourglass"),
    MINIMAL_DIGITAL("Minimal Digital"),
    CIRCULAR_RING("Progress Ring"),
    FLIP_CLOCK("Flip Clock"),
    AMBIENT("Minimal Ambient"),
}

@Serializable
enum class AmbientSoundType(val label: String) {
    OFF("Silent"),
    RAIN("Soft Rain"),
    BROWN_NOISE("Brown Noise"),
    WARM_HUM("Study Room Hum"),
}

@Serializable
enum class ObjectiveOutcome(val label: String) {
    COMPLETED("Completed"),
    PARTIAL("Partially completed"),
    INCOMPLETE("Incomplete"),
}

@Serializable
enum class TaskPriority(val label: String, val weight: Int) {
    LOW("Low", 1),
    MEDIUM("Medium", 2),
    HIGH("High", 3),
}

@Serializable
enum class TaskRecurrence(val label: String) {
    NONE("Once"),
    DAILY("Daily"),
    WEEKDAYS("Weekdays"),
    WEEKLY("Weekly"),
}

@Serializable
enum class AnalyticsPeriod(val label: String, val days: Int) {
    DAY("Day", 1),
    WEEK("Week", 7),
    MONTH("Month", 30),
}

@Serializable
enum class LeaderboardMetric(val label: String) {
    CONSISTENCY("Consistency"),
    STUDY_TIME("Study Time"),
    TARGET_RATE("Target %"),
    SESSIONS("Sessions"),
}

@Serializable
@Entity(tableName = "subjects")
data class SubjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val colorHex: Long,
    val createdAtEpochMs: Long,
)

@Serializable
@Entity(
    tableName = "study_sessions",
    indices = [Index("dayKey"), Index("subjectName")],
)
data class StudySessionEntity(
    @PrimaryKey val id: String,
    val sessionName: String,
    val subjectName: String,
    val subjectColorHex: Long,
    val topic: String = "",
    val objective: String = "",
    val plannedDurationMinutes: Int,
    val actualDurationMinutes: Int,
    val breakDurationMinutes: Int = 0,
    val startedAtEpochMs: Long,
    val endedAtEpochMs: Long,
    val dayKey: String, // YYYY-MM-DD
    val mode: String = TimerMode.COUNTDOWN.name,
    val outcome: String = ObjectiveOutcome.COMPLETED.name,
    val notes: String = "",
    val linkedTaskId: String? = null,
    val isManualEntry: Boolean = false,
)

@Serializable
@Entity(
    tableName = "planned_blocks",
    indices = [Index("dayKey"), Index("sortOrder")],
)
data class PlannedBlockEntity(
    @PrimaryKey val id: String,
    val dayKey: String,
    val sortOrder: Int,
    val title: String,
    val subjectName: String,
    val subjectColorHex: Long,
    val topic: String = "",
    val objective: String = "",
    val durationMinutes: Int,
    val isBreak: Boolean = false,
    val scheduledStartMinutesOfDay: Int? = null, // e.g., 540 = 09:00
    val status: String = "PENDING", // PENDING, COMPLETED, SKIPPED
    val linkedTaskId: String? = null,
    val notes: String = "",
)

@Serializable
@Entity(
    tableName = "study_tasks",
    indices = [Index("dueDayKey"), Index("isCompleted")],
)
data class StudyTaskEntity(
    @PrimaryKey val id: String,
    val title: String,
    val subjectName: String,
    val subjectColorHex: Long,
    val dueDayKey: String, // YYYY-MM-DD
    val priority: String = TaskPriority.MEDIUM.name,
    val recurrence: String = TaskRecurrence.NONE.name,
    val estimatedMinutes: Int = 30,
    val isCompleted: Boolean = false,
    val completedAtEpochMs: Long? = null,
    val sortOrder: Int = 0,
    val notes: String = "",
    val createdAtEpochMs: Long = System.currentTimeMillis(),
)

@Serializable
@Entity(
    tableName = "subtasks",
    foreignKeys = [
        ForeignKey(
            entity = StudyTaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("taskId")],
)
data class SubtaskEntity(
    @PrimaryKey val id: String,
    val taskId: String,
    val title: String,
    val isCompleted: Boolean = false,
    val sortOrder: Int = 0,
)

@Serializable
@Entity(tableName = "blocked_app_rules")
data class BlockedAppRuleEntity(
    @PrimaryKey val packageName: String,
    val appLabel: String,
    val blockDuringSessions: Boolean = true,
    val dailyLimitMinutes: Int = 0, // 0 = no daily limit
    val isAllowlisted: Boolean = false,
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
)

@Serializable
@Entity(tableName = "blocking_schedules")
data class BlockingScheduleEntity(
    @PrimaryKey val id: String,
    val name: String,
    val startMinutesOfDay: Int, // e.g., 540 = 09:00
    val endMinutesOfDay: Int,   // e.g., 720 = 12:00
    val daysOfWeekCsv: String,  // "1,2,3,4,5" (Calendar.MONDAY=2 etc., we use ISO 1=Mon..7=Sun)
    val enabled: Boolean = true,
)

@Serializable
@Entity(
    tableName = "emergency_unlock_logs",
    indices = [Index("dayKey")],
)
data class EmergencyUnlockLogEntity(
    @PrimaryKey val id: String,
    val packageName: String,
    val appLabel: String,
    val dayKey: String,
    val unlockedAtEpochMs: Long,
    val expiresAtEpochMs: Long,
    val reason: String = "",
)

@Serializable
@Entity(tableName = "friends")
data class FriendEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val username: String,
    val friendCode: String,
    val status: String = "ACCEPTED", // ACCEPTED, PENDING_INCOMING, PENDING_OUTGOING, BLOCKED
    val shareLiveStatus: Boolean = true,
    val currentlyStudyingSubject: String = "",
    val activeRemainingMinutes: Int = 0,
    val todayStudyMinutes: Int = 0,
    val dailyTargetMinutes: Int = 240,
    val weeklyStudyMinutes: Int = 0,
    val monthlyStudyMinutes: Int = 0,
    val streakDays: Int = 0,
    val completedSessionsWeek: Int = 0,
    val consistencyScore: Int = 0,
    val lastUpdatedEpochMs: Long = System.currentTimeMillis(),
)

@Serializable
@Entity(tableName = "study_rooms")
data class StudyRoomEntity(
    @PrimaryKey val id: String,
    val name: String,
    val roomCode: String,
    val subjectFocus: String,
    val sessionMinutes: Int,
    val isActive: Boolean = false,
    val startedAtEpochMs: Long? = null,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
)

@Serializable
@Entity(
    tableName = "room_participants",
    foreignKeys = [
        ForeignKey(
            entity = StudyRoomEntity::class,
            parentColumns = ["id"],
            childColumns = ["roomId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("roomId")],
)
data class RoomParticipantEntity(
    @PrimaryKey val id: String,
    val roomId: String,
    val displayName: String,
    val username: String,
    val currentSubject: String,
    val focusedMinutes: Int = 0,
    val isFocusing: Boolean = false,
)

@Serializable
data class CadenceBackupPayload(
    val exportedAtEpochMs: Long,
    val appVersion: String = "1.0",
    val subjects: List<SubjectEntity>,
    val sessions: List<StudySessionEntity>,
    val plannedBlocks: List<PlannedBlockEntity>,
    val tasks: List<StudyTaskEntity>,
    val subtasks: List<SubtaskEntity>,
    val blockedApps: List<BlockedAppRuleEntity>,
    val schedules: List<BlockingScheduleEntity>,
    val unlockLogs: List<EmergencyUnlockLogEntity>,
    val friends: List<FriendEntity>,
    val rooms: List<StudyRoomEntity>,
    val roomParticipants: List<RoomParticipantEntity>,
)
