package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.TimerMode
import com.example.system.NotificationHelper
import com.example.ui.blocking.AppBlockingScreen
import com.example.ui.dashboard.TodayDashboardScreen
import com.example.ui.focus.FocusScreen
import com.example.ui.friends.FriendsScreen
import com.example.ui.insights.DailySummaryScreen
import com.example.ui.insights.InsightsScreen
import com.example.ui.onboarding.OnboardingScreen
import com.example.ui.planner.StudyPlannerScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.tasks.TasksScreen
import com.example.ui.theme.CadenceTheme
import kotlinx.serialization.Serializable

// Type-safe Navigation Compose routes
@Serializable object RouteToday
@Serializable object RouteFocus
@Serializable object RouteTasks
@Serializable object RouteInsights
@Serializable object RouteFriends
@Serializable object RoutePlanner
@Serializable object RouteAppBlocking
@Serializable object RouteDailySummary
@Serializable object RouteSettings

private data class TopLevelDestination(
    val route: Any,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val PrimaryDestinations = listOf(
    TopLevelDestination(RouteToday, "Today", Icons.Rounded.Today, Icons.Outlined.Today, "nav_today"),
    TopLevelDestination(RouteFocus, "Focus", Icons.Rounded.HourglassTop, Icons.Outlined.HourglassEmpty, "nav_focus"),
    TopLevelDestination(RouteTasks, "Tasks", Icons.Rounded.CheckCircle, Icons.Outlined.CheckCircle, "nav_tasks"),
    TopLevelDestination(RouteInsights, "Insights", Icons.Rounded.Insights, Icons.Outlined.Insights, "nav_insights"),
    TopLevelDestination(RouteFriends, "Friends", Icons.Rounded.Group, Icons.Outlined.Group, "nav_friends"),
)

@Composable
fun CadenceApp(
    viewModel: CadenceViewModel,
    initialNavHint: String? = null,
    incomingInviteUri: String? = null,
    onConsumeExternalEvents: () -> Unit = {},
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val appearance by viewModel.appearance.collectAsStateWithLifecycle()
    val blockingPrefs by viewModel.blockingPrefs.collectAsStateWithLifecycle()
    val notificationPrefs by viewModel.notificationPrefs.collectAsStateWithLifecycle()
    val privacyPrefs by viewModel.privacyPrefs.collectAsStateWithLifecycle()
    val timerState by viewModel.timerState.collectAsStateWithLifecycle()
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val todayBlocks by viewModel.todayBlocks.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val subtasks by viewModel.subtasks.collectAsStateWithLifecycle()
    val blockedRules by viewModel.blockedAppRules.collectAsStateWithLifecycle()
    val schedules by viewModel.blockingSchedules.collectAsStateWithLifecycle()
    val todayUnlocks by viewModel.todayUnlocks.collectAsStateWithLifecycle()
    val friends by viewModel.friends.collectAsStateWithLifecycle()
    val studyRooms by viewModel.studyRooms.collectAsStateWithLifecycle()
    val roomParticipants by viewModel.roomParticipants.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val screenTimePeriod by viewModel.screenTimePeriod.collectAsStateWithLifecycle()
    val studyPeriod by viewModel.studyHistoryPeriod.collectAsStateWithLifecycle()
    val screenTimeSnapshot by viewModel.screenTimeSnapshot.collectAsStateWithLifecycle()
    val isAccessibilityEnabled by viewModel.isAccessibilityEnabled.collectAsStateWithLifecycle()
    val analytics by viewModel.analyticsSummary.collectAsStateWithLifecycle()
    val dailySummary by viewModel.dailySummary.collectAsStateWithLifecycle()
    val pendingReflection by viewModel.pendingReflection.collectAsStateWithLifecycle()
    val uiMessage by viewModel.uiMessage.collectAsStateWithLifecycle()

    // Refresh real UsageStats & Accessibility status whenever user returns from Android Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshSystemState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { /* Handled gracefully whether granted or denied */ },
    )

    fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationHelper.hasNotificationPermission(context)
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    CadenceTheme(
        themeMode = appearance.themeMode,
        dynamicColor = appearance.dynamicColor,
    ) {
        if (!profile.onboardingCompleted) {
            OnboardingScreen(
                installedApps = installedApps,
                screenTimeSnapshot = screenTimeSnapshot,
                onRefreshPermissions = { viewModel.refreshSystemState() },
                onComplete = { name, goal, exam, examEpoch, subjNames, currScreen, targetScreen, dailyStudy, studyDur, breakDur, apps, withFriends ->
                    requestNotificationPermissionIfNeeded()
                    viewModel.completeOnboarding(
                        displayName = name,
                        prepGoalType = goal,
                        examName = exam,
                        examDateEpochMs = examEpoch,
                        subjectNames = subjNames,
                        currentScreenTimeMinutes = currScreen,
                        desiredScreenTimeLimitMinutes = targetScreen,
                        dailyStudyTargetMinutes = dailyStudy,
                        preferredStudyDurationMinutes = studyDur,
                        preferredBreakDurationMinutes = breakDur,
                        selectedDistractingApps = apps,
                        prefersStudyingWithFriends = withFriends,
                    )
                },
            )
            return@CadenceTheme
        }

        val navController = rememberNavController()
        val snackbarHostState = remember { SnackbarHostState() }
        var isFocusFullScreen by remember { mutableStateOf(false) }

        LaunchedEffect(uiMessage) {
            val msg = uiMessage ?: return@LaunchedEffect
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }

        LaunchedEffect(initialNavHint, incomingInviteUri) {
            if (!incomingInviteUri.isNullOrBlank()) {
                viewModel.addFriendFromCodeOrLink(incomingInviteUri)
                navController.navigate(RouteFriends) { launchSingleTop = true }
                onConsumeExternalEvents()
            } else if (initialNavHint == NotificationHelper.DEST_FOCUS) {
                navController.navigate(RouteFocus) { launchSingleTop = true }
                onConsumeExternalEvents()
            } else if (initialNavHint == NotificationHelper.DEST_SUMMARY) {
                navController.navigate(RouteDailySummary) { launchSingleTop = true }
                onConsumeExternalEvents()
            }
        }

        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentDestination = backStackEntry?.destination
        val isPrimaryRoute = PrimaryDestinations.any { dest ->
            currentDestination?.hasRoute(dest.route::class) == true
        }
        val showPrimaryChrome = isPrimaryRoute && !isFocusFullScreen

        fun navigateTopLevel(route: Any) {
            isFocusFullScreen = false
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (showPrimaryChrome && !useNavigationRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                        ) {
                            PrimaryDestinations.forEach { dest ->
                                val selected = currentDestination?.hasRoute(dest.route::class) == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label,
                                        )
                                    },
                                    label = { Text(dest.label) },
                                    modifier = Modifier.testTag(dest.testTag),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (showPrimaryChrome && useNavigationRail) {
                        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                            PrimaryDestinations.forEach { dest ->
                                val selected = currentDestination?.hasRoute(dest.route::class) == true
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label,
                                        )
                                    },
                                    label = { Text(dest.label) },
                                    modifier = Modifier.testTag(dest.testTag),
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = RouteToday,
                        modifier = Modifier.weight(1f),
                    ) {
                        composable<RouteToday> {
                            TodayDashboardScreen(
                                profile = profile,
                                analytics = analytics,
                                todayBlocks = todayBlocks,
                                pendingTasks = tasks.filter { !it.isCompleted },
                                screenTimeSnapshot = screenTimeSnapshot,
                                timerState = timerState,
                                onQuickStartFocus = {
                                    requestNotificationPermissionIfNeeded()
                                    if (!timerState.isActive) {
                                        val nextBlock = todayBlocks.firstOrNull { it.status == "PENDING" && !it.isBreak }
                                        if (nextBlock != null) {
                                            viewModel.startFocusFromBlock(nextBlock)
                                        } else {
                                            viewModel.startFocusSession()
                                        }
                                    }
                                    navigateTopLevel(RouteFocus)
                                },
                                onStartBlock = { block ->
                                    requestNotificationPermissionIfNeeded()
                                    viewModel.startFocusFromBlock(block)
                                    navigateTopLevel(RouteFocus)
                                },
                                onStartTaskFocus = { task ->
                                    requestNotificationPermissionIfNeeded()
                                    viewModel.startFocusFromTask(task)
                                    navigateTopLevel(RouteFocus)
                                },
                                onToggleTask = { viewModel.toggleTaskCompleted(it) },
                                onOpenPlanner = { navController.navigate(RoutePlanner) },
                                onOpenAppBlocking = { navController.navigate(RouteAppBlocking) },
                                onOpenDailySummary = { navController.navigate(RouteDailySummary) },
                                onOpenSettings = { navController.navigate(RouteSettings) },
                                onOpenTasksTab = { navigateTopLevel(RouteTasks) },
                            )
                        }

                        composable<RouteFocus> {
                            FocusScreen(
                                timerState = timerState,
                                subjects = subjects,
                                pendingReflection = pendingReflection,
                                isFullScreen = isFocusFullScreen,
                                onToggleFullScreen = { isFocusFullScreen = !isFocusFullScreen },
                                onConfigureBeforeStart = { name, subj, color, topic, obj, mins, mode, strict ->
                                    viewModel.configureTimerBeforeStart(
                                        sessionName = name,
                                        subjectName = subj,
                                        subjectColorHex = color,
                                        topic = topic,
                                        objective = obj,
                                        durationMinutes = mins,
                                        mode = mode,
                                        strictMode = strict,
                                    )
                                },
                                onStart = {
                                    requestNotificationPermissionIfNeeded()
                                    viewModel.startFocusSession()
                                },
                                onPause = { viewModel.pauseTimer() },
                                onResume = { viewModel.resumeTimer() },
                                onFinish = { viewModel.finishActiveSession(promptReflection = true) },
                                onStartBreak = { breakMins ->
                                    requestNotificationPermissionIfNeeded()
                                    viewModel.startFocusSession(
                                        sessionName = "Restorative Break",
                                        subjectName = "Break",
                                        subjectColorHex = 0xFF475B6BL,
                                        topic = "",
                                        objective = "Step away, stretch, and hydrate",
                                        durationMinutes = breakMins,
                                        mode = TimerMode.COUNTDOWN,
                                        isBreak = true,
                                        strictMode = false,
                                    )
                                },
                                onSelectVisualizer = { viewModel.setTimerVisualizer(it) },
                                onSelectMode = { viewModel.setTimerMode(it) },
                                onSelectAmbientSound = { viewModel.setAmbientSound(it) },
                                onToggleHaptics = { viewModel.toggleHaptics(it) },
                                onToggleStrictMode = { viewModel.toggleStrictMode(it) },
                                onSubmitReflection = { outcome, notes, completeTask ->
                                    viewModel.submitSessionReflection(outcome, notes, completeTask)
                                },
                                onDismissReflection = { viewModel.dismissSessionReflection() },
                            )
                        }

                        composable<RouteTasks> {
                            TasksScreen(
                                tasks = tasks,
                                subtasks = subtasks,
                                subjects = subjects,
                                onUpsertTask = { id, title, subj, color, due, prio, recur, mins, notes ->
                                    viewModel.upsertTask(id, title, subj, color, due, prio, recur, mins, notes)
                                },
                                onToggleTask = { viewModel.toggleTaskCompleted(it) },
                                onMoveTask = { id, up -> viewModel.moveTask(id, up) },
                                onDeleteTask = { viewModel.deleteTask(it) },
                                onAddSubtask = { taskId, title -> viewModel.addSubtask(taskId, title) },
                                onToggleSubtask = { viewModel.toggleSubtask(it) },
                                onDeleteSubtask = { viewModel.deleteSubtask(it) },
                                onStartFocusFromTask = { task ->
                                    requestNotificationPermissionIfNeeded()
                                    viewModel.startFocusFromTask(task)
                                    navigateTopLevel(RouteFocus)
                                },
                            )
                        }

                        composable<RouteInsights> {
                            InsightsScreen(
                                profile = profile,
                                analytics = analytics,
                                sessions = sessions,
                                subjects = subjects,
                                studyPeriod = studyPeriod,
                                screenTimePeriod = screenTimePeriod,
                                screenTimeSnapshot = screenTimeSnapshot,
                                onSelectStudyPeriod = { viewModel.setStudyHistoryPeriod(it) },
                                onSelectScreenTimePeriod = { viewModel.setScreenTimePeriod(it) },
                                onRefreshScreenTime = { viewModel.refreshSystemState() },
                                onOpenDailySummary = { navController.navigate(RouteDailySummary) },
                                onAddManualSession = { id, name, subj, color, topic, obj, mins, outcome, notes ->
                                    viewModel.addOrUpdateManualSession(
                                        existingId = id,
                                        sessionName = name,
                                        subjectName = subj,
                                        subjectColorHex = color,
                                        topic = topic,
                                        objective = obj,
                                        durationMinutes = mins,
                                        outcome = outcome,
                                        notes = notes,
                                    )
                                },
                                onDeleteSession = { viewModel.deleteSession(it) },
                            )
                        }

                        composable<RouteFriends> {
                            FriendsScreen(
                                profile = profile,
                                privacyPrefs = privacyPrefs,
                                analytics = analytics,
                                timerState = timerState,
                                friends = friends,
                                rooms = studyRooms,
                                participants = roomParticipants,
                                subjects = subjects,
                                onShareInviteLink = { viewModel.getShareableInviteLink() },
                                onAddFriend = { viewModel.addFriendFromCodeOrLink(it) },
                                onAcceptFriend = { viewModel.acceptFriend(it) },
                                onBlockFriend = { viewModel.blockFriend(it) },
                                onRemoveFriend = { viewModel.removeFriend(it) },
                                onUpdatePrivacy = { viewModel.updatePrivacyPrefs(it) },
                                onCreateRoom = { name, subj, mins -> viewModel.createStudyRoom(name, subj, mins) },
                                onJoinRoom = { code, name -> viewModel.joinStudyRoomByCode(code, name) },
                                onDeleteRoom = { viewModel.deleteStudyRoom(it) },
                                onStartRoomFocus = { room ->
                                    requestNotificationPermissionIfNeeded()
                                    viewModel.startFocusSession(
                                        sessionName = room.name,
                                        subjectName = room.subjectFocus,
                                        subjectColorHex = subjects.firstOrNull { it.name.equals(room.subjectFocus, true) }?.colorHex ?: 0xFF234B3AL,
                                        topic = "Study Room ${room.roomCode}",
                                        objective = "Collaborative focus session",
                                        durationMinutes = room.sessionMinutes,
                                        mode = TimerMode.COUNTDOWN,
                                        isBreak = false,
                                    )
                                    navigateTopLevel(RouteFocus)
                                },
                            )
                        }

                        composable<RoutePlanner> {
                            StudyPlannerScreen(
                                profile = profile,
                                subjects = subjects,
                                blocks = todayBlocks,
                                completedTodayMinutes = analytics.todayMinutes,
                                onBack = { navController.popBackStack() },
                                onAutoGenerate = { preset, studyMins, breakMins ->
                                    viewModel.autoGenerateTodayPlan(preset, studyMins, breakMins)
                                },
                                onAddManualBlock = { title, subj, color, topic, obj, mins, isBreak, start, notes ->
                                    viewModel.addManualPlannedBlock(title, subj, color, topic, obj, mins, isBreak, start, notes)
                                },
                                onStartBlock = { block ->
                                    requestNotificationPermissionIfNeeded()
                                    viewModel.startFocusFromBlock(block)
                                    navigateTopLevel(RouteFocus)
                                },
                                onAdjustDuration = { block, delta -> viewModel.adjustPlannedBlockDuration(block, delta) },
                                onSkipBlock = { viewModel.skipPlannedBlock(it) },
                                onMoveBlock = { from, to -> viewModel.movePlannedBlock(from, to) },
                                onDeleteBlock = { viewModel.deletePlannedBlock(it) },
                            )
                        }

                        composable<RouteAppBlocking> {
                            AppBlockingScreen(
                                installedApps = installedApps,
                                blockedRules = blockedRules,
                                schedules = schedules,
                                blockingPrefs = blockingPrefs,
                                todayUnlocks = todayUnlocks,
                                isAccessibilityEnabled = isAccessibilityEnabled,
                                hasUsagePermission = screenTimeSnapshot.hasUsagePermission,
                                onBack = { navController.popBackStack() },
                                onRefreshPermissions = { viewModel.refreshSystemState() },
                                onUpsertAppRule = { pkg, label, blockSess, limit, allow ->
                                    viewModel.upsertBlockedAppRule(pkg, label, blockSess, limit, allow)
                                },
                                onRemoveAppRule = { viewModel.removeBlockedAppRule(it) },
                                onAddSchedule = { name, start, end, days ->
                                    viewModel.addBlockingSchedule(name, start, end, days)
                                },
                                onToggleSchedule = { viewModel.toggleSchedule(it) },
                                onDeleteSchedule = { viewModel.deleteSchedule(it) },
                                onUpdateBlockingPrefs = { viewModel.updateBlockingPrefs(it) },
                            )
                        }

                        composable<RouteDailySummary> {
                            DailySummaryScreen(
                                summary = dailySummary,
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable<RouteSettings> {
                            SettingsScreen(
                                profile = profile,
                                appearance = appearance,
                                notificationPrefs = notificationPrefs,
                                subjects = subjects,
                                onBack = { navController.popBackStack() },
                                onUpdateProfile = { viewModel.updateProfile(it) },
                                onUpdateAppearance = { viewModel.updateAppearance(it) },
                                onUpdateNotifications = { viewModel.updateNotificationPrefs(it) },
                                onAddSubject = { name, color -> viewModel.addSubject(name, color) },
                                onDeleteSubject = { viewModel.deleteSubject(it) },
                                onExportJson = { viewModel.exportBackupJson() },
                                onImportJson = { viewModel.importBackupJson(it) },
                                onClearAllData = { viewModel.resetAllLocalData() },
                            )
                        }
                    }
                }
            }
        }
    }
}
