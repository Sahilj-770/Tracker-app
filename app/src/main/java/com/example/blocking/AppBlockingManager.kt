package com.example.blocking

import android.content.Context
import android.provider.Settings
import android.text.TextUtils
import com.example.data.local.CadenceDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.data.repository.CadenceRepository
import com.example.data.repository.ScreenTimeRepository
import java.util.Calendar

data class BlockDecision(
    val shouldBlock: Boolean,
    val packageName: String = "",
    val appLabel: String = "",
    val reasonTitle: String = "",
    val encouragingSubtitle: String = "",
    val currentObjective: String = "",
    val remainingSessionMinutes: Int = 0,
    val dailyLimitMinutes: Int = 0,
    val usedTodayMinutes: Int = 0,
    val isStrictMode: Boolean = false,
    val emergencyUnlocksRemaining: Int = 0,
    val emergencyDurationMinutes: Int = 5,
    val emergencyWaitSeconds: Int = 15,
)

class AppBlockingManager(
    private val context: Context,
    private val database: CadenceDatabase,
    private val prefs: UserPreferencesRepository,
    private val screenTimeRepository: ScreenTimeRepository,
) {

    // Essential system packages & emergency calling are ALWAYS preserved
    private val safetyAllowlistPrefixes = listOf(
        "com.android.dialer",
        "com.google.android.dialer",
        "com.android.phone",
        "com.android.emergency",
        "com.android.systemui",
        "com.android.launcher",
        "com.google.android.apps.nexuslauncher",
        "com.android.inputmethod",
        "com.google.android.inputmethod",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.android.settings",
    )

    fun isProtectedSystemPackage(packageName: String): Boolean {
        if (packageName == context.packageName) return true
        return safetyAllowlistPrefixes.any { packageName.startsWith(it) }
    }

    suspend fun evaluatePackage(packageName: String): BlockDecision {
        if (packageName.isBlank() || isProtectedSystemPackage(packageName)) {
            return BlockDecision(shouldBlock = false)
        }

        val rule = database.blockingDao().getAppRulesOnce().firstOrNull { it.packageName == packageName }
            ?: return BlockDecision(shouldBlock = false)

        if (rule.isAllowlisted) {
            return BlockDecision(shouldBlock = false)
        }

        val now = System.currentTimeMillis()
        val today = CadenceRepository.todayDayKey()
        val todayUnlocks = database.blockingDao().getUnlockLogsForDayOnce(today)

        // Check active temporary emergency unlock
        val hasActiveEmergencyPass = todayUnlocks.any {
            it.packageName == packageName && it.expiresAtEpochMs > now
        }
        if (hasActiveEmergencyPass) {
            return BlockDecision(shouldBlock = false)
        }

        val blockingPrefs = prefs.getBlockingPrefsOnce()
        val unlocksRemaining = (blockingPrefs.dailyEmergencyUnlockLimit - todayUnlocks.size).coerceAtLeast(0)
        val timerState = prefs.getTimerStateOnce()

        // 1. Active study session blocking
        if (blockingPrefs.blockDuringStudySessions &&
            rule.blockDuringSessions &&
            timerState.isRunning &&
            !timerState.isBreak
        ) {
            val remMins = ((timerState.computeRemainingMs(now) + 59_999L) / 60_000L).toInt()
            val message = if (remMins > 0) {
                "You're $remMins minute${if (remMins == 1) "" else "s"} away from completing your study session."
            } else {
                "Stay with your ${timerState.subjectName} session a little longer."
            }
            return BlockDecision(
                shouldBlock = true,
                packageName = packageName,
                appLabel = rule.appLabel,
                reasonTitle = "Paused during active study session",
                encouragingSubtitle = message,
                currentObjective = timerState.objective.ifBlank { "${timerState.subjectName} · ${timerState.sessionName}" },
                remainingSessionMinutes = remMins,
                isStrictMode = timerState.strictMode,
                emergencyUnlocksRemaining = unlocksRemaining,
                emergencyDurationMinutes = blockingPrefs.emergencyUnlockDurationMinutes,
                emergencyWaitSeconds = blockingPrefs.emergencyWaitDelaySeconds,
            )
        }

        // 2. Recurring blocking schedule
        val activeSchedule = findActiveSchedule()
        if (activeSchedule != null && rule.blockDuringSessions) {
            return BlockDecision(
                shouldBlock = true,
                packageName = packageName,
                appLabel = rule.appLabel,
                reasonTitle = "Scheduled focus window: ${activeSchedule.name}",
                encouragingSubtitle = "Your focus schedule is protecting this block of time. Return whenever you're ready.",
                currentObjective = "Scheduled distraction-free block",
                isStrictMode = false,
                emergencyUnlocksRemaining = unlocksRemaining,
                emergencyDurationMinutes = blockingPrefs.emergencyUnlockDurationMinutes,
                emergencyWaitSeconds = blockingPrefs.emergencyWaitDelaySeconds,
            )
        }

        // 3. Individual daily usage limit
        if (rule.dailyLimitMinutes > 0 && screenTimeRepository.hasUsageStatsPermission()) {
            val usedToday = screenTimeRepository.getTodayAppUsageMinutes(packageName)
            if (usedToday >= rule.dailyLimitMinutes) {
                return BlockDecision(
                    shouldBlock = true,
                    packageName = packageName,
                    appLabel = rule.appLabel,
                    reasonTitle = "Daily limit reached (${rule.dailyLimitMinutes}m)",
                    encouragingSubtitle = "You've used ${rule.appLabel} for $usedToday minutes today. Tomorrow gives you a fresh allowance.",
                    currentObjective = "Protecting your daily screen-time goal",
                    dailyLimitMinutes = rule.dailyLimitMinutes,
                    usedTodayMinutes = usedToday,
                    isStrictMode = false,
                    emergencyUnlocksRemaining = unlocksRemaining,
                    emergencyDurationMinutes = blockingPrefs.emergencyUnlockDurationMinutes,
                    emergencyWaitSeconds = blockingPrefs.emergencyWaitDelaySeconds,
                )
            }
        }

        return BlockDecision(shouldBlock = false)
    }

    private suspend fun findActiveSchedule(): com.example.data.local.BlockingScheduleEntity? {
        val schedules = database.blockingDao().getSchedulesOnce().filter { it.enabled }
        if (schedules.isEmpty()) return null
        val cal = Calendar.getInstance()
        val isoDay = when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            else -> 7
        }
        val currentMinuteOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        return schedules.firstOrNull { schedule ->
            val days = schedule.daysOfWeekCsv.split(",").mapNotNull { it.trim().toIntOrNull() }
            isoDay in days && currentMinuteOfDay in schedule.startMinutesOfDay until schedule.endMinutesOfDay
        }
    }

    fun isAccessibilityServiceEnabled(): Boolean {
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ) ?: return false
        val colonSplitter = TextUtils.SimpleStringSplitter(':')
        colonSplitter.setString(enabledServices)
        val expected = "${context.packageName}/${CadenceBlockerAccessibilityService::class.java.name}"
        val shortExpected = "${context.packageName}/.blocking.CadenceBlockerAccessibilityService"
        while (colonSplitter.hasNext()) {
            val component = colonSplitter.next()
            if (component.equals(expected, ignoreCase = true) ||
                component.equals(shortExpected, ignoreCase = true)
            ) {
                return true
            }
        }
        return false
    }
}
