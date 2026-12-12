package com.example.timer

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.content.ContextCompat
import com.example.CadenceApplication
import com.example.data.local.AmbientSoundType
import com.example.data.local.ObjectiveOutcome
import com.example.data.local.PersistedTimerState
import com.example.data.local.StudySessionEntity
import com.example.data.local.TimerMode
import com.example.data.repository.CadenceRepository
import com.example.system.NotificationHelper
import com.example.widget.updateAllCadenceWidgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

class FocusTimerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickJob: Job? = null

    private val app: CadenceApplication get() = application as CadenceApplication

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        NotificationHelper.createChannels(this)
        when (intent?.action) {
            ACTION_START_OR_SYNC -> syncFromPersistedState()
            ACTION_PAUSE -> handlePause()
            ACTION_RESUME -> handleResume()
            ACTION_COMPLETE_EARLY -> handleCompleteEarly()
            ACTION_STOP -> stopTimerService()
            else -> syncFromPersistedState()
        }
        return START_STICKY
    }

    private fun syncFromPersistedState() {
        serviceScope.launch {
            val state = app.prefs.getTimerStateOnce()
            if (!state.isActive) {
                app.ambientSoundEngine.stop()
                stopTimerService()
                return@launch
            }
            promoteForeground(state)
            if (state.isRunning) {
                app.ambientSoundEngine.setSound(state.ambientSound)
                startTickLoop()
            } else {
                app.ambientSoundEngine.stop()
                tickJob?.cancel()
            }
        }
    }

    private fun handlePause() {
        serviceScope.launch {
            val state = app.prefs.getTimerStateOnce()
            if (!state.isActive || state.strictMode || state.isPaused) return@launch
            val now = System.currentTimeMillis()
            val updated = state.copy(
                isRunning = false,
                isPaused = true,
                accumulatedElapsedMs = state.computeElapsedMs(now),
                lastResumedAtEpochMs = 0L,
            )
            app.prefs.saveTimerState(updated)
            app.ambientSoundEngine.stop()
            tickJob?.cancel()
            updateNotification(updated, now)
            updateAllCadenceWidgets(applicationContext)
        }
    }

    private fun handleResume() {
        serviceScope.launch {
            val state = app.prefs.getTimerStateOnce()
            if (!state.isActive || state.isRunning) return@launch
            val now = System.currentTimeMillis()
            val updated = state.copy(
                isRunning = true,
                isPaused = false,
                lastResumedAtEpochMs = now,
            )
            app.prefs.saveTimerState(updated)
            app.ambientSoundEngine.setSound(updated.ambientSound)
            promoteForeground(updated, now)
            startTickLoop()
            updateAllCadenceWidgets(applicationContext)
        }
    }

    private fun handleCompleteEarly() {
        serviceScope.launch {
            val state = app.prefs.getTimerStateOnce()
            if (!state.isActive || state.strictMode) return@launch
            val now = System.currentTimeMillis()
            val elapsedMs = state.computeElapsedMs(now)
            val actualMinutes = ((elapsedMs + 30_000L) / 60_000L).toInt().coerceAtLeast(1)
            if (!state.isBreak && elapsedMs >= 60_000L) {
                app.repository.saveSession(
                    StudySessionEntity(
                        id = state.activeSessionId.ifBlank { UUID.randomUUID().toString() },
                        sessionName = state.sessionName,
                        subjectName = state.subjectName,
                        subjectColorHex = state.subjectColorHex,
                        topic = state.topic,
                        objective = state.objective,
                        plannedDurationMinutes = (state.targetDurationMs / 60_000L).toInt().coerceAtLeast(1),
                        actualDurationMinutes = actualMinutes,
                        startedAtEpochMs = state.sessionStartedAtEpochMs.takeIf { it > 0L } ?: (now - elapsedMs),
                        endedAtEpochMs = now,
                        dayKey = CadenceRepository.todayDayKey(),
                        mode = state.mode.name,
                        outcome = ObjectiveOutcome.PARTIAL.name,
                        linkedTaskId = state.linkedTaskId.ifBlank { null },
                    ),
                )
            }
            app.prefs.saveTimerState(
                state.copy(
                    activeSessionId = "",
                    isRunning = false,
                    isPaused = false,
                    accumulatedElapsedMs = 0L,
                    lastResumedAtEpochMs = 0L,
                    sessionStartedAtEpochMs = 0L,
                ),
            )
            app.ambientSoundEngine.stop()
            updateAllCadenceWidgets(applicationContext)
            stopTimerService()
        }
    }

    private fun startTickLoop() {
        tickJob?.cancel()
        tickJob = serviceScope.launch {
            while (isActive) {
                val state = app.prefs.getTimerStateOnce()
                if (!state.isRunning) break
                val now = System.currentTimeMillis()
                updateNotification(state, now)

                if (state.mode == TimerMode.COUNTDOWN && state.computeRemainingMs(now) <= 0L) {
                    onCountdownReachedZero(state, now)
                    break
                }
                delay(1000L)
            }
        }
    }

    private suspend fun onCountdownReachedZero(state: PersistedTimerState, now: Long) {
        val notifPrefs = app.prefs.getNotificationPrefsOnce()
        val plannedMinutes = (state.targetDurationMs / 60_000L).toInt().coerceAtLeast(1)

        if (!state.isBreak) {
            app.repository.saveSession(
                StudySessionEntity(
                    id = state.activeSessionId.ifBlank { UUID.randomUUID().toString() },
                    sessionName = state.sessionName,
                    subjectName = state.subjectName,
                    subjectColorHex = state.subjectColorHex,
                    topic = state.topic,
                    objective = state.objective,
                    plannedDurationMinutes = plannedMinutes,
                    actualDurationMinutes = plannedMinutes,
                    startedAtEpochMs = state.sessionStartedAtEpochMs.takeIf { it > 0L } ?: (now - state.targetDurationMs),
                    endedAtEpochMs = now,
                    dayKey = CadenceRepository.todayDayKey(),
                    mode = state.mode.name,
                    outcome = ObjectiveOutcome.COMPLETED.name,
                    linkedTaskId = state.linkedTaskId.ifBlank { null },
                ),
            )
            if (state.linkedBlockId.isNotBlank()) {
                val blocks = app.database.plannedBlockDao().getBlocksForDayOnce(CadenceRepository.todayDayKey())
                blocks.firstOrNull { it.id == state.linkedBlockId }?.let { block ->
                    app.repository.upsertPlannedBlock(block.copy(status = "COMPLETED"))
                }
            }
            if (notifPrefs.sessionCompleteAlerts) {
                NotificationHelper.showSessionCompleteNotification(
                    context = applicationContext,
                    title = "Session complete · ${state.subjectName}",
                    body = "You focused for $plannedMinutes minutes on ${state.sessionName}. Take a restorative break.",
                )
            }
        } else if (notifPrefs.breakCompleteAlerts) {
            NotificationHelper.showSessionCompleteNotification(
                context = applicationContext,
                title = "Break finished",
                body = "Ready when you are to begin your next study block.",
            )
        }

        if (state.hapticsEnabled) {
            triggerCompletionHaptic()
        }

        app.prefs.saveTimerState(
            state.copy(
                activeSessionId = "",
                isRunning = false,
                isPaused = false,
                accumulatedElapsedMs = 0L,
                lastResumedAtEpochMs = 0L,
                sessionStartedAtEpochMs = 0L,
                ambientSound = AmbientSoundType.OFF,
            ),
        )
        app.ambientSoundEngine.stop()
        updateAllCadenceWidgets(applicationContext)
        stopTimerService()
    }

    private fun promoteForeground(state: PersistedTimerState, nowMs: Long = System.currentTimeMillis()) {
        val notification = NotificationHelper.buildOngoingTimerNotification(this, state, nowMs)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NotificationHelper.NOTIF_ID_TIMER,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NotificationHelper.NOTIF_ID_TIMER, notification)
        }
    }

    private fun updateNotification(state: PersistedTimerState, nowMs: Long) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(
            NotificationHelper.NOTIF_ID_TIMER,
            NotificationHelper.buildOngoingTimerNotification(this, state, nowMs),
        )
    }

    private fun triggerCompletionHaptic() {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 120, 80, 180), -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(250L)
            }
        } catch (_: Exception) {
        }
    }

    private fun stopTimerService() {
        tickJob?.cancel()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    override fun onDestroy() {
        tickJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START_OR_SYNC = "com.example.timer.ACTION_START_OR_SYNC"
        const val ACTION_PAUSE = "com.example.timer.ACTION_PAUSE"
        const val ACTION_RESUME = "com.example.timer.ACTION_RESUME"
        const val ACTION_COMPLETE_EARLY = "com.example.timer.ACTION_COMPLETE_EARLY"
        const val ACTION_STOP = "com.example.timer.ACTION_STOP"

        fun syncService(context: Context) {
            val intent = Intent(context, FocusTimerService::class.java).apply {
                action = ACTION_START_OR_SYNC
            }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (_: Exception) {
                // Fallback safely if background start restriction prevents promotion
            }
        }

        fun stopService(context: Context) {
            val intent = Intent(context, FocusTimerService::class.java).apply {
                action = ACTION_STOP
            }
            context.stopService(intent)
        }
    }
}
