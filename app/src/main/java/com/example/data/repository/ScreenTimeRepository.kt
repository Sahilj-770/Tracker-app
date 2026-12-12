package com.example.data.repository

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import com.example.data.local.AnalyticsPeriod
import com.example.data.local.BlockedAppRuleEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val categoryName: String,
)

data class AppUsageEntry(
    val packageName: String,
    val label: String,
    val categoryName: String,
    val usageMinutes: Int,
    val dailyLimitMinutes: Int = 0,
)

data class HourlyUsagePoint(
    val hour: Int, // 0..23
    val minutes: Int,
)

data class DailyUsageTrendPoint(
    val label: String,
    val screenTimeMinutes: Int,
)

data class ScreenTimeSnapshot(
    val hasUsagePermission: Boolean,
    val totalScreenTimeMinutes: Int,
    val appUsages: List<AppUsageEntry>,
    val hourlyDistribution: List<HourlyUsagePoint>,
    val categoryBreakdown: Map<String, Int>,
    val trendPoints: List<DailyUsageTrendPoint>,
    val estimatedMinutesReclaimed: Int,
    val unavailableReason: String? = null,
)

class ScreenTimeRepository(private val context: Context) {

    fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    suspend fun getInstalledLaunchableApps(): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val activities = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }
        activities
            .asSequence()
            .mapNotNull { resolveInfo ->
                val pkg = resolveInfo.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName) return@mapNotNull null
                val label = resolveInfo.loadLabel(pm)?.toString()?.trim().orEmpty().ifBlank { pkg }
                val category = resolveAppCategory(pm, pkg)
                InstalledAppInfo(packageName = pkg, label = label, categoryName = category)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
            .toList()
    }

    suspend fun getTodayAppUsageMinutes(packageName: String): Int = withContext(Dispatchers.IO) {
        if (!hasUsageStatsPermission()) return@withContext 0
        val manager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return@withContext 0
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val now = System.currentTimeMillis()
        val stats = manager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, cal.timeInMillis, now)
        val totalMs = stats.orEmpty()
            .filter { it.packageName == packageName }
            .sumOf { it.totalTimeInForeground }
        (totalMs / 60_000L).toInt()
    }

    suspend fun loadScreenTimeSnapshot(
        period: AnalyticsPeriod,
        blockedRules: List<BlockedAppRuleEntity>,
        desiredDailyLimitMinutes: Int,
        baselineScreenTimeMinutes: Int,
    ): ScreenTimeSnapshot = withContext(Dispatchers.IO) {
        if (!hasUsageStatsPermission()) {
            return@withContext ScreenTimeSnapshot(
                hasUsagePermission = false,
                totalScreenTimeMinutes = 0,
                appUsages = emptyList(),
                hourlyDistribution = emptyList(),
                categoryBreakdown = emptyMap(),
                trendPoints = emptyList(),
                estimatedMinutesReclaimed = 0,
                unavailableReason = "Usage Access permission is not enabled. Grant Usage Access in Android Settings to view real device screen-time analytics.",
            )
        }

        val manager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return@withContext ScreenTimeSnapshot(
                hasUsagePermission = false,
                totalScreenTimeMinutes = 0,
                appUsages = emptyList(),
                hourlyDistribution = emptyList(),
                categoryBreakdown = emptyMap(),
                trendPoints = emptyList(),
                estimatedMinutesReclaimed = 0,
                unavailableReason = "UsageStatsManager is unavailable on this device.",
            )

        val pm = context.packageManager
        val ruleMap = blockedRules.associateBy { it.packageName }
        val now = System.currentTimeMillis()
        val startCal = Calendar.getInstance().apply {
            if (period.days > 1) {
                add(Calendar.DAY_OF_YEAR, -(period.days - 1))
            }
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startTime = startCal.timeInMillis

        val interval = when (period) {
            AnalyticsPeriod.DAY -> UsageStatsManager.INTERVAL_DAILY
            AnalyticsPeriod.WEEK -> UsageStatsManager.INTERVAL_DAILY
            AnalyticsPeriod.MONTH -> UsageStatsManager.INTERVAL_WEEKLY
        }

        val rawStats = manager.queryUsageStats(interval, startTime, now).orEmpty()
        val aggregatedByPkg = mutableMapOf<String, Long>()
        for (stat in rawStats) {
            if (stat.totalTimeInForeground > 0L && stat.packageName != context.packageName) {
                aggregatedByPkg[stat.packageName] =
                    (aggregatedByPkg[stat.packageName] ?: 0L) + stat.totalTimeInForeground
            }
        }

        val appUsages = aggregatedByPkg.entries
            .mapNotNull { (pkg, ms) ->
                val mins = (ms / 60_000L).toInt()
                if (mins <= 0) return@mapNotNull null
                val label = resolveAppLabel(pm, pkg)
                val cat = resolveAppCategory(pm, pkg)
                AppUsageEntry(
                    packageName = pkg,
                    label = label,
                    categoryName = cat,
                    usageMinutes = mins,
                    dailyLimitMinutes = ruleMap[pkg]?.dailyLimitMinutes ?: 0,
                )
            }
            .sortedByDescending { it.usageMinutes }

        val totalMinutes = appUsages.sumOf { it.usageMinutes }

        val categories = appUsages
            .groupBy { it.categoryName }
            .mapValues { (_, list) -> list.sumOf { it.usageMinutes } }
            .entries
            .sortedByDescending { it.value }
            .associate { it.key to it.value }

        // Real hourly breakdown for today via UsageEvents
        val hourlyDistribution = computeTodayHourlyDistribution(manager)

        // Real multi-day trend points using daily UsageStats queries
        val trendPoints = computeDailyTrendPoints(manager, period)

        // Transparent estimate of time reclaimed vs baseline / desired limit
        val baselineForPeriod = baselineScreenTimeMinutes.coerceAtLeast(desiredDailyLimitMinutes) * period.days
        val reclaimedEstimate = (baselineForPeriod - totalMinutes).coerceAtLeast(0)

        ScreenTimeSnapshot(
            hasUsagePermission = true,
            totalScreenTimeMinutes = totalMinutes,
            appUsages = appUsages,
            hourlyDistribution = hourlyDistribution,
            categoryBreakdown = categories,
            trendPoints = trendPoints,
            estimatedMinutesReclaimed = reclaimedEstimate,
            unavailableReason = if (appUsages.isEmpty()) "No foreground app usage has been recorded by Android for this period yet." else null,
        )
    }

    private fun computeTodayHourlyDistribution(manager: UsageStatsManager): List<HourlyUsagePoint> {
        val now = System.currentTimeMillis()
        val startOfDay = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val bucketMs = LongArray(24)
        val events = manager.queryEvents(startOfDay, now) ?: return (0..23).map { HourlyUsagePoint(it, 0) }
        val event = UsageEvents.Event()
        val foregroundStart = mutableMapOf<String, Long>()
        val cal = Calendar.getInstance()

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            if (pkg == context.packageName) continue
            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    foregroundStart[pkg] = event.timeStamp
                }
                UsageEvents.Event.ACTIVITY_PAUSED -> {
                    val start = foregroundStart.remove(pkg) ?: continue
                    val duration = (event.timeStamp - start).coerceIn(0L, 60 * 60_000L)
                    cal.timeInMillis = start
                    val hour = cal.get(Calendar.HOUR_OF_DAY).coerceIn(0, 23)
                    bucketMs[hour] += duration
                }
            }
        }
        return (0..23).map { h -> HourlyUsagePoint(hour = h, minutes = (bucketMs[h] / 60_000L).toInt()) }
    }

    private fun computeDailyTrendPoints(
        manager: UsageStatsManager,
        period: AnalyticsPeriod,
    ): List<DailyUsageTrendPoint> {
        val count = when (period) {
            AnalyticsPeriod.DAY -> 7
            AnalyticsPeriod.WEEK -> 7
            AnalyticsPeriod.MONTH -> 14
        }
        val dayLabels = arrayOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
        val points = mutableListOf<DailyUsageTrendPoint>()
        for (offset in (count - 1) downTo 0) {
            val dayStart = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, -offset)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val startMs = dayStart.timeInMillis
            val endMs = if (offset == 0) System.currentTimeMillis() else startMs + 86_400_000L - 1L
            val stats = manager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startMs, endMs).orEmpty()
            val totalMs = stats.filter { it.packageName != context.packageName }.sumOf { it.totalTimeInForeground }
            val label = if (count <= 7) {
                dayLabels[dayStart.get(Calendar.DAY_OF_WEEK) - 1]
            } else {
                "${dayStart.get(Calendar.MONTH) + 1}/${dayStart.get(Calendar.DAY_OF_MONTH)}"
            }
            points += DailyUsageTrendPoint(label = label, screenTimeMinutes = (totalMs / 60_000L).toInt())
        }
        return points
    }

    private fun resolveAppLabel(pm: PackageManager, packageName: String): String {
        return try {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            pm.getApplicationLabel(info).toString().ifBlank { packageName }
        } catch (_: Exception) {
            packageName.substringAfterLast('.')
        }
    }

    private fun resolveAppCategory(pm: PackageManager, packageName: String): String {
        return try {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                when (info.category) {
                    ApplicationInfo.CATEGORY_SOCIAL -> "Social"
                    ApplicationInfo.CATEGORY_VIDEO -> "Video & Media"
                    ApplicationInfo.CATEGORY_GAME -> "Games"
                    ApplicationInfo.CATEGORY_PRODUCTIVITY -> "Productivity"
                    ApplicationInfo.CATEGORY_NEWS -> "News & Reading"
                    ApplicationInfo.CATEGORY_AUDIO -> "Audio"
                    else -> inferCategoryFromPackage(packageName)
                }
            } else {
                inferCategoryFromPackage(packageName)
            }
        } catch (_: Exception) {
            inferCategoryFromPackage(packageName)
        }
    }

    private fun inferCategoryFromPackage(pkg: String): String {
        val lower = pkg.lowercase()
        return when {
            lower.contains("instagram") || lower.contains("snapchat") || lower.contains("reddit") ||
                lower.contains("twitter") || lower.contains("facebook") || lower.contains("tiktok") -> "Social"
            lower.contains("youtube") || lower.contains("netflix") || lower.contains("twitch") -> "Video & Media"
            lower.contains("chrome") || lower.contains("firefox") || lower.contains("browser") -> "Browsers"
            lower.contains("game") || lower.contains("supercell") || lower.contains("roblox") -> "Games"
            lower.contains("docs") || lower.contains("notion") || lower.contains("anki") -> "Productivity"
            else -> "Other"
        }
    }
}
