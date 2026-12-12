package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.blocking.AppBlockingManager
import com.example.data.local.CadenceDatabase
import com.example.data.local.PersistedTimerState
import com.example.data.local.StudySessionEntity
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.UserProfilePrefs
import com.example.data.local.cadenceDataStore
import com.example.data.repository.CadenceRepository
import com.example.data.repository.ScreenTimeRepository
import com.example.data.repository.ScreenTimeSnapshot
import com.example.data.repository.StudyAnalyticsSummary
import com.example.ui.dashboard.TodayDashboardScreen
import com.example.ui.onboarding.OnboardingScreen
import com.example.ui.theme.CadenceTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var database: CadenceDatabase
    private lateinit var repository: CadenceRepository
    private lateinit var blockingManager: AppBlockingManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, CadenceDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val prefs = UserPreferencesRepository(context.cadenceDataStore)
        val screenTimeRepo = ScreenTimeRepository(context)
        repository = CadenceRepository(database, prefs, screenTimeRepo)
        blockingManager = AppBlockingManager(context, database, prefs, screenTimeRepo)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun appNameResourceIsCadence() {
        assertEquals("Cadence", context.getString(R.string.app_name))
    }

    @Test
    fun protectedSystemPackagesAreNeverBlocked() {
        assertTrue(blockingManager.isProtectedSystemPackage("com.android.dialer"))
        assertTrue(blockingManager.isProtectedSystemPackage("com.android.emergency"))
        assertTrue(blockingManager.isProtectedSystemPackage("com.android.systemui"))
        assertTrue(blockingManager.isProtectedSystemPackage("com.android.settings"))
        assertTrue(blockingManager.isProtectedSystemPackage(context.packageName))
        assertFalse(blockingManager.isProtectedSystemPackage("com.instagram.android"))
    }

    @Test
    fun friendInviteLinkRoundTripsCleanly() {
        val profile = UserProfilePrefs(
            displayName = "Maya Lin",
            username = "mayalin",
            friendCode = "CAD-9142",
            dailyStudyTargetMinutes = 300,
        )
        val link = repository.buildShareableInviteLink(
            profile = profile,
            todayMinutes = 135,
            streakDays = 6,
            currentSubject = "Algorithms",
        )
        assertTrue(link.startsWith("cadence://invite/friend?data="))

        val parsed = repository.parseFriendInvite(link)
        assertNotNull(parsed)
        assertEquals("Maya Lin", parsed!!.displayName)
        assertEquals("mayalin", parsed.username)
        assertEquals("CAD-9142", parsed.friendCode)
        assertEquals(135, parsed.todayStudyMinutes)
        assertEquals(300, parsed.dailyTargetMinutes)
        assertEquals(6, parsed.streakDays)
        assertEquals("Algorithms", parsed.currentlyStudyingSubject)
    }

    private fun emptyScreenTimeSnapshot() = ScreenTimeSnapshot(
        hasUsagePermission = false,
        totalScreenTimeMinutes = 0,
        appUsages = emptyList(),
        hourlyDistribution = emptyList(),
        categoryBreakdown = emptyMap(),
        trendPoints = emptyList(),
        estimatedMinutesReclaimed = 0,
    )

    @Test
    fun analyticsAndDailySummaryComputeAccurately() {
        val today = CadenceRepository.todayDayKey()
        val yesterday = CadenceRepository.offsetDayKey(-1)
        val sessions = listOf(
            StudySessionEntity(
                id = "1",
                sessionName = "Binary Search Trees",
                subjectName = "Data Structures",
                subjectColorHex = 0xFF234B3AL,
                topic = "Trees",
                objective = "Solve 10 problems",
                plannedDurationMinutes = 45,
                actualDurationMinutes = 50,
                dayKey = today,
                startedAtEpochMs = System.currentTimeMillis() - 3_000_000L,
                endedAtEpochMs = System.currentTimeMillis(),
            ),
            StudySessionEntity(
                id = "2",
                sessionName = "Virtual Memory",
                subjectName = "Operating Systems",
                subjectColorHex = 0xFFC45C3AL,
                plannedDurationMinutes = 60,
                actualDurationMinutes = 60,
                dayKey = yesterday,
                startedAtEpochMs = System.currentTimeMillis() - 86_400_000L,
                endedAtEpochMs = System.currentTimeMillis() - 82_800_000L,
            ),
        )

        val analytics = repository.computeAnalytics(sessions, dailyTargetMinutes = 120, periodDays = 7)
        assertEquals(50, analytics.todayMinutes)
        assertEquals(110, analytics.weekMinutes)
        assertEquals(2, analytics.currentStreakDays)
        assertEquals(2, analytics.bestStreakDays)
        assertEquals(60, analytics.longestSessionMinutes)

        val summary = repository.buildDailySummary(
            dayKey = today,
            profile = UserProfilePrefs(dailyStudyTargetMinutes = 100),
            sessions = sessions,
            tasks = emptyList(),
            unlockLogs = emptyList(),
            screenTimeSnapshot = emptyScreenTimeSnapshot(),
        )
        assertEquals(50, summary.actualStudyMinutes)
        assertEquals(50, summary.completionPercent)
        assertEquals(-10, summary.deltaVsPreviousDayMinutes)
        assertTrue(summary.suggestionsForTomorrow.isNotEmpty())
    }

    @Test
    fun onboardingScreenRendersAndAdvances() {
        composeTestRule.setContent {
            CadenceTheme {
                OnboardingScreen(
                    installedApps = emptyList(),
                    screenTimeSnapshot = emptyScreenTimeSnapshot(),
                    onRefreshPermissions = {},
                    onComplete = { _, _, _, _, _, _, _, _, _, _, _, _ -> },
                )
            }
        }

        composeTestRule.onNodeWithText("CADENCE").assertIsDisplayed()
        composeTestRule.onNodeWithText("1 / 7").assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_next_button").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithText("2 / 7").assertIsDisplayed()
    }

    @Test
    fun todayDashboardRendersMetricsAndTriggersQuickStart() {
        var started = false
        val profile = UserProfilePrefs(
            onboardingCompleted = true,
            displayName = "Aria",
            dailyStudyTargetMinutes = 480,
        )
        val analytics = StudyAnalyticsSummary(
            todayMinutes = 225,
            weekMinutes = 600,
            monthMinutes = 1800,
            averageDailyMinutes = 200,
            totalCompletedSessions = 12,
            longestSessionMinutes = 60,
            currentStreakDays = 4,
            bestStreakDays = 7,
            targetCompletionRatePercent = 80,
            subjectMinutes = mapOf("Data Structures" to 225),
            dailyMinutesHistory = emptyList(),
            heatmapDays = emptyList(),
        )

        composeTestRule.setContent {
            CadenceTheme {
                TodayDashboardScreen(
                    profile = profile,
                    analytics = analytics,
                    todayBlocks = emptyList(),
                    pendingTasks = emptyList(),
                    screenTimeSnapshot = emptyScreenTimeSnapshot(),
                    timerState = PersistedTimerState(),
                    onQuickStartFocus = { started = true },
                    onStartBlock = {},
                    onStartTaskFocus = {},
                    onToggleTask = {},
                    onOpenPlanner = {},
                    onOpenAppBlocking = {},
                    onOpenDailySummary = {},
                    onOpenSettings = {},
                    onOpenTasksTab = {},
                )
            }
        }

        composeTestRule.onNodeWithText("4h 15m").assertIsDisplayed()
        composeTestRule.onNodeWithText("of 8h").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dashboard_quick_start_focus")
            .assertIsDisplayed()
            .performClick()
        assertTrue(started)
    }
}
