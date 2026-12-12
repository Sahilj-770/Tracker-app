package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.CadenceApplication
import com.example.data.local.AmbientSoundType
import com.example.data.local.AnalyticsPeriod
import com.example.data.local.AppearancePrefs
import com.example.data.local.BlockedAppRuleEntity
import com.example.data.local.BlockingPrefs
import com.example.data.local.BlockingScheduleEntity
import com.example.data.local.EmergencyUnlockLogEntity
import com.example.data.local.FriendEntity
import com.example.data.local.NotificationPrefs
import com.example.data.local.ObjectiveOutcome
import com.example.data.local.PersistedTimerState
import com.example.data.local.PlannedBlockEntity
import com.example.data.local.PlannerPresetMode
import com.example.data.local.PrepGoalType
import com.example.data.local.PrivacyPrefs
import com.example.data.local.RoomParticipantEntity
import com.example.data.local.StudyRoomEntity
import com.example.data.local.StudySessionEntity
import com.example.data.local.StudyTaskEntity
import com.example.data.local.SubjectEntity
import com.example.data.local.SubtaskEntity
import com.example.data.local.TaskPriority
import com.example.data.local.TaskRecurrence
import com.example.data.local.TimerMode
import com.example.data.local.TimerVisualizerStyle
import com.example.data.local.UserProfilePrefs
import com.example.data.repository.CadenceRepository
import com.example.data.repository.DailySummaryReport
import com.example.data.repository.InstalledAppInfo
import com.example.data.repository.ScreenTimeSnapshot
import com.example.data.repository.StudyAnalyticsSummary
import com.example.data.repository.StudyPlannerEngine
import com.example.system.CadenceWorkScheduler
import com.example.timer.FocusTimerService
import com.example.ui.theme.SubjectPalette
import com.example.widget.updateAllCadenceWidgets
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

data class PendingSessionReflection(
    val sessionId: String,
    val sessionName: String,
    val subjectName: String,
    val subjectColorHex: Long,
    val topic: String,
    val objective: String,
    val plannedDurationMinutes: Int,
    val actualDurationMinutes: Int,
    val startedAtEpochMs: Long,
    val endedAtEpochMs: Long,
    val mode: TimerMode,
    val linkedTaskId: String?,
    val linkedBlockId: String?,
)

class CadenceViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as CadenceApplication
    private val repo = app.repository
    private val prefs = app.prefs
    private val screenTimeRepo = app.screenTimeRepository

    val profile: StateFlow<UserProfilePrefs> = prefs.userProfileFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        UserProfilePrefs(),
    )

    val appearance: StateFlow<AppearancePrefs> = prefs.appearanceFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        AppearancePrefs(),
    )

    val blockingPrefs: StateFlow<BlockingPrefs> = prefs.blockingPrefsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        BlockingPrefs(),
    )

    val notificationPrefs: StateFlow<NotificationPrefs> = prefs.notificationPrefsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        NotificationPrefs(),
    )

    val privacyPrefs: StateFlow<PrivacyPrefs> = prefs.privacyPrefsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        PrivacyPrefs(),
    )

    val timerState: StateFlow<PersistedTimerState> = prefs.timerStateFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        PersistedTimerState(),
    )

    val subjects: StateFlow<List<SubjectEntity>> = repo.subjectsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        emptyList(),
    )

    val sessions: StateFlow<List<StudySessionEntity>> = repo.allSessionsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        emptyList(),
    )

    val todayBlocks: StateFlow<List<PlannedBlockEntity>> = repo.observeTodayBlocks().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        emptyList(),
    )

    val tasks: StateFlow<List<StudyTaskEntity>> = repo.allTasksFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        emptyList(),
    )

    val subtasks: StateFlow<List<SubtaskEntity>> = repo.allSubtasksFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        emptyList(),
    )

    val blockedAppRules: StateFlow<List<BlockedAppRuleEntity>> = repo.blockedAppsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        emptyList(),
    )

    val blockingSchedules: StateFlow<List<BlockingScheduleEntity>> = repo.schedulesFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        emptyList(),
    )

    val todayUnlocks: StateFlow<List<EmergencyUnlockLogEntity>> = repo.observeTodayUnlocks().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        emptyList(),
    )

    val friends: StateFlow<List<FriendEntity>> = repo.friendsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        emptyList(),
    )

    val studyRooms: StateFlow<List<StudyRoomEntity>> = repo.studyRoomsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        emptyList(),
    )

    val roomParticipants: StateFlow<List<RoomParticipantEntity>> = repo.roomParticipantsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        emptyList(),
    )

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _screenTimePeriod = MutableStateFlow(AnalyticsPeriod.DAY)
    val screenTimePeriod: StateFlow<AnalyticsPeriod> = _screenTimePeriod.asStateFlow()

    private val _studyHistoryPeriod = MutableStateFlow(AnalyticsPeriod.WEEK)
    val studyHistoryPeriod: StateFlow<AnalyticsPeriod> = _studyHistoryPeriod.asStateFlow()

    private val _screenTimeSnapshot = MutableStateFlow(
        ScreenTimeSnapshot(
            hasUsagePermission = false,
            totalScreenTimeMinutes = 0,
            appUsages = emptyList(),
            hourlyDistribution = emptyList(),
            categoryBreakdown = emptyMap(),
            trendPoints = emptyList(),
            estimatedMinutesReclaimed = 0,
        ),
    )
    val screenTimeSnapshot: StateFlow<ScreenTimeSnapshot> = _screenTimeSnapshot.asStateFlow()

    private val _isAccessibilityEnabled = MutableStateFlow(false)
    val isAccessibilityEnabled: StateFlow<Boolean> = _isAccessibilityEnabled.asStateFlow()

    private val _pendingReflection = MutableStateFlow<PendingSessionReflection?>(null)
    val pendingReflection: StateFlow<PendingSessionReflection?> = _pendingReflection.asStateFlow()

    private val _uiMessage = MutableStateFlow<String?>(null)
    val uiMessage: StateFlow<String?> = _uiMessage.asStateFlow()

    val analyticsSummary: StateFlow<StudyAnalyticsSummary> = combine(
        sessions,
        profile,
        studyHistoryPeriod,
    ) { allSessions, userProfile, period ->
        repo.computeAnalytics(
            sessions = allSessions,
            dailyTargetMinutes = userProfile.dailyStudyTargetMinutes,
            periodDays = period.days,
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        StudyAnalyticsSummary(0, 0, 0, 0, 0, 0, 0, 0, 0, emptyMap(), emptyList(), emptyList()),
    )

    val dailySummary: StateFlow<DailySummaryReport> = combine(
        profile,
        sessions,
        tasks,
        todayUnlocks,
        screenTimeSnapshot,
    ) { prof, allSessions, allTasks, unlocks, screen ->
        repo.buildDailySummary(
            dayKey = CadenceRepository.todayDayKey(),
            profile = prof,
            sessions = allSessions,
            tasks = allTasks,
            unlockLogs = unlocks,
            screenTimeSnapshot = screen,
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        DailySummaryReport(
            dayKey = CadenceRepository.todayDayKey(),
            targetMinutes = 240,
            actualStudyMinutes = 0,
            completionPercent = 0,
            subjectsStudied = emptyList(),
            completedSessionsCount = 0,
            completedTasksCount = 0,
            totalScreenTimeMinutes = null,
            topDistractingApps = emptyList(),
            emergencyUnlocksUsed = 0,
            deltaVsPreviousDayMinutes = 0,
            suggestionsForTomorrow = emptyList(),
        ),
    )

    init {
        refreshSystemState()
    }

    fun refreshSystemState() {
        viewModelScope.launch {
            _isAccessibilityEnabled.value = app.appBlockingManager.isAccessibilityServiceEnabled()
            _installedApps.value = screenTimeRepo.getInstalledLaunchableApps()
            refreshScreenTime(_screenTimePeriod.value)
        }
    }

    fun setScreenTimePeriod(period: AnalyticsPeriod) {
        _screenTimePeriod.value = period
        viewModelScope.launch { refreshScreenTime(period) }
    }

    fun setStudyHistoryPeriod(period: AnalyticsPeriod) {
        _studyHistoryPeriod.value = period
    }

    private suspend fun refreshScreenTime(period: AnalyticsPeriod) {
        val prof = prefs.getProfileOnce()
        val rules = app.database.blockingDao().getAppRulesOnce()
        _screenTimeSnapshot.value = screenTimeRepo.loadScreenTimeSnapshot(
            period = period,
            blockedRules = rules,
            desiredDailyLimitMinutes = prof.desiredScreenTimeLimitMinutes,
            baselineScreenTimeMinutes = prof.currentScreenTimeMinutes,
        )
    }

    fun clearMessage() {
        _uiMessage.value = null
    }

    private fun postMessage(msg: String) {
        _uiMessage.value = msg
    }

    // --- ONBOARDING ---

    fun completeOnboarding(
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
    ) {
        viewModelScope.launch {
            val cleanName = displayName.trim().ifBlank { "Scholar" }
            val handle = cleanName.lowercase().replace(Regex("[^a-z0-9]"), "").ifBlank { "scholar" }
            val existing = prefs.getProfileOnce()
            val updatedProfile = existing.copy(
                onboardingCompleted = true,
                displayName = cleanName,
                username = handle,
                prepGoalType = prepGoalType,
                examName = examName.trim(),
                examDateEpochMs = examDateEpochMs,
                currentScreenTimeMinutes = currentScreenTimeMinutes,
                desiredScreenTimeLimitMinutes = desiredScreenTimeLimitMinutes,
                dailyStudyTargetMinutes = dailyStudyTargetMinutes,
                preferredStudyDurationMinutes = preferredStudyDurationMinutes,
                preferredBreakDurationMinutes = preferredBreakDurationMinutes,
                prefersStudyingWithFriends = prefersStudyingWithFriends,
            )
            prefs.saveProfile(updatedProfile)

            // Save subjects
            val cleanSubjects = subjectNames.map { it.trim() }.filter { it.isNotBlank() }.distinct()
                .ifEmpty { listOf("Core Concepts", "Practice & Revision") }
            val subjectEntities = cleanSubjects.mapIndexed { idx, name ->
                SubjectEntity(
                    id = UUID.randomUUID().toString(),
                    name = name,
                    colorHex = SubjectPalette[idx % SubjectPalette.size],
                    createdAtEpochMs = System.currentTimeMillis(),
                )
            }
            app.database.subjectDao().upsertAll(subjectEntities)

            // Save distracting apps selected during onboarding
            val rules = selectedDistractingApps.map { info ->
                BlockedAppRuleEntity(
                    packageName = info.packageName,
                    appLabel = info.label,
                    blockDuringSessions = true,
                    dailyLimitMinutes = 30,
                )
            }
            if (rules.isNotEmpty()) {
                app.database.blockingDao().upsertAppRules(rules)
            }

            // Generate initial personalized daily study plan
            val today = CadenceRepository.todayDayKey()
            val blocks = StudyPlannerEngine.generateDailyPlan(
                dayKey = today,
                remainingStudyTargetMinutes = dailyStudyTargetMinutes,
                studySessionMinutes = preferredStudyDurationMinutes,
                shortBreakMinutes = preferredBreakDurationMinutes,
                subjects = subjectEntities,
            )
            repo.replaceDayBlocks(today, blocks)

            // Prepare default focus timer configuration
            val currentTimer = prefs.getTimerStateOnce()
            val firstSubject = subjectEntities.first()
            prefs.saveTimerState(
                currentTimer.copy(
                    sessionName = "${firstSubject.name} Focus",
                    subjectName = firstSubject.name,
                    subjectColorHex = firstSubject.colorHex,
                    targetDurationMs = preferredStudyDurationMinutes * 60_000L,
                ),
            )
            updateAllCadenceWidgets(app)
        }
    }

    // --- SUBJECTS ---

    fun addSubject(name: String, colorHex: Long) {
        viewModelScope.launch {
            repo.upsertSubject(name, colorHex)
            postMessage("Added subject $name")
        }
    }

    fun deleteSubject(id: String) {
        viewModelScope.launch { repo.deleteSubject(id) }
    }

    // --- INTELLIGENT STUDY PLANNER ---

    fun autoGenerateTodayPlan(
        presetMode: PlannerPresetMode? = null,
        customStudyMinutes: Int? = null,
        customBreakMinutes: Int? = null,
        startMinuteOfDay: Int = 9 * 60,
    ) {
        viewModelScope.launch {
            val prof = prefs.getProfileOnce()
            val today = CadenceRepository.todayDayKey()
            val completedToday = app.database.studySessionDao().getSessionsForDayOnce(today)
                .sumOf { it.actualDurationMinutes }
            val remaining = (prof.dailyStudyTargetMinutes - completedToday).coerceAtLeast(
                customStudyMinutes ?: presetMode?.studyMins ?: prof.preferredStudyDurationMinutes,
            )
            val studyMins = customStudyMinutes ?: presetMode?.studyMins ?: prof.preferredStudyDurationMinutes
            val shortBreak = customBreakMinutes ?: presetMode?.shortBreakMins ?: prof.preferredBreakDurationMinutes
            val longBreak = presetMode?.longBreakMins ?: (shortBreak * 2).coerceAtMost(30)
            val subj = app.database.subjectDao().getSubjectsOnce()

            val generated = StudyPlannerEngine.generateDailyPlan(
                dayKey = today,
                remainingStudyTargetMinutes = remaining,
                studySessionMinutes = studyMins,
                shortBreakMinutes = shortBreak,
                longBreakMinutes = longBreak,
                subjects = subj,
                startMinuteOfDay = startMinuteOfDay,
            )
            repo.replaceDayBlocks(today, generated)
            updateAllCadenceWidgets(app)
            postMessage("Study plan updated (${generated.count { !it.isBreak }} study blocks)")
        }
    }

    fun addManualPlannedBlock(
        title: String,
        subjectName: String,
        subjectColorHex: Long,
        topic: String,
        objective: String,
        durationMinutes: Int,
        isBreak: Boolean,
        scheduledStartMinutesOfDay: Int?,
        notes: String = "",
    ) {
        viewModelScope.launch {
            val today = CadenceRepository.todayDayKey()
            val existing = app.database.plannedBlockDao().getBlocksForDayOnce(today)
            val block = PlannedBlockEntity(
                id = UUID.randomUUID().toString(),
                dayKey = today,
                sortOrder = existing.size,
                title = title.trim().ifBlank { if (isBreak) "Restorative Break" else "$subjectName Session" },
                subjectName = if (isBreak) "Break" else subjectName,
                subjectColorHex = if (isBreak) 0xFF475B6BL else subjectColorHex,
                topic = topic.trim(),
                objective = objective.trim(),
                durationMinutes = durationMinutes.coerceIn(1, 240),
                isBreak = isBreak,
                scheduledStartMinutesOfDay = scheduledStartMinutesOfDay,
                notes = notes.trim(),
            )
            repo.upsertPlannedBlock(block)
            updateAllCadenceWidgets(app)
        }
    }

    fun adjustPlannedBlockDuration(block: PlannedBlockEntity, deltaMinutes: Int) {
        viewModelScope.launch {
            val today = CadenceRepository.todayDayKey()
            val newDuration = (block.durationMinutes + deltaMinutes).coerceIn(5, 240)
            repo.upsertPlannedBlock(block.copy(durationMinutes = newDuration))
            recalculateScheduleInternal(today)
        }
    }

    fun skipPlannedBlock(block: PlannedBlockEntity) {
        viewModelScope.launch {
            val today = CadenceRepository.todayDayKey()
            repo.upsertPlannedBlock(block.copy(status = "SKIPPED"))
            recalculateScheduleInternal(today)
            postMessage("Session skipped — remaining schedule recalculated")
        }
    }

    fun deletePlannedBlock(id: String) {
        viewModelScope.launch {
            repo.deletePlannedBlock(id)
            updateAllCadenceWidgets(app)
        }
    }

    fun movePlannedBlock(fromIndex: Int, toIndex: Int) {
        viewModelScope.launch {
            val today = CadenceRepository.todayDayKey()
            val current = app.database.plannedBlockDao().getBlocksForDayOnce(today)
            val reordered = StudyPlannerEngine.reorderBlocks(current, fromIndex, toIndex)
            repo.replaceDayBlocks(today, reordered)
        }
    }

    private suspend fun recalculateScheduleInternal(dayKey: String) {
        val prof = prefs.getProfileOnce()
        val blocks = app.database.plannedBlockDao().getBlocksForDayOnce(dayKey)
        val completedToday = app.database.studySessionDao().getSessionsForDayOnce(dayKey)
            .sumOf { it.actualDurationMinutes }
        val subj = app.database.subjectDao().getSubjectsOnce()
        val recalculated = StudyPlannerEngine.recalculateRemainingSchedule(
            dayKey = dayKey,
            existingBlocks = blocks,
            completedStudyMinutesToday = completedToday,
            dailyStudyTargetMinutes = prof.dailyStudyTargetMinutes,
            preferredStudyMinutes = prof.preferredStudyDurationMinutes,
            preferredBreakMinutes = prof.preferredBreakDurationMinutes,
            subjects = subj,
        )
        repo.replaceDayBlocks(dayKey, recalculated)
        updateAllCadenceWidgets(app)
    }

    // --- FOCUS TIMER ---

    fun configureTimerBeforeStart(
        sessionName: String,
        subjectName: String,
        subjectColorHex: Long,
        topic: String = "",
        objective: String = "",
        durationMinutes: Int,
        mode: TimerMode = timerState.value.mode,
        isBreak: Boolean = false,
        strictMode: Boolean = blockingPrefs.value.strictFocusModeDefault,
        linkedTaskId: String = "",
        linkedBlockId: String = "",
    ) {
        viewModelScope.launch {
            val current = prefs.getTimerStateOnce()
            if (current.isActive) return@launch
            prefs.saveTimerState(
                current.copy(
                    sessionName = sessionName.trim().ifBlank { "$subjectName Focus" },
                    subjectName = subjectName.ifBlank { "Focused Study" },
                    subjectColorHex = subjectColorHex,
                    topic = topic.trim(),
                    objective = objective.trim(),
                    targetDurationMs = durationMinutes.coerceIn(1, 240) * 60_000L,
                    mode = mode,
                    isBreak = isBreak,
                    strictMode = strictMode,
                    linkedTaskId = linkedTaskId,
                    linkedBlockId = linkedBlockId,
                ),
            )
        }
    }

    fun startFocusSession(
        sessionName: String? = null,
        subjectName: String? = null,
        subjectColorHex: Long? = null,
        topic: String? = null,
        objective: String? = null,
        durationMinutes: Int? = null,
        mode: TimerMode? = null,
        isBreak: Boolean? = null,
        strictMode: Boolean? = null,
        linkedTaskId: String? = null,
        linkedBlockId: String? = null,
    ) {
        viewModelScope.launch {
            val current = prefs.getTimerStateOnce()
            val now = System.currentTimeMillis()
            val updated = current.copy(
                activeSessionId = UUID.randomUUID().toString(),
                sessionName = sessionName ?: current.sessionName,
                subjectName = subjectName ?: current.subjectName,
                subjectColorHex = subjectColorHex ?: current.subjectColorHex,
                topic = topic ?: current.topic,
                objective = objective ?: current.objective,
                targetDurationMs = (durationMinutes?.coerceIn(1, 240)?.times(60_000L)) ?: current.targetDurationMs,
                mode = mode ?: current.mode,
                isBreak = isBreak ?: current.isBreak,
                strictMode = strictMode ?: current.strictMode,
                linkedTaskId = linkedTaskId ?: current.linkedTaskId,
                linkedBlockId = linkedBlockId ?: current.linkedBlockId,
                isRunning = true,
                isPaused = false,
                sessionStartedAtEpochMs = now,
                lastResumedAtEpochMs = now,
                accumulatedElapsedMs = 0L,
            )
            prefs.saveTimerState(updated)
            FocusTimerService.syncService(app)
            updateAllCadenceWidgets(app)
        }
    }

    fun startFocusFromBlock(block: PlannedBlockEntity) {
        startFocusSession(
            sessionName = block.title,
            subjectName = block.subjectName,
            subjectColorHex = block.subjectColorHex,
            topic = block.topic,
            objective = block.objective,
            durationMinutes = block.durationMinutes,
            mode = TimerMode.COUNTDOWN,
            isBreak = block.isBreak,
            linkedTaskId = block.linkedTaskId.orEmpty(),
            linkedBlockId = block.id,
        )
    }

    fun startFocusFromTask(task: StudyTaskEntity) {
        startFocusSession(
            sessionName = task.title,
            subjectName = task.subjectName,
            subjectColorHex = task.subjectColorHex,
            topic = "",
            objective = task.notes.ifBlank { "Complete task: ${task.title}" },
            durationMinutes = task.estimatedMinutes.coerceIn(10, 120),
            mode = TimerMode.COUNTDOWN,
            isBreak = false,
            linkedTaskId = task.id,
            linkedBlockId = "",
        )
    }

    fun pauseTimer() {
        viewModelScope.launch {
            val current = prefs.getTimerStateOnce()
            if (!current.isRunning || current.strictMode) return@launch
            val now = System.currentTimeMillis()
            val updated = current.copy(
                isRunning = false,
                isPaused = true,
                accumulatedElapsedMs = current.computeElapsedMs(now),
                lastResumedAtEpochMs = 0L,
            )
            prefs.saveTimerState(updated)
            app.ambientSoundEngine.stop()
            FocusTimerService.syncService(app)
        }
    }

    fun resumeTimer() {
        viewModelScope.launch {
            val current = prefs.getTimerStateOnce()
            if (!current.isPaused) return@launch
            val now = System.currentTimeMillis()
            val updated = current.copy(
                isRunning = true,
                isPaused = false,
                lastResumedAtEpochMs = now,
            )
            prefs.saveTimerState(updated)
            FocusTimerService.syncService(app)
        }
    }

    fun finishActiveSession(promptReflection: Boolean = true) {
        viewModelScope.launch {
            val current = prefs.getTimerStateOnce()
            if (!current.isActive) return@launch
            if (current.strictMode && current.mode == TimerMode.COUNTDOWN && current.computeRemainingMs() > 0L) {
                postMessage("Strict Focus Mode is active until this session finishes.")
                return@launch
            }
            val now = System.currentTimeMillis()
            val elapsedMs = current.computeElapsedMs(now)
            val actualMinutes = ((elapsedMs + 30_000L) / 60_000L).toInt().coerceAtLeast(1)
            val plannedMinutes = (current.targetDurationMs / 60_000L).toInt().coerceAtLeast(1)

            // Reset timer immediately
            prefs.saveTimerState(
                current.copy(
                    activeSessionId = "",
                    isRunning = false,
                    isPaused = false,
                    accumulatedElapsedMs = 0L,
                    lastResumedAtEpochMs = 0L,
                    sessionStartedAtEpochMs = 0L,
                ),
            )
            app.ambientSoundEngine.stop()
            FocusTimerService.stopService(app)

            if (!current.isBreak && elapsedMs >= 30_000L) {
                if (promptReflection) {
                    _pendingReflection.value = PendingSessionReflection(
                        sessionId = current.activeSessionId.ifBlank { UUID.randomUUID().toString() },
                        sessionName = current.sessionName,
                        subjectName = current.subjectName,
                        subjectColorHex = current.subjectColorHex,
                        topic = current.topic,
                        objective = current.objective,
                        plannedDurationMinutes = plannedMinutes,
                        actualDurationMinutes = actualMinutes,
                        startedAtEpochMs = current.sessionStartedAtEpochMs.takeIf { it > 0L } ?: (now - elapsedMs),
                        endedAtEpochMs = now,
                        mode = current.mode,
                        linkedTaskId = current.linkedTaskId.ifBlank { null },
                        linkedBlockId = current.linkedBlockId.ifBlank { null },
                    )
                } else {
                    saveCompletedSessionRecord(
                        reflection = PendingSessionReflection(
                            sessionId = current.activeSessionId.ifBlank { UUID.randomUUID().toString() },
                            sessionName = current.sessionName,
                            subjectName = current.subjectName,
                            subjectColorHex = current.subjectColorHex,
                            topic = current.topic,
                            objective = current.objective,
                            plannedDurationMinutes = plannedMinutes,
                            actualDurationMinutes = actualMinutes,
                            startedAtEpochMs = current.sessionStartedAtEpochMs.takeIf { it > 0L } ?: (now - elapsedMs),
                            endedAtEpochMs = now,
                            mode = current.mode,
                            linkedTaskId = current.linkedTaskId.ifBlank { null },
                            linkedBlockId = current.linkedBlockId.ifBlank { null },
                        ),
                        outcome = ObjectiveOutcome.COMPLETED,
                        notes = "",
                        markLinkedTaskComplete = false,
                    )
                }
            }
            updateAllCadenceWidgets(app)
        }
    }

    fun submitSessionReflection(
        outcome: ObjectiveOutcome,
        notes: String,
        markLinkedTaskComplete: Boolean,
    ) {
        val pending = _pendingReflection.value ?: return
        _pendingReflection.value = null
        viewModelScope.launch {
            saveCompletedSessionRecord(pending, outcome, notes, markLinkedTaskComplete)
        }
    }

    fun dismissSessionReflection() {
        val pending = _pendingReflection.value ?: return
        _pendingReflection.value = null
        viewModelScope.launch {
            saveCompletedSessionRecord(pending, ObjectiveOutcome.COMPLETED, "", false)
        }
    }

    private suspend fun saveCompletedSessionRecord(
        reflection: PendingSessionReflection,
        outcome: ObjectiveOutcome,
        notes: String,
        markLinkedTaskComplete: Boolean,
    ) {
        val today = CadenceRepository.todayDayKey()
        repo.saveSession(
            StudySessionEntity(
                id = reflection.sessionId,
                sessionName = reflection.sessionName,
                subjectName = reflection.subjectName,
                subjectColorHex = reflection.subjectColorHex,
                topic = reflection.topic,
                objective = reflection.objective,
                plannedDurationMinutes = reflection.plannedDurationMinutes,
                actualDurationMinutes = reflection.actualDurationMinutes,
                startedAtEpochMs = reflection.startedAtEpochMs,
                endedAtEpochMs = reflection.endedAtEpochMs,
                dayKey = today,
                mode = reflection.mode.name,
                outcome = outcome.name,
                notes = notes.trim(),
                linkedTaskId = reflection.linkedTaskId,
                isManualEntry = false,
            ),
        )
        if (!reflection.linkedBlockId.isNullOrBlank()) {
            val blocks = app.database.plannedBlockDao().getBlocksForDayOnce(today)
            blocks.firstOrNull { it.id == reflection.linkedBlockId }?.let { block ->
                repo.upsertPlannedBlock(block.copy(status = "COMPLETED"))
            }
        }
        if (markLinkedTaskComplete && !reflection.linkedTaskId.isNullOrBlank()) {
            val existingTask = app.database.taskDao().getAllTasksOnce().firstOrNull { it.id == reflection.linkedTaskId }
            if (existingTask != null && !existingTask.isCompleted) {
                toggleTaskCompleted(existingTask)
            }
        }
        updateAllCadenceWidgets(app)
        postMessage("Saved ${reflection.actualDurationMinutes}m study session")
    }

    fun setTimerVisualizer(style: TimerVisualizerStyle) {
        viewModelScope.launch {
            prefs.saveTimerState(prefs.getTimerStateOnce().copy(visualizerStyle = style))
        }
    }

    fun setTimerMode(mode: TimerMode) {
        viewModelScope.launch {
            val current = prefs.getTimerStateOnce()
            if (current.isActive) return@launch
            prefs.saveTimerState(current.copy(mode = mode))
        }
    }

    fun setAmbientSound(sound: AmbientSoundType) {
        viewModelScope.launch {
            val current = prefs.getTimerStateOnce()
            prefs.saveTimerState(current.copy(ambientSound = sound))
            if (current.isRunning) {
                app.ambientSoundEngine.setSound(sound)
            } else {
                app.ambientSoundEngine.stop()
            }
        }
    }

    fun toggleHaptics(enabled: Boolean) {
        viewModelScope.launch {
            prefs.saveTimerState(prefs.getTimerStateOnce().copy(hapticsEnabled = enabled))
        }
    }

    fun toggleStrictMode(enabled: Boolean) {
        viewModelScope.launch {
            val current = prefs.getTimerStateOnce()
            if (current.isActive && current.strictMode) return@launch
            prefs.saveTimerState(current.copy(strictMode = enabled))
        }
    }

    fun addOrUpdateManualSession(
        existingId: String? = null,
        sessionName: String,
        subjectName: String,
        subjectColorHex: Long,
        topic: String,
        objective: String,
        durationMinutes: Int,
        outcome: ObjectiveOutcome,
        notes: String,
        dayKey: String = CadenceRepository.todayDayKey(),
    ) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val mins = durationMinutes.coerceIn(1, 480)
            repo.saveSession(
                StudySessionEntity(
                    id = existingId ?: UUID.randomUUID().toString(),
                    sessionName = sessionName.trim().ifBlank { "$subjectName Study" },
                    subjectName = subjectName.ifBlank { "General Study" },
                    subjectColorHex = subjectColorHex,
                    topic = topic.trim(),
                    objective = objective.trim(),
                    plannedDurationMinutes = mins,
                    actualDurationMinutes = mins,
                    startedAtEpochMs = now - mins * 60_000L,
                    endedAtEpochMs = now,
                    dayKey = dayKey,
                    mode = TimerMode.COUNTDOWN.name,
                    outcome = outcome.name,
                    notes = notes.trim(),
                    isManualEntry = true,
                ),
            )
            updateAllCadenceWidgets(app)
            postMessage(if (existingId == null) "Manual study record added" else "Study record updated")
        }
    }

    fun deleteSession(id: String) {
        viewModelScope.launch {
            repo.deleteSession(id)
            updateAllCadenceWidgets(app)
        }
    }

    // --- TASKS & SUBTASKS ---

    fun upsertTask(
        existingId: String? = null,
        title: String,
        subjectName: String,
        subjectColorHex: Long,
        dueDayKey: String,
        priority: TaskPriority,
        recurrence: TaskRecurrence,
        estimatedMinutes: Int,
        notes: String,
    ) {
        viewModelScope.launch {
            val clean = title.trim()
            if (clean.isBlank()) return@launch
            val existing = existingId?.let { id -> app.database.taskDao().getAllTasksOnce().firstOrNull { it.id == id } }
            val count = app.database.taskDao().getAllTasksOnce().size
            repo.upsertTask(
                StudyTaskEntity(
                    id = existing?.id ?: UUID.randomUUID().toString(),
                    title = clean,
                    subjectName = subjectName.ifBlank { "General" },
                    subjectColorHex = subjectColorHex,
                    dueDayKey = dueDayKey,
                    priority = priority.name,
                    recurrence = recurrence.name,
                    estimatedMinutes = estimatedMinutes.coerceIn(5, 360),
                    isCompleted = existing?.isCompleted ?: false,
                    completedAtEpochMs = existing?.completedAtEpochMs,
                    sortOrder = existing?.sortOrder ?: count,
                    notes = notes.trim(),
                    createdAtEpochMs = existing?.createdAtEpochMs ?: System.currentTimeMillis(),
                ),
            )
            updateAllCadenceWidgets(app)
        }
    }

    fun toggleTaskCompleted(task: StudyTaskEntity) {
        viewModelScope.launch {
            val nowComplete = !task.isCompleted
            repo.upsertTask(
                task.copy(
                    isCompleted = nowComplete,
                    completedAtEpochMs = if (nowComplete) System.currentTimeMillis() else null,
                ),
            )
            // Spawn next recurring occurrence cleanly when completing a recurring task
            if (nowComplete && task.recurrence != TaskRecurrence.NONE.name) {
                val nextOffset = when (task.recurrence) {
                    TaskRecurrence.DAILY.name -> 1
                    TaskRecurrence.WEEKDAYS.name -> 1
                    TaskRecurrence.WEEKLY.name -> 7
                    else -> 0
                }
                if (nextOffset > 0) {
                    repo.upsertTask(
                        task.copy(
                            id = UUID.randomUUID().toString(),
                            dueDayKey = CadenceRepository.offsetDayKey(nextOffset),
                            isCompleted = false,
                            completedAtEpochMs = null,
                            createdAtEpochMs = System.currentTimeMillis(),
                        ),
                    )
                }
            }
            updateAllCadenceWidgets(app)
        }
    }

    fun moveTask(taskId: String, moveUp: Boolean) {
        viewModelScope.launch {
            val list = app.database.taskDao().getAllTasksOnce().filter { !it.isCompleted }.toMutableList()
            val idx = list.indexOfFirst { it.id == taskId }
            val targetIdx = if (moveUp) idx - 1 else idx + 1
            if (idx !in list.indices || targetIdx !in list.indices) return@launch
            val item = list.removeAt(idx)
            list.add(targetIdx, item)
            app.database.taskDao().upsertTasks(list.mapIndexed { i, t -> t.copy(sortOrder = i) })
        }
    }

    fun deleteTask(id: String) {
        viewModelScope.launch {
            repo.deleteTask(id)
            updateAllCadenceWidgets(app)
        }
    }

    fun addSubtask(taskId: String, title: String) {
        viewModelScope.launch {
            val clean = title.trim()
            if (clean.isBlank()) return@launch
            val existing = app.database.taskDao().getAllSubtasksOnce().count { it.taskId == taskId }
            repo.upsertSubtask(
                SubtaskEntity(
                    id = UUID.randomUUID().toString(),
                    taskId = taskId,
                    title = clean,
                    isCompleted = false,
                    sortOrder = existing,
                ),
            )
        }
    }

    fun toggleSubtask(subtask: SubtaskEntity) {
        viewModelScope.launch {
            repo.upsertSubtask(subtask.copy(isCompleted = !subtask.isCompleted))
        }
    }

    fun deleteSubtask(id: String) {
        viewModelScope.launch { repo.deleteSubtask(id) }
    }

    // --- APP BLOCKING ---

    fun upsertBlockedAppRule(
        packageName: String,
        appLabel: String,
        blockDuringSessions: Boolean,
        dailyLimitMinutes: Int,
        isAllowlisted: Boolean = false,
    ) {
        viewModelScope.launch {
            if (timerState.value.isRunning && timerState.value.strictMode) {
                postMessage("Strict Focus Mode locks blocking rule changes until the session ends.")
                return@launch
            }
            repo.upsertBlockedAppRule(
                BlockedAppRuleEntity(
                    packageName = packageName,
                    appLabel = appLabel,
                    blockDuringSessions = blockDuringSessions,
                    dailyLimitMinutes = dailyLimitMinutes.coerceIn(0, 720),
                    isAllowlisted = isAllowlisted,
                ),
            )
            refreshScreenTime(_screenTimePeriod.value)
        }
    }

    fun removeBlockedAppRule(packageName: String) {
        viewModelScope.launch {
            if (timerState.value.isRunning && timerState.value.strictMode) {
                postMessage("Strict Focus Mode locks blocking rule changes until the session ends.")
                return@launch
            }
            repo.deleteBlockedAppRule(packageName)
        }
    }

    fun addBlockingSchedule(
        name: String,
        startMinutesOfDay: Int,
        endMinutesOfDay: Int,
        daysOfWeek: Set<Int>,
    ) {
        viewModelScope.launch {
            val clean = name.trim().ifBlank { "Focus Window" }
            repo.upsertSchedule(
                BlockingScheduleEntity(
                    id = UUID.randomUUID().toString(),
                    name = clean,
                    startMinutesOfDay = startMinutesOfDay.coerceIn(0, 1435),
                    endMinutesOfDay = endMinutesOfDay.coerceIn(startMinutesOfDay + 5, 1439),
                    daysOfWeekCsv = daysOfWeek.sorted().joinToString(","),
                    enabled = true,
                ),
            )
            postMessage("Schedule \"$clean\" saved")
        }
    }

    fun toggleSchedule(schedule: BlockingScheduleEntity) {
        viewModelScope.launch {
            if (timerState.value.isRunning && timerState.value.strictMode && schedule.enabled) {
                postMessage("Strict Focus Mode prevents disabling active schedules.")
                return@launch
            }
            repo.upsertSchedule(schedule.copy(enabled = !schedule.enabled))
        }
    }

    fun deleteSchedule(id: String) {
        viewModelScope.launch {
            if (timerState.value.isRunning && timerState.value.strictMode) {
                postMessage("Strict Focus Mode locks schedules during active sessions.")
                return@launch
            }
            repo.deleteSchedule(id)
        }
    }

    fun updateBlockingPrefs(updated: BlockingPrefs) {
        viewModelScope.launch {
            if (timerState.value.isRunning && timerState.value.strictMode) {
                postMessage("Strict Focus Mode locks blocking settings until the session ends.")
                return@launch
            }
            prefs.updateBlockingPrefs(updated)
        }
    }

    // --- FRIENDS & STUDY ROOMS ---

    fun getShareableInviteLink(): String {
        val prof = profile.value
        val stats = analyticsSummary.value
        val currentSubj = if (privacyPrefs.value.shareLiveStudyStatus && timerState.value.isRunning) {
            timerState.value.subjectName
        } else ""
        return repo.buildShareableInviteLink(
            profile = prof,
            todayMinutes = if (privacyPrefs.value.shareTodayStudyTime) stats.todayMinutes else 0,
            streakDays = if (privacyPrefs.value.shareStudyStreak) stats.currentStreakDays else 0,
            currentSubject = if (privacyPrefs.value.shareCurrentSubject) currentSubj else "",
        )
    }

    fun addFriendFromCodeOrLink(input: String) {
        viewModelScope.launch {
            val parsed = repo.parseFriendInvite(input)
            if (parsed == null) {
                postMessage("Enter a valid username, Cadence code (CAD-XXXX), or invite link.")
                return@launch
            }
            repo.upsertFriend(parsed)
            postMessage(
                if (parsed.status == "ACCEPTED") {
                    "Connected with ${parsed.displayName}"
                } else {
                    "Friend request created for ${parsed.displayName}"
                },
            )
        }
    }

    fun acceptFriend(friend: FriendEntity) {
        viewModelScope.launch {
            repo.upsertFriend(friend.copy(status = "ACCEPTED"))
            postMessage("${friend.displayName} added to your study circle")
        }
    }

    fun blockFriend(friend: FriendEntity) {
        viewModelScope.launch {
            repo.upsertFriend(friend.copy(status = "BLOCKED"))
            postMessage("Blocked ${friend.displayName}")
        }
    }

    fun removeFriend(id: String) {
        viewModelScope.launch {
            repo.deleteFriend(id)
            postMessage("Removed from friends")
        }
    }

    fun createStudyRoom(name: String, subjectFocus: String, sessionMinutes: Int) {
        viewModelScope.launch {
            val code = "RM-${UUID.randomUUID().toString().replace("-", "").uppercase().take(4)}"
            val roomId = UUID.randomUUID().toString()
            val cleanName = name.trim().ifBlank { "$subjectFocus Room" }
            repo.upsertStudyRoom(
                StudyRoomEntity(
                    id = roomId,
                    name = cleanName,
                    roomCode = code,
                    subjectFocus = subjectFocus.ifBlank { "General Study" },
                    sessionMinutes = sessionMinutes.coerceIn(15, 180),
                    isActive = true,
                    startedAtEpochMs = System.currentTimeMillis(),
                ),
            )
            val prof = profile.value
            repo.upsertRoomParticipant(
                RoomParticipantEntity(
                    id = UUID.randomUUID().toString(),
                    roomId = roomId,
                    displayName = prof.displayName,
                    username = prof.username,
                    currentSubject = subjectFocus.ifBlank { "General Study" },
                    focusedMinutes = analyticsSummary.value.todayMinutes,
                    isFocusing = true,
                ),
            )
            postMessage("Study room $code created")
        }
    }

    fun joinStudyRoomByCode(codeInput: String, roomNameInput: String) {
        viewModelScope.launch {
            val code = codeInput.trim().uppercase().ifBlank { return@launch }
            val existing = app.database.socialDao().getRoomsOnce().firstOrNull { it.roomCode.equals(code, ignoreCase = true) }
            val roomId = existing?.id ?: UUID.randomUUID().toString()
            if (existing == null) {
                repo.upsertStudyRoom(
                    StudyRoomEntity(
                        id = roomId,
                        name = roomNameInput.trim().ifBlank { "Study Room $code" },
                        roomCode = code,
                        subjectFocus = subjects.value.firstOrNull()?.name ?: "Focused Study",
                        sessionMinutes = profile.value.preferredStudyDurationMinutes,
                        isActive = true,
                        startedAtEpochMs = System.currentTimeMillis(),
                    ),
                )
            }
            val prof = profile.value
            repo.upsertRoomParticipant(
                RoomParticipantEntity(
                    id = UUID.randomUUID().toString(),
                    roomId = roomId,
                    displayName = prof.displayName,
                    username = prof.username,
                    currentSubject = subjects.value.firstOrNull()?.name ?: "Focused Study",
                    focusedMinutes = analyticsSummary.value.todayMinutes,
                    isFocusing = true,
                ),
            )
            postMessage("Joined study room $code")
        }
    }

    fun deleteStudyRoom(id: String) {
        viewModelScope.launch { repo.deleteStudyRoom(id) }
    }

    // --- SETTINGS, PRIVACY & BACKUP ---

    fun updateProfile(updated: UserProfilePrefs) {
        viewModelScope.launch {
            prefs.saveProfile(updated)
            updateAllCadenceWidgets(app)
            postMessage("Preferences saved")
        }
    }

    fun updateAppearance(updated: AppearancePrefs) {
        viewModelScope.launch { prefs.updateAppearance(updated) }
    }

    fun updateNotificationPrefs(updated: NotificationPrefs) {
        viewModelScope.launch {
            prefs.updateNotificationPrefs(updated)
            CadenceWorkScheduler.scheduleDailySummary(
                app,
                updated.dailySummaryEnabled,
                updated.dailySummaryHour,
                updated.dailySummaryMinute,
            )
        }
    }

    fun updatePrivacyPrefs(updated: PrivacyPrefs) {
        viewModelScope.launch { prefs.updatePrivacyPrefs(updated) }
    }

    suspend fun exportBackupJson(): String = repo.exportAllDataJson()

    fun importBackupJson(rawJson: String) {
        viewModelScope.launch {
            val result = repo.importAllDataJson(rawJson)
            result.onSuccess { count ->
                updateAllCadenceWidgets(app)
                postMessage("Restored $count records from backup")
            }.onFailure {
                postMessage("Backup format not recognized")
            }
        }
    }

    fun resetAllLocalData() {
        viewModelScope.launch {
            app.ambientSoundEngine.stop()
            FocusTimerService.stopService(app)
            repo.clearAllLocalData()
            updateAllCadenceWidgets(app)
            postMessage("All local data cleared")
        }
    }
}
