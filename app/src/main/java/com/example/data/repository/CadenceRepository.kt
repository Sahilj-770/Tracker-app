package com.example.data.repository

import android.util.Base64
import com.example.data.local.BlockedAppRuleEntity
import com.example.data.local.BlockingScheduleEntity
import com.example.data.local.CadenceBackupPayload
import com.example.data.local.CadenceDatabase
import com.example.data.local.EmergencyUnlockLogEntity
import com.example.data.local.FriendEntity
import com.example.data.local.PlannedBlockEntity
import com.example.data.local.RoomParticipantEntity
import com.example.data.local.StudyRoomEntity
import com.example.data.local.StudySessionEntity
import com.example.data.local.StudyTaskEntity
import com.example.data.local.SubjectEntity
import com.example.data.local.SubtaskEntity
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.UserProfilePrefs
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

data class StudyAnalyticsSummary(
    val todayMinutes: Int,
    val weekMinutes: Int,
    val monthMinutes: Int,
    val averageDailyMinutes: Int,
    val totalCompletedSessions: Int,
    val longestSessionMinutes: Int,
    val currentStreakDays: Int,
    val bestStreakDays: Int,
    val targetCompletionRatePercent: Int,
    val subjectMinutes: Map<String, Int>,
    val dailyMinutesHistory: List<Pair<String, Int>>, // label to minutes
    val heatmapDays: List<Pair<String, Int>>,         // last 84 days YYYY-MM-DD to minutes
)

data class DailySummaryReport(
    val dayKey: String,
    val targetMinutes: Int,
    val actualStudyMinutes: Int,
    val completionPercent: Int,
    val subjectsStudied: List<Pair<String, Int>>,
    val completedSessionsCount: Int,
    val completedTasksCount: Int,
    val totalScreenTimeMinutes: Int?,
    val topDistractingApps: List<AppUsageEntry>,
    val emergencyUnlocksUsed: Int,
    val deltaVsPreviousDayMinutes: Int,
    val suggestionsForTomorrow: List<String>,
)

class CadenceRepository(
    val database: CadenceDatabase,
    val prefs: UserPreferencesRepository,
    val screenTimeRepository: ScreenTimeRepository,
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val subjectsFlow: Flow<List<SubjectEntity>> = database.subjectDao().observeSubjects()
    val allSessionsFlow: Flow<List<StudySessionEntity>> = database.studySessionDao().observeAllSessions()
    val allTasksFlow: Flow<List<StudyTaskEntity>> = database.taskDao().observeAllTasks()
    val allSubtasksFlow: Flow<List<SubtaskEntity>> = database.taskDao().observeAllSubtasks()
    val blockedAppsFlow: Flow<List<BlockedAppRuleEntity>> = database.blockingDao().observeAppRules()
    val schedulesFlow: Flow<List<BlockingScheduleEntity>> = database.blockingDao().observeSchedules()
    val friendsFlow: Flow<List<FriendEntity>> = database.socialDao().observeFriends()
    val studyRoomsFlow: Flow<List<StudyRoomEntity>> = database.socialDao().observeRooms()
    val roomParticipantsFlow: Flow<List<RoomParticipantEntity>> = database.socialDao().observeRoomParticipants()

    fun observeTodayBlocks(dayKey: String = todayDayKey()): Flow<List<PlannedBlockEntity>> =
        database.plannedBlockDao().observeBlocksForDay(dayKey)

    fun observeTodayUnlocks(dayKey: String = todayDayKey()): Flow<List<EmergencyUnlockLogEntity>> =
        database.blockingDao().observeUnlockLogsForDay(dayKey)

    suspend fun upsertSubject(name: String, colorHex: Long) {
        val clean = name.trim()
        if (clean.isBlank()) return
        val existing = database.subjectDao().getSubjectsOnce().firstOrNull { it.name.equals(clean, ignoreCase = true) }
        database.subjectDao().upsert(
            SubjectEntity(
                id = existing?.id ?: UUID.randomUUID().toString(),
                name = clean,
                colorHex = colorHex,
                createdAtEpochMs = existing?.createdAtEpochMs ?: System.currentTimeMillis(),
            ),
        )
    }

    suspend fun deleteSubject(id: String) = database.subjectDao().deleteById(id)

    suspend fun saveSession(session: StudySessionEntity) = database.studySessionDao().upsert(session)

    suspend fun deleteSession(id: String) = database.studySessionDao().deleteById(id)

    suspend fun replaceDayBlocks(dayKey: String, blocks: List<PlannedBlockEntity>) =
        database.plannedBlockDao().replaceDayBlocks(dayKey, blocks)

    suspend fun upsertPlannedBlock(block: PlannedBlockEntity) = database.plannedBlockDao().upsert(block)

    suspend fun deletePlannedBlock(id: String) = database.plannedBlockDao().deleteById(id)

    suspend fun upsertTask(task: StudyTaskEntity) = database.taskDao().upsertTask(task)

    suspend fun deleteTask(id: String) = database.taskDao().deleteTaskById(id)

    suspend fun upsertSubtask(subtask: SubtaskEntity) = database.taskDao().upsertSubtask(subtask)

    suspend fun deleteSubtask(id: String) = database.taskDao().deleteSubtaskById(id)

    suspend fun upsertBlockedAppRule(rule: BlockedAppRuleEntity) = database.blockingDao().upsertAppRule(rule)

    suspend fun deleteBlockedAppRule(packageName: String) = database.blockingDao().deleteAppRule(packageName)

    suspend fun upsertSchedule(schedule: BlockingScheduleEntity) = database.blockingDao().upsertSchedule(schedule)

    suspend fun deleteSchedule(id: String) = database.blockingDao().deleteSchedule(id)

    suspend fun recordEmergencyUnlock(
        packageName: String,
        appLabel: String,
        durationMinutes: Int,
        reason: String,
    ) {
        val now = System.currentTimeMillis()
        database.blockingDao().insertUnlockLog(
            EmergencyUnlockLogEntity(
                id = UUID.randomUUID().toString(),
                packageName = packageName,
                appLabel = appLabel,
                dayKey = todayDayKey(),
                unlockedAtEpochMs = now,
                expiresAtEpochMs = now + durationMinutes * 60_000L,
                reason = reason.trim(),
            ),
        )
    }

    suspend fun upsertFriend(friend: FriendEntity) = database.socialDao().upsertFriend(friend)

    suspend fun deleteFriend(id: String) = database.socialDao().deleteFriend(id)

    suspend fun upsertStudyRoom(room: StudyRoomEntity) = database.socialDao().upsertRoom(room)

    suspend fun deleteStudyRoom(id: String) = database.socialDao().deleteRoom(id)

    suspend fun upsertRoomParticipant(participant: RoomParticipantEntity) =
        database.socialDao().upsertParticipant(participant)

    fun computeAnalytics(
        sessions: List<StudySessionEntity>,
        dailyTargetMinutes: Int,
        periodDays: Int = 7,
    ): StudyAnalyticsSummary {
        val today = todayDayKey()
        val byDay = sessions.groupBy { it.dayKey }.mapValues { (_, list) -> list.sumOf { it.actualDurationMinutes } }

        val todayMinutes = byDay[today] ?: 0
        val last7Keys = recentDayKeys(7)
        val last30Keys = recentDayKeys(30)
        val weekMinutes = last7Keys.sumOf { byDay[it] ?: 0 }
        val monthMinutes = last30Keys.sumOf { byDay[it] ?: 0 }

        val activeDays = byDay.values.count { it > 0 }.coerceAtLeast(1)
        val averageDaily = (sessions.sumOf { it.actualDurationMinutes } / activeDays)
        val longestSession = sessions.maxOfOrNull { it.actualDurationMinutes } ?: 0

        val currentStreak = computeCurrentStreak(byDay)
        val bestStreak = computeBestStreak(byDay)

        val daysMeetingTarget = last30Keys.count { (byDay[it] ?: 0) >= dailyTargetMinutes }
        val activeDaysInMonth = last30Keys.count { (byDay[it] ?: 0) > 0 }.coerceAtLeast(1)
        val completionRate = ((daysMeetingTarget * 100f) / activeDaysInMonth).toInt().coerceIn(0, 100)

        val periodKeys = recentDayKeys(periodDays)
        val periodSessions = sessions.filter { it.dayKey in periodKeys }
        val subjectMinutes = periodSessions
            .groupBy { it.subjectName }
            .mapValues { (_, list) -> list.sumOf { it.actualDurationMinutes } }
            .entries
            .sortedByDescending { it.value }
            .associate { it.key to it.value }

        val dailyHistory = periodKeys.map { key ->
            val shortLabel = key.takeLast(5) // MM-DD
            shortLabel to (byDay[key] ?: 0)
        }

        val heatmap = recentDayKeys(84).map { key -> key to (byDay[key] ?: 0) }

        return StudyAnalyticsSummary(
            todayMinutes = todayMinutes,
            weekMinutes = weekMinutes,
            monthMinutes = monthMinutes,
            averageDailyMinutes = averageDaily,
            totalCompletedSessions = sessions.size,
            longestSessionMinutes = longestSession,
            currentStreakDays = currentStreak,
            bestStreakDays = bestStreak,
            targetCompletionRatePercent = completionRate,
            subjectMinutes = subjectMinutes,
            dailyMinutesHistory = dailyHistory,
            heatmapDays = heatmap,
        )
    }

    fun buildDailySummary(
        dayKey: String,
        profile: UserProfilePrefs,
        sessions: List<StudySessionEntity>,
        tasks: List<StudyTaskEntity>,
        unlockLogs: List<EmergencyUnlockLogEntity>,
        screenTimeSnapshot: ScreenTimeSnapshot?,
    ): DailySummaryReport {
        val todaySessions = sessions.filter { it.dayKey == dayKey }
        val actualStudyMinutes = todaySessions.sumOf { it.actualDurationMinutes }
        val target = profile.dailyStudyTargetMinutes.coerceAtLeast(15)
        val pct = ((actualStudyMinutes * 100f) / target).toInt().coerceIn(0, 200)

        val prevDayKey = offsetDayKey(-1)
        val prevDayMinutes = sessions.filter { it.dayKey == prevDayKey }.sumOf { it.actualDurationMinutes }
        val delta = actualStudyMinutes - prevDayMinutes

        val subjectsStudied = todaySessions
            .groupBy { it.subjectName }
            .mapValues { (_, list) -> list.sumOf { it.actualDurationMinutes } }
            .entries
            .sortedByDescending { it.value }
            .map { it.key to it.value }

        val completedTasksToday = tasks.count {
            it.isCompleted && (it.dueDayKey == dayKey ||
                (it.completedAtEpochMs != null && epochToDayKey(it.completedAtEpochMs) == dayKey))
        }

        val unlocksUsed = unlockLogs.count { it.dayKey == dayKey }
        val totalScreen = screenTimeSnapshot?.takeIf { it.hasUsagePermission }?.totalScreenTimeMinutes
        val topDistractions = screenTimeSnapshot?.takeIf { it.hasUsagePermission }?.appUsages?.take(3).orEmpty()

        val suggestions = buildList {
            if (actualStudyMinutes == 0) {
                add("Start tomorrow with a single ${profile.preferredStudyDurationMinutes}-minute warm-up block to build momentum.")
            } else if (pct >= 100) {
                add("You met your daily study target. Keep the same block rhythm tomorrow and protect your breaks.")
            } else {
                val remaining = (target - actualStudyMinutes).coerceAtLeast(0)
                add("You finished $pct% of your target. Shifting one ${minOf(remaining, profile.preferredStudyDurationMinutes)}-minute block earlier can close the gap.")
            }
            if (unlocksUsed > 0) {
                add("You used $unlocksUsed emergency unlock${if (unlocksUsed > 1) "s" else ""} today. Consider scheduling a dedicated 15-minute check-in break between study blocks.")
            }
            if (totalScreen != null && totalScreen > profile.desiredScreenTimeLimitMinutes) {
                add("Recreational screen time ran ${totalScreen - profile.desiredScreenTimeLimitMinutes}m over your limit. Try enabling a morning blocking schedule.")
            }
            if (completedTasksToday == 0 && tasks.any { !it.isCompleted }) {
                add("Attach one pending task to your first focus session tomorrow so each block has a clear outcome.")
            }
        }

        return DailySummaryReport(
            dayKey = dayKey,
            targetMinutes = target,
            actualStudyMinutes = actualStudyMinutes,
            completionPercent = pct,
            subjectsStudied = subjectsStudied,
            completedSessionsCount = todaySessions.size,
            completedTasksCount = completedTasksToday,
            totalScreenTimeMinutes = totalScreen,
            topDistractingApps = topDistractions,
            emergencyUnlocksUsed = unlocksUsed,
            deltaVsPreviousDayMinutes = delta,
            suggestionsForTomorrow = suggestions,
        )
    }

    suspend fun exportAllDataJson(): String {
        val payload = CadenceBackupPayload(
            exportedAtEpochMs = System.currentTimeMillis(),
            subjects = database.subjectDao().getSubjectsOnce(),
            sessions = database.studySessionDao().getAllSessionsOnce(),
            plannedBlocks = database.plannedBlockDao().getAllBlocksOnce(),
            tasks = database.taskDao().getAllTasksOnce(),
            subtasks = database.taskDao().getAllSubtasksOnce(),
            blockedApps = database.blockingDao().getAppRulesOnce(),
            schedules = database.blockingDao().getSchedulesOnce(),
            unlockLogs = database.blockingDao().getAllUnlockLogsOnce(),
            friends = database.socialDao().getFriendsOnce(),
            rooms = database.socialDao().getRoomsOnce(),
            roomParticipants = database.socialDao().getRoomParticipantsOnce(),
        )
        return json.encodeToString(payload)
    }

    suspend fun importAllDataJson(rawJson: String): Result<Int> {
        return try {
            val payload = json.decodeFromString<CadenceBackupPayload>(rawJson)
            database.subjectDao().upsertAll(payload.subjects)
            database.studySessionDao().upsertAll(payload.sessions)
            database.plannedBlockDao().upsertAll(payload.plannedBlocks)
            database.taskDao().upsertTasks(payload.tasks)
            database.taskDao().upsertSubtasks(payload.subtasks)
            database.blockingDao().upsertAppRules(payload.blockedApps)
            database.blockingDao().upsertSchedules(payload.schedules)
            database.blockingDao().insertUnlockLogs(payload.unlockLogs)
            database.socialDao().upsertFriends(payload.friends)
            database.socialDao().upsertRooms(payload.rooms)
            database.socialDao().upsertParticipants(payload.roomParticipants)
            Result.success(payload.sessions.size + payload.tasks.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun clearAllLocalData() {
        database.subjectDao().clearAll()
        database.studySessionDao().clearAll()
        database.plannedBlockDao().clearAll()
        database.taskDao().clearAllTasks()
        database.blockingDao().clearRules()
        database.blockingDao().clearSchedules()
        database.blockingDao().clearUnlockLogs()
        database.socialDao().clearFriends()
        database.socialDao().clearRooms()
        prefs.clearAllPreferences()
    }

    fun buildShareableInviteLink(
        profile: UserProfilePrefs,
        todayMinutes: Int,
        streakDays: Int,
        currentSubject: String,
    ): String {
        val raw = "${profile.displayName}|${profile.username}|${profile.friendCode}|$todayMinutes|${profile.dailyStudyTargetMinutes}|$streakDays|$currentSubject"
        val encoded = Base64.encodeToString(raw.toByteArray(Charsets.UTF_8), Base64.URL_SAFE or Base64.NO_WRAP)
        return "cadence://invite/friend?data=$encoded"
    }

    fun parseFriendInvite(input: String): FriendEntity? {
        val trimmed = input.trim()
        if (trimmed.isBlank()) return null

        if (trimmed.contains("data=")) {
            return try {
                val encoded = trimmed.substringAfter("data=").substringBefore("&")
                val decoded = String(Base64.decode(encoded, Base64.URL_SAFE or Base64.NO_WRAP), Charsets.UTF_8)
                val parts = decoded.split("|")
                if (parts.size >= 3) {
                    FriendEntity(
                        id = UUID.randomUUID().toString(),
                        displayName = parts[0].ifBlank { "Study Partner" },
                        username = parts[1].ifBlank { "partner" },
                        friendCode = parts[2].ifBlank { "CAD-0000" },
                        status = "ACCEPTED",
                        todayStudyMinutes = parts.getOrNull(3)?.toIntOrNull() ?: 0,
                        dailyTargetMinutes = parts.getOrNull(4)?.toIntOrNull() ?: 240,
                        streakDays = parts.getOrNull(5)?.toIntOrNull() ?: 0,
                        currentlyStudyingSubject = parts.getOrNull(6).orEmpty(),
                        weeklyStudyMinutes = (parts.getOrNull(3)?.toIntOrNull() ?: 0) * 4,
                        consistencyScore = ((parts.getOrNull(5)?.toIntOrNull() ?: 1) * 12).coerceIn(10, 100),
                    )
                } else null
            } catch (_: Exception) {
                null
            }
        }

        // Plain friend code or username (e.g. "CAD-7392" or "@alex")
        val cleanHandle = trimmed.removePrefix("@").trim()
        val isCode = cleanHandle.uppercase().startsWith("CAD-")
        return FriendEntity(
            id = UUID.randomUUID().toString(),
            displayName = if (isCode) "Partner ${cleanHandle.uppercase()}" else cleanHandle.replaceFirstChar { it.uppercase() },
            username = cleanHandle.lowercase().replace(Regex("[^a-z0-9._]"), ""),
            friendCode = if (isCode) cleanHandle.uppercase() else "CAD-${cleanHandle.hashCode().and(0xFFFF).toString(16).uppercase().padStart(4, '0')}",
            status = "PENDING_OUTGOING",
            todayStudyMinutes = 0,
            dailyTargetMinutes = 240,
            streakDays = 0,
            consistencyScore = 0,
        )
    }

    private fun computeCurrentStreak(byDay: Map<String, Int>): Int {
        var streak = 0
        var offset = 0
        // If today has 0 minutes so far, allow streak to continue from yesterday
        if ((byDay[offsetDayKey(0)] ?: 0) == 0) {
            offset = -1
        }
        while (true) {
            val key = offsetDayKey(offset)
            if ((byDay[key] ?: 0) > 0) {
                streak++
                offset--
            } else {
                break
            }
        }
        return streak
    }

    private fun computeBestStreak(byDay: Map<String, Int>): Int {
        val activeKeys = byDay.filterValues { it > 0 }.keys.sorted()
        if (activeKeys.isEmpty()) return 0
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        var best = 1
        var current = 1
        for (i in 1 until activeKeys.size) {
            val prev = sdf.parse(activeKeys[i - 1])?.time ?: continue
            val curr = sdf.parse(activeKeys[i])?.time ?: continue
            val diffDays = ((curr - prev) / 86_400_000L).toInt()
            if (diffDays == 1) {
                current++
                if (current > best) best = current
            } else if (diffDays > 1) {
                current = 1
            }
        }
        return best
    }

    companion object {
        private val DAY_FORMAT = ThreadLocal.withInitial { SimpleDateFormat("yyyy-MM-dd", Locale.US) }

        fun todayDayKey(): String = DAY_FORMAT.get()!!.format(Date())

        fun offsetDayKey(offsetDays: Int): String {
            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, offsetDays) }
            return DAY_FORMAT.get()!!.format(cal.time)
        }

        fun epochToDayKey(epochMs: Long): String = DAY_FORMAT.get()!!.format(Date(epochMs))

        fun recentDayKeys(days: Int): List<String> =
            ((days - 1) downTo 0).map { offsetDayKey(-it) }
    }
}
