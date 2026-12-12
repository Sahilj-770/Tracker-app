package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

val Context.cadenceDataStore: DataStore<Preferences> by preferencesDataStore(name = "cadence_preferences")

data class UserProfilePrefs(
    val onboardingCompleted: Boolean = false,
    val displayName: String = "Scholar",
    val username: String = "scholar",
    val friendCode: String = "CAD-4821",
    val prepGoalType: PrepGoalType = PrepGoalType.COLLEGE_EXAMS,
    val examName: String = "",
    val examDateEpochMs: Long? = null,
    val currentScreenTimeMinutes: Int = 180,
    val desiredScreenTimeLimitMinutes: Int = 120,
    val dailyStudyTargetMinutes: Int = 240,
    val preferredStudyDurationMinutes: Int = 45,
    val preferredBreakDurationMinutes: Int = 10,
    val prefersStudyingWithFriends: Boolean = false,
)

data class AppearancePrefs(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
)

data class BlockingPrefs(
    val blockDuringStudySessions: Boolean = true,
    val strictFocusModeDefault: Boolean = false,
    val dailyEmergencyUnlockLimit: Int = 3,
    val emergencyUnlockDurationMinutes: Int = 5,
    val emergencyWaitDelaySeconds: Int = 15,
)

data class NotificationPrefs(
    val upcomingSessionAlerts: Boolean = true,
    val sessionCompleteAlerts: Boolean = true,
    val breakCompleteAlerts: Boolean = true,
    val dailyReminderEnabled: Boolean = true,
    val dailyReminderHour: Int = 9,
    val dailyReminderMinute: Int = 0,
    val screenTimeWarningsEnabled: Boolean = true,
    val dailySummaryEnabled: Boolean = true,
    val dailySummaryHour: Int = 21,
    val dailySummaryMinute: Int = 0,
    val friendInvitesEnabled: Boolean = true,
)

data class PrivacyPrefs(
    val shareLiveStudyStatus: Boolean = true,
    val shareTodayStudyTime: Boolean = true,
    val shareStudyStreak: Boolean = true,
    val shareCurrentSubject: Boolean = true,
)

data class PersistedTimerState(
    val activeSessionId: String = "",
    val sessionName: String = "Deep Focus Session",
    val subjectName: String = "General Study",
    val subjectColorHex: Long = 0xFF234B3AL,
    val topic: String = "",
    val objective: String = "",
    val linkedTaskId: String = "",
    val linkedBlockId: String = "",
    val mode: TimerMode = TimerMode.COUNTDOWN,
    val visualizerStyle: TimerVisualizerStyle = TimerVisualizerStyle.HOURGLASS,
    val ambientSound: AmbientSoundType = AmbientSoundType.OFF,
    val hapticsEnabled: Boolean = true,
    val strictMode: Boolean = false,
    val isBreak: Boolean = false,
    val targetDurationMs: Long = 45 * 60_000L,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val sessionStartedAtEpochMs: Long = 0L,
    val lastResumedAtEpochMs: Long = 0L,
    val accumulatedElapsedMs: Long = 0L,
) {
    val isActive: Boolean get() = isRunning || isPaused

    fun computeElapsedMs(nowEpochMs: Long = System.currentTimeMillis()): Long {
        if (!isActive) return 0L
        val runningDelta = if (isRunning && lastResumedAtEpochMs > 0L) {
            (nowEpochMs - lastResumedAtEpochMs).coerceAtLeast(0L)
        } else {
            0L
        }
        return accumulatedElapsedMs + runningDelta
    }

    fun computeRemainingMs(nowEpochMs: Long = System.currentTimeMillis()): Long {
        if (mode == TimerMode.STOPWATCH || mode == TimerMode.COUNT_UP) return 0L
        return (targetDurationMs - computeElapsedMs(nowEpochMs)).coerceAtLeast(0L)
    }

    fun computeProgress(nowEpochMs: Long = System.currentTimeMillis()): Float {
        if (targetDurationMs <= 0L) return 0f
        return (computeElapsedMs(nowEpochMs).toFloat() / targetDurationMs.toFloat()).coerceIn(0f, 1f)
    }
}

class UserPreferencesRepository(private val dataStore: DataStore<Preferences>) {

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val USERNAME = stringPreferencesKey("username")
        val FRIEND_CODE = stringPreferencesKey("friend_code")
        val PREP_GOAL_TYPE = stringPreferencesKey("prep_goal_type")
        val EXAM_NAME = stringPreferencesKey("exam_name")
        val EXAM_DATE_EPOCH_MS = longPreferencesKey("exam_date_epoch_ms")
        val CURRENT_SCREEN_TIME_MIN = intPreferencesKey("current_screen_time_min")
        val DESIRED_SCREEN_TIME_LIMIT_MIN = intPreferencesKey("desired_screen_time_limit_min")
        val DAILY_STUDY_TARGET_MIN = intPreferencesKey("daily_study_target_min")
        val PREFERRED_STUDY_MIN = intPreferencesKey("preferred_study_min")
        val PREFERRED_BREAK_MIN = intPreferencesKey("preferred_break_min")
        val PREFERS_FRIENDS = booleanPreferencesKey("prefers_friends")

        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")

        val BLOCK_DURING_SESSIONS = booleanPreferencesKey("block_during_sessions")
        val STRICT_MODE_DEFAULT = booleanPreferencesKey("strict_mode_default")
        val EMERGENCY_UNLOCK_LIMIT = intPreferencesKey("emergency_unlock_limit")
        val EMERGENCY_UNLOCK_MINUTES = intPreferencesKey("emergency_unlock_minutes")
        val EMERGENCY_WAIT_SECONDS = intPreferencesKey("emergency_wait_seconds")

        val NOTIF_UPCOMING = booleanPreferencesKey("notif_upcoming")
        val NOTIF_SESSION_COMPLETE = booleanPreferencesKey("notif_session_complete")
        val NOTIF_BREAK_COMPLETE = booleanPreferencesKey("notif_break_complete")
        val NOTIF_DAILY_REMINDER = booleanPreferencesKey("notif_daily_reminder")
        val NOTIF_DAILY_REMINDER_H = intPreferencesKey("notif_daily_reminder_h")
        val NOTIF_DAILY_REMINDER_M = intPreferencesKey("notif_daily_reminder_m")
        val NOTIF_SCREEN_TIME = booleanPreferencesKey("notif_screen_time")
        val NOTIF_SUMMARY = booleanPreferencesKey("notif_summary")
        val NOTIF_SUMMARY_H = intPreferencesKey("notif_summary_h")
        val NOTIF_SUMMARY_M = intPreferencesKey("notif_summary_m")
        val NOTIF_FRIENDS = booleanPreferencesKey("notif_friends")

        val PRIVACY_LIVE_STATUS = booleanPreferencesKey("privacy_live_status")
        val PRIVACY_TODAY_TIME = booleanPreferencesKey("privacy_today_time")
        val PRIVACY_STREAK = booleanPreferencesKey("privacy_streak")
        val PRIVACY_SUBJECT = booleanPreferencesKey("privacy_subject")

        val TIMER_SESSION_ID = stringPreferencesKey("timer_session_id")
        val TIMER_SESSION_NAME = stringPreferencesKey("timer_session_name")
        val TIMER_SUBJECT_NAME = stringPreferencesKey("timer_subject_name")
        val TIMER_SUBJECT_COLOR = longPreferencesKey("timer_subject_color")
        val TIMER_TOPIC = stringPreferencesKey("timer_topic")
        val TIMER_OBJECTIVE = stringPreferencesKey("timer_objective")
        val TIMER_LINKED_TASK_ID = stringPreferencesKey("timer_linked_task_id")
        val TIMER_LINKED_BLOCK_ID = stringPreferencesKey("timer_linked_block_id")
        val TIMER_MODE = stringPreferencesKey("timer_mode")
        val TIMER_VISUALIZER = stringPreferencesKey("timer_visualizer")
        val TIMER_AMBIENT_SOUND = stringPreferencesKey("timer_ambient_sound")
        val TIMER_HAPTICS = booleanPreferencesKey("timer_haptics")
        val TIMER_STRICT = booleanPreferencesKey("timer_strict")
        val TIMER_IS_BREAK = booleanPreferencesKey("timer_is_break")
        val TIMER_TARGET_MS = longPreferencesKey("timer_target_ms")
        val TIMER_IS_RUNNING = booleanPreferencesKey("timer_is_running")
        val TIMER_IS_PAUSED = booleanPreferencesKey("timer_is_paused")
        val TIMER_STARTED_EPOCH = longPreferencesKey("timer_started_epoch")
        val TIMER_LAST_RESUMED_EPOCH = longPreferencesKey("timer_last_resumed_epoch")
        val TIMER_ACCUMULATED_MS = longPreferencesKey("timer_accumulated_ms")
    }

    val userProfileFlow: Flow<UserProfilePrefs> = dataStore.data.map { prefs ->
        val rawGoal = prefs[Keys.PREP_GOAL_TYPE]
        val goal = PrepGoalType.entries.firstOrNull { it.name == rawGoal } ?: PrepGoalType.COLLEGE_EXAMS
        val storedCode = prefs[Keys.FRIEND_CODE] ?: generateDefaultCode()
        UserProfilePrefs(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            displayName = prefs[Keys.DISPLAY_NAME] ?: "Scholar",
            username = prefs[Keys.USERNAME] ?: "scholar",
            friendCode = storedCode,
            prepGoalType = goal,
            examName = prefs[Keys.EXAM_NAME] ?: "",
            examDateEpochMs = prefs[Keys.EXAM_DATE_EPOCH_MS]?.takeIf { it > 0L },
            currentScreenTimeMinutes = prefs[Keys.CURRENT_SCREEN_TIME_MIN] ?: 180,
            desiredScreenTimeLimitMinutes = prefs[Keys.DESIRED_SCREEN_TIME_LIMIT_MIN] ?: 120,
            dailyStudyTargetMinutes = prefs[Keys.DAILY_STUDY_TARGET_MIN] ?: 240,
            preferredStudyDurationMinutes = prefs[Keys.PREFERRED_STUDY_MIN] ?: 45,
            preferredBreakDurationMinutes = prefs[Keys.PREFERRED_BREAK_MIN] ?: 10,
            prefersStudyingWithFriends = prefs[Keys.PREFERS_FRIENDS] ?: false,
        )
    }

    val appearanceFlow: Flow<AppearancePrefs> = dataStore.data.map { prefs ->
        val mode = AppThemeMode.entries.firstOrNull { it.name == prefs[Keys.THEME_MODE] } ?: AppThemeMode.SYSTEM
        AppearancePrefs(
            themeMode = mode,
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
        )
    }

    val blockingPrefsFlow: Flow<BlockingPrefs> = dataStore.data.map { prefs ->
        BlockingPrefs(
            blockDuringStudySessions = prefs[Keys.BLOCK_DURING_SESSIONS] ?: true,
            strictFocusModeDefault = prefs[Keys.STRICT_MODE_DEFAULT] ?: false,
            dailyEmergencyUnlockLimit = prefs[Keys.EMERGENCY_UNLOCK_LIMIT] ?: 3,
            emergencyUnlockDurationMinutes = prefs[Keys.EMERGENCY_UNLOCK_MINUTES] ?: 5,
            emergencyWaitDelaySeconds = prefs[Keys.EMERGENCY_WAIT_SECONDS] ?: 15,
        )
    }

    val notificationPrefsFlow: Flow<NotificationPrefs> = dataStore.data.map { prefs ->
        NotificationPrefs(
            upcomingSessionAlerts = prefs[Keys.NOTIF_UPCOMING] ?: true,
            sessionCompleteAlerts = prefs[Keys.NOTIF_SESSION_COMPLETE] ?: true,
            breakCompleteAlerts = prefs[Keys.NOTIF_BREAK_COMPLETE] ?: true,
            dailyReminderEnabled = prefs[Keys.NOTIF_DAILY_REMINDER] ?: true,
            dailyReminderHour = prefs[Keys.NOTIF_DAILY_REMINDER_H] ?: 9,
            dailyReminderMinute = prefs[Keys.NOTIF_DAILY_REMINDER_M] ?: 0,
            screenTimeWarningsEnabled = prefs[Keys.NOTIF_SCREEN_TIME] ?: true,
            dailySummaryEnabled = prefs[Keys.NOTIF_SUMMARY] ?: true,
            dailySummaryHour = prefs[Keys.NOTIF_SUMMARY_H] ?: 21,
            dailySummaryMinute = prefs[Keys.NOTIF_SUMMARY_M] ?: 0,
            friendInvitesEnabled = prefs[Keys.NOTIF_FRIENDS] ?: true,
        )
    }

    val privacyPrefsFlow: Flow<PrivacyPrefs> = dataStore.data.map { prefs ->
        PrivacyPrefs(
            shareLiveStudyStatus = prefs[Keys.PRIVACY_LIVE_STATUS] ?: true,
            shareTodayStudyTime = prefs[Keys.PRIVACY_TODAY_TIME] ?: true,
            shareStudyStreak = prefs[Keys.PRIVACY_STREAK] ?: true,
            shareCurrentSubject = prefs[Keys.PRIVACY_SUBJECT] ?: true,
        )
    }

    val timerStateFlow: Flow<PersistedTimerState> = dataStore.data.map { prefs ->
        val mode = TimerMode.entries.firstOrNull { it.name == prefs[Keys.TIMER_MODE] } ?: TimerMode.COUNTDOWN
        val visualizer = TimerVisualizerStyle.entries.firstOrNull { it.name == prefs[Keys.TIMER_VISUALIZER] }
            ?: TimerVisualizerStyle.HOURGLASS
        val sound = AmbientSoundType.entries.firstOrNull { it.name == prefs[Keys.TIMER_AMBIENT_SOUND] }
            ?: AmbientSoundType.OFF
        PersistedTimerState(
            activeSessionId = prefs[Keys.TIMER_SESSION_ID] ?: "",
            sessionName = prefs[Keys.TIMER_SESSION_NAME] ?: "Deep Focus Session",
            subjectName = prefs[Keys.TIMER_SUBJECT_NAME] ?: "General Study",
            subjectColorHex = prefs[Keys.TIMER_SUBJECT_COLOR] ?: 0xFF234B3AL,
            topic = prefs[Keys.TIMER_TOPIC] ?: "",
            objective = prefs[Keys.TIMER_OBJECTIVE] ?: "",
            linkedTaskId = prefs[Keys.TIMER_LINKED_TASK_ID] ?: "",
            linkedBlockId = prefs[Keys.TIMER_LINKED_BLOCK_ID] ?: "",
            mode = mode,
            visualizerStyle = visualizer,
            ambientSound = sound,
            hapticsEnabled = prefs[Keys.TIMER_HAPTICS] ?: true,
            strictMode = prefs[Keys.TIMER_STRICT] ?: false,
            isBreak = prefs[Keys.TIMER_IS_BREAK] ?: false,
            targetDurationMs = prefs[Keys.TIMER_TARGET_MS] ?: (45 * 60_000L),
            isRunning = prefs[Keys.TIMER_IS_RUNNING] ?: false,
            isPaused = prefs[Keys.TIMER_IS_PAUSED] ?: false,
            sessionStartedAtEpochMs = prefs[Keys.TIMER_STARTED_EPOCH] ?: 0L,
            lastResumedAtEpochMs = prefs[Keys.TIMER_LAST_RESUMED_EPOCH] ?: 0L,
            accumulatedElapsedMs = prefs[Keys.TIMER_ACCUMULATED_MS] ?: 0L,
        )
    }

    suspend fun getTimerStateOnce(): PersistedTimerState = timerStateFlow.first()
    suspend fun getProfileOnce(): UserProfilePrefs = userProfileFlow.first()
    suspend fun getBlockingPrefsOnce(): BlockingPrefs = blockingPrefsFlow.first()
    suspend fun getNotificationPrefsOnce(): NotificationPrefs = notificationPrefsFlow.first()

    suspend fun saveProfile(profile: UserProfilePrefs) {
        dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = profile.onboardingCompleted
            prefs[Keys.DISPLAY_NAME] = profile.displayName.trim().ifBlank { "Scholar" }
            prefs[Keys.USERNAME] = profile.username.trim().lowercase().replace(Regex("[^a-z0-9._]"), "").ifBlank { "scholar" }
            prefs[Keys.FRIEND_CODE] = profile.friendCode.ifBlank { generateDefaultCode() }
            prefs[Keys.PREP_GOAL_TYPE] = profile.prepGoalType.name
            prefs[Keys.EXAM_NAME] = profile.examName.trim()
            prefs[Keys.EXAM_DATE_EPOCH_MS] = profile.examDateEpochMs ?: 0L
            prefs[Keys.CURRENT_SCREEN_TIME_MIN] = profile.currentScreenTimeMinutes.coerceIn(0, 1440)
            prefs[Keys.DESIRED_SCREEN_TIME_LIMIT_MIN] = profile.desiredScreenTimeLimitMinutes.coerceIn(15, 720)
            prefs[Keys.DAILY_STUDY_TARGET_MIN] = profile.dailyStudyTargetMinutes.coerceIn(15, 960)
            prefs[Keys.PREFERRED_STUDY_MIN] = profile.preferredStudyDurationMinutes.coerceIn(5, 240)
            prefs[Keys.PREFERRED_BREAK_MIN] = profile.preferredBreakDurationMinutes.coerceIn(1, 60)
            prefs[Keys.PREFERS_FRIENDS] = profile.prefersStudyingWithFriends
        }
    }

    suspend fun updateAppearance(appearance: AppearancePrefs) {
        dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = appearance.themeMode.name
            prefs[Keys.DYNAMIC_COLOR] = appearance.dynamicColor
        }
    }

    suspend fun updateBlockingPrefs(blocking: BlockingPrefs) {
        dataStore.edit { prefs ->
            prefs[Keys.BLOCK_DURING_SESSIONS] = blocking.blockDuringStudySessions
            prefs[Keys.STRICT_MODE_DEFAULT] = blocking.strictFocusModeDefault
            prefs[Keys.EMERGENCY_UNLOCK_LIMIT] = blocking.dailyEmergencyUnlockLimit.coerceIn(0, 10)
            prefs[Keys.EMERGENCY_UNLOCK_MINUTES] = blocking.emergencyUnlockDurationMinutes.coerceIn(1, 30)
            prefs[Keys.EMERGENCY_WAIT_SECONDS] = blocking.emergencyWaitDelaySeconds.coerceIn(0, 60)
        }
    }

    suspend fun updateNotificationPrefs(notif: NotificationPrefs) {
        dataStore.edit { prefs ->
            prefs[Keys.NOTIF_UPCOMING] = notif.upcomingSessionAlerts
            prefs[Keys.NOTIF_SESSION_COMPLETE] = notif.sessionCompleteAlerts
            prefs[Keys.NOTIF_BREAK_COMPLETE] = notif.breakCompleteAlerts
            prefs[Keys.NOTIF_DAILY_REMINDER] = notif.dailyReminderEnabled
            prefs[Keys.NOTIF_DAILY_REMINDER_H] = notif.dailyReminderHour.coerceIn(0, 23)
            prefs[Keys.NOTIF_DAILY_REMINDER_M] = notif.dailyReminderMinute.coerceIn(0, 59)
            prefs[Keys.NOTIF_SCREEN_TIME] = notif.screenTimeWarningsEnabled
            prefs[Keys.NOTIF_SUMMARY] = notif.dailySummaryEnabled
            prefs[Keys.NOTIF_SUMMARY_H] = notif.dailySummaryHour.coerceIn(0, 23)
            prefs[Keys.NOTIF_SUMMARY_M] = notif.dailySummaryMinute.coerceIn(0, 59)
            prefs[Keys.NOTIF_FRIENDS] = notif.friendInvitesEnabled
        }
    }

    suspend fun updatePrivacyPrefs(privacy: PrivacyPrefs) {
        dataStore.edit { prefs ->
            prefs[Keys.PRIVACY_LIVE_STATUS] = privacy.shareLiveStudyStatus
            prefs[Keys.PRIVACY_TODAY_TIME] = privacy.shareTodayStudyTime
            prefs[Keys.PRIVACY_STREAK] = privacy.shareStudyStreak
            prefs[Keys.PRIVACY_SUBJECT] = privacy.shareCurrentSubject
        }
    }

    suspend fun saveTimerState(state: PersistedTimerState) {
        dataStore.edit { prefs ->
            prefs[Keys.TIMER_SESSION_ID] = state.activeSessionId
            prefs[Keys.TIMER_SESSION_NAME] = state.sessionName
            prefs[Keys.TIMER_SUBJECT_NAME] = state.subjectName
            prefs[Keys.TIMER_SUBJECT_COLOR] = state.subjectColorHex
            prefs[Keys.TIMER_TOPIC] = state.topic
            prefs[Keys.TIMER_OBJECTIVE] = state.objective
            prefs[Keys.TIMER_LINKED_TASK_ID] = state.linkedTaskId
            prefs[Keys.TIMER_LINKED_BLOCK_ID] = state.linkedBlockId
            prefs[Keys.TIMER_MODE] = state.mode.name
            prefs[Keys.TIMER_VISUALIZER] = state.visualizerStyle.name
            prefs[Keys.TIMER_AMBIENT_SOUND] = state.ambientSound.name
            prefs[Keys.TIMER_HAPTICS] = state.hapticsEnabled
            prefs[Keys.TIMER_STRICT] = state.strictMode
            prefs[Keys.TIMER_IS_BREAK] = state.isBreak
            prefs[Keys.TIMER_TARGET_MS] = state.targetDurationMs
            prefs[Keys.TIMER_IS_RUNNING] = state.isRunning
            prefs[Keys.TIMER_IS_PAUSED] = state.isPaused
            prefs[Keys.TIMER_STARTED_EPOCH] = state.sessionStartedAtEpochMs
            prefs[Keys.TIMER_LAST_RESUMED_EPOCH] = state.lastResumedAtEpochMs
            prefs[Keys.TIMER_ACCUMULATED_MS] = state.accumulatedElapsedMs
        }
    }

    suspend fun clearAllPreferences() {
        dataStore.edit { it.clear() }
    }

    private fun generateDefaultCode(): String {
        val raw = UUID.randomUUID().toString().replace("-", "").uppercase().take(4)
        return "CAD-$raw"
    }
}
