package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SubjectDao {
    @Query("SELECT * FROM subjects ORDER BY name ASC")
    fun observeSubjects(): Flow<List<SubjectEntity>>

    @Query("SELECT * FROM subjects ORDER BY name ASC")
    suspend fun getSubjectsOnce(): List<SubjectEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(subject: SubjectEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(subjects: List<SubjectEntity>)

    @Query("DELETE FROM subjects WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM subjects")
    suspend fun clearAll()
}

@Dao
interface StudySessionDao {
    @Query("SELECT * FROM study_sessions ORDER BY startedAtEpochMs DESC")
    fun observeAllSessions(): Flow<List<StudySessionEntity>>

    @Query("SELECT * FROM study_sessions WHERE dayKey = :dayKey ORDER BY startedAtEpochMs DESC")
    fun observeSessionsForDay(dayKey: String): Flow<List<StudySessionEntity>>

    @Query("SELECT * FROM study_sessions WHERE dayKey = :dayKey ORDER BY startedAtEpochMs DESC")
    suspend fun getSessionsForDayOnce(dayKey: String): List<StudySessionEntity>

    @Query("SELECT * FROM study_sessions ORDER BY startedAtEpochMs DESC")
    suspend fun getAllSessionsOnce(): List<StudySessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(session: StudySessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(sessions: List<StudySessionEntity>)

    @Query("DELETE FROM study_sessions WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM study_sessions")
    suspend fun clearAll()
}

@Dao
interface PlannedBlockDao {
    @Query("SELECT * FROM planned_blocks WHERE dayKey = :dayKey ORDER BY sortOrder ASC")
    fun observeBlocksForDay(dayKey: String): Flow<List<PlannedBlockEntity>>

    @Query("SELECT * FROM planned_blocks WHERE dayKey = :dayKey ORDER BY sortOrder ASC")
    suspend fun getBlocksForDayOnce(dayKey: String): List<PlannedBlockEntity>

    @Query("SELECT * FROM planned_blocks ORDER BY dayKey DESC, sortOrder ASC")
    suspend fun getAllBlocksOnce(): List<PlannedBlockEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(block: PlannedBlockEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(blocks: List<PlannedBlockEntity>)

    @Query("DELETE FROM planned_blocks WHERE dayKey = :dayKey")
    suspend fun deleteBlocksForDay(dayKey: String)

    @Query("DELETE FROM planned_blocks WHERE id = :id")
    suspend fun deleteById(id: String)

    @Transaction
    suspend fun replaceDayBlocks(dayKey: String, blocks: List<PlannedBlockEntity>) {
        deleteBlocksForDay(dayKey)
        upsertAll(blocks)
    }

    @Query("DELETE FROM planned_blocks")
    suspend fun clearAll()
}

@Dao
interface TaskDao {
    @Query("SELECT * FROM study_tasks ORDER BY isCompleted ASC, sortOrder ASC, dueDayKey ASC")
    fun observeAllTasks(): Flow<List<StudyTaskEntity>>

    @Query("SELECT * FROM study_tasks ORDER BY isCompleted ASC, sortOrder ASC")
    suspend fun getAllTasksOnce(): List<StudyTaskEntity>

    @Query("SELECT * FROM subtasks ORDER BY sortOrder ASC")
    fun observeAllSubtasks(): Flow<List<SubtaskEntity>>

    @Query("SELECT * FROM subtasks ORDER BY sortOrder ASC")
    suspend fun getAllSubtasksOnce(): List<SubtaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTask(task: StudyTaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTasks(tasks: List<StudyTaskEntity>)

    @Update
    suspend fun updateTask(task: StudyTaskEntity)

    @Query("DELETE FROM study_tasks WHERE id = :id")
    suspend fun deleteTaskById(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSubtask(subtask: SubtaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSubtasks(subtasks: List<SubtaskEntity>)

    @Query("DELETE FROM subtasks WHERE id = :id")
    suspend fun deleteSubtaskById(id: String)

    @Query("DELETE FROM study_tasks")
    suspend fun clearAllTasks()
}

@Dao
interface BlockingDao {
    @Query("SELECT * FROM blocked_app_rules ORDER BY appLabel ASC")
    fun observeAppRules(): Flow<List<BlockedAppRuleEntity>>

    @Query("SELECT * FROM blocked_app_rules ORDER BY appLabel ASC")
    suspend fun getAppRulesOnce(): List<BlockedAppRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppRule(rule: BlockedAppRuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppRules(rules: List<BlockedAppRuleEntity>)

    @Query("DELETE FROM blocked_app_rules WHERE packageName = :packageName")
    suspend fun deleteAppRule(packageName: String)

    @Query("SELECT * FROM blocking_schedules ORDER BY startMinutesOfDay ASC")
    fun observeSchedules(): Flow<List<BlockingScheduleEntity>>

    @Query("SELECT * FROM blocking_schedules ORDER BY startMinutesOfDay ASC")
    suspend fun getSchedulesOnce(): List<BlockingScheduleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSchedule(schedule: BlockingScheduleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSchedules(schedules: List<BlockingScheduleEntity>)

    @Query("DELETE FROM blocking_schedules WHERE id = :id")
    suspend fun deleteSchedule(id: String)

    @Query("SELECT * FROM emergency_unlock_logs WHERE dayKey = :dayKey ORDER BY unlockedAtEpochMs DESC")
    fun observeUnlockLogsForDay(dayKey: String): Flow<List<EmergencyUnlockLogEntity>>

    @Query("SELECT * FROM emergency_unlock_logs WHERE dayKey = :dayKey ORDER BY unlockedAtEpochMs DESC")
    suspend fun getUnlockLogsForDayOnce(dayKey: String): List<EmergencyUnlockLogEntity>

    @Query("SELECT * FROM emergency_unlock_logs ORDER BY unlockedAtEpochMs DESC")
    suspend fun getAllUnlockLogsOnce(): List<EmergencyUnlockLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUnlockLog(log: EmergencyUnlockLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUnlockLogs(logs: List<EmergencyUnlockLogEntity>)

    @Query("DELETE FROM blocked_app_rules")
    suspend fun clearRules()

    @Query("DELETE FROM blocking_schedules")
    suspend fun clearSchedules()

    @Query("DELETE FROM emergency_unlock_logs")
    suspend fun clearUnlockLogs()
}

@Dao
interface SocialDao {
    @Query("SELECT * FROM friends ORDER BY status ASC, todayStudyMinutes DESC")
    fun observeFriends(): Flow<List<FriendEntity>>

    @Query("SELECT * FROM friends ORDER BY displayName ASC")
    suspend fun getFriendsOnce(): List<FriendEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFriend(friend: FriendEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFriends(friends: List<FriendEntity>)

    @Query("DELETE FROM friends WHERE id = :id")
    suspend fun deleteFriend(id: String)

    @Query("SELECT * FROM study_rooms ORDER BY isActive DESC, createdAtEpochMs DESC")
    fun observeRooms(): Flow<List<StudyRoomEntity>>

    @Query("SELECT * FROM study_rooms")
    suspend fun getRoomsOnce(): List<StudyRoomEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRoom(room: StudyRoomEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRooms(rooms: List<StudyRoomEntity>)

    @Query("DELETE FROM study_rooms WHERE id = :id")
    suspend fun deleteRoom(id: String)

    @Query("SELECT * FROM room_participants")
    fun observeRoomParticipants(): Flow<List<RoomParticipantEntity>>

    @Query("SELECT * FROM room_participants")
    suspend fun getRoomParticipantsOnce(): List<RoomParticipantEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertParticipant(participant: RoomParticipantEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertParticipants(participants: List<RoomParticipantEntity>)

    @Query("DELETE FROM friends")
    suspend fun clearFriends()

    @Query("DELETE FROM study_rooms")
    suspend fun clearRooms()
}
