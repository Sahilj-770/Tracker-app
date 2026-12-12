package com.example.ui.friends

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AnalyticsPeriod
import com.example.data.local.FriendEntity
import com.example.data.local.LeaderboardMetric
import com.example.data.local.PersistedTimerState
import com.example.data.local.PrivacyPrefs
import com.example.data.local.RoomParticipantEntity
import com.example.data.local.StudyRoomEntity
import com.example.data.local.SubjectEntity
import com.example.data.local.UserProfilePrefs
import com.example.data.repository.StudyAnalyticsSummary
import com.example.ui.components.CadenceEmptyState
import com.example.ui.components.CadenceHairlineDivider
import com.example.ui.components.CadenceSectionHeader
import com.example.ui.components.formatMinutesReadable
import com.example.ui.theme.CadenceMetricMono

private data class LeaderboardRow(
    val id: String,
    val displayName: String,
    val username: String,
    val isMe: Boolean,
    val minutes: Int,
    val consistencyScore: Int,
    val targetPercent: Int,
    val sessionsCount: Int,
    val streakDays: Int,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FriendsScreen(
    profile: UserProfilePrefs,
    privacyPrefs: PrivacyPrefs,
    analytics: StudyAnalyticsSummary,
    timerState: PersistedTimerState,
    friends: List<FriendEntity>,
    rooms: List<StudyRoomEntity>,
    participants: List<RoomParticipantEntity>,
    subjects: List<SubjectEntity>,
    onShareInviteLink: () -> String,
    onAddFriend: (String) -> Unit,
    onAcceptFriend: (FriendEntity) -> Unit,
    onBlockFriend: (FriendEntity) -> Unit,
    onRemoveFriend: (String) -> Unit,
    onUpdatePrivacy: (PrivacyPrefs) -> Unit,
    onCreateRoom: (String, String, Int) -> Unit,
    onJoinRoom: (String, String) -> Unit,
    onDeleteRoom: (String) -> Unit,
    onStartRoomFocus: (StudyRoomEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Friends, 1=Leaderboard, 2=Study Rooms
    var leaderboardPeriod by remember { mutableStateOf(AnalyticsPeriod.WEEK) }
    var leaderboardMetric by remember { mutableStateOf(LeaderboardMetric.CONSISTENCY) }

    var showAddFriendDialog by remember { mutableStateOf(false) }
    var showCreateRoomDialog by remember { mutableStateOf(false) }
    var showJoinRoomDialog by remember { mutableStateOf(false) }

    val activeFriends = remember(friends) { friends.filter { it.status == "ACCEPTED" } }
    val pendingFriends = remember(friends) { friends.filter { it.status.startsWith("PENDING") } }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("Friends & Study Rooms", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            text = "@${profile.username} · Code ${profile.friendCode}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = {
                            val link = onShareInviteLink()
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "Study with me on Cadence! Use my code ${profile.friendCode} or open: $link",
                                )
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share Cadence Invite"))
                        },
                        modifier = Modifier.testTag("friends_share_invite_button"),
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share friend invite")
                    }
                }
                Spacer(Modifier.height(12.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf("Friends", "Leaderboard", "Rooms").forEachIndexed { idx, label ->
                        SegmentedButton(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            shape = SegmentedButtonDefaults.itemShape(idx, 3),
                            label = { Text(label) },
                        )
                    }
                }
            }

            when (selectedTab) {
                0 -> {
                    // Live status banner (if user opted in & currently studying)
                    if (privacyPrefs.shareLiveStudyStatus && timerState.isRunning && !timerState.isBreak) {
                        item {
                            val remMins = ((timerState.computeRemainingMs() + 59_999L) / 60_000L).toInt()
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "Live status: Currently studying ${timerState.subjectName}" +
                                        if (remMins > 0) " — $remMins minutes remaining" else "",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(14.dp),
                                )
                            }
                        }
                    }

                    // Add friend + Share invite row
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = { showAddFriendDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("friends_add_button"),
                            ) {
                                Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Add Friend")
                            }
                            OutlinedButton(
                                onClick = {
                                    val link = onShareInviteLink()
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "Join my study circle on Cadence (${profile.friendCode}): $link",
                                        )
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "Invite a study friend"))
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Share Code")
                            }
                        }
                    }

                    // Pending Requests
                    if (pendingFriends.isNotEmpty()) {
                        item {
                            CadenceSectionHeader(title = "Pending Requests (${pendingFriends.size})")
                        }
                        items(pendingFriends, key = { it.id }) { req ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(req.displayName, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "@${req.username} · ${req.friendCode}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Row {
                                        IconButton(onClick = { onAcceptFriend(req) }) {
                                            Icon(Icons.Rounded.Check, contentDescription = "Accept", tint = MaterialTheme.colorScheme.primary)
                                        }
                                        IconButton(onClick = { onRemoveFriend(req.id) }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Dismiss")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Connected Friends List
                    item {
                        CadenceSectionHeader(title = "Study Circle (${activeFriends.size})")
                    }

                    if (activeFriends.isEmpty()) {
                        item {
                            CadenceEmptyState(
                                icon = Icons.Rounded.Groups,
                                title = "No friends connected yet",
                                message = "Share your Cadence code (${profile.friendCode}) or paste a friend's invite link to exchange study progress without ever sharing private notes or app usage.",
                                actionLabel = "Add a study partner",
                                onAction = { showAddFriendDialog = true },
                            )
                        }
                    } else {
                        items(activeFriends, key = { it.id }) { friend ->
                            val targetPct = ((friend.todayStudyMinutes * 100f) / friend.dailyTargetMinutes.coerceAtLeast(15)).toInt().coerceIn(0, 100)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(friend.displayName, style = MaterialTheme.typography.titleMedium)
                                        val live = if (friend.shareLiveStatus && friend.currentlyStudyingSubject.isNotBlank()) {
                                            "Studying ${friend.currentlyStudyingSubject}" +
                                                if (friend.activeRemainingMinutes > 0) " — ${friend.activeRemainingMinutes}m left" else ""
                                        } else {
                                            "@${friend.username} · ${friend.streakDays}d streak"
                                        }
                                        Text(
                                            text = live,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (friend.currentlyStudyingSubject.isNotBlank()) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = formatMinutesReadable(friend.todayStudyMinutes),
                                            style = CadenceMetricMono,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        IconButton(onClick = { onBlockFriend(friend) }) {
                                            Icon(Icons.Rounded.Block, contentDescription = "Block ${friend.displayName}", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { onRemoveFriend(friend.id) }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove ${friend.displayName}", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                                LinearProgressIndicator(
                                    progress = { targetPct / 100f },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                )
                                CadenceHairlineDivider(Modifier.padding(top = 6.dp))
                            }
                        }
                    }

                    // Granular Privacy Controls
                    item {
                        CadenceSectionHeader(title = "Sharing & Privacy")
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "Private app usage statistics and personal study notes are never shared.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                PrivacyToggleRow("Share live study status", privacyPrefs.shareLiveStudyStatus) {
                                    onUpdatePrivacy(privacyPrefs.copy(shareLiveStudyStatus = it))
                                }
                                PrivacyToggleRow("Share today's study time", privacyPrefs.shareTodayStudyTime) {
                                    onUpdatePrivacy(privacyPrefs.copy(shareTodayStudyTime = it))
                                }
                                PrivacyToggleRow("Share study streak", privacyPrefs.shareStudyStreak) {
                                    onUpdatePrivacy(privacyPrefs.copy(shareStudyStreak = it))
                                }
                                PrivacyToggleRow("Share current subject", privacyPrefs.shareCurrentSubject) {
                                    onUpdatePrivacy(privacyPrefs.copy(shareCurrentSubject = it))
                                }
                            }
                        }
                    }
                }

                1 -> {
                    // --- HEALTHY CONSISTENCY LEADERBOARD ---
                    item {
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            AnalyticsPeriod.entries.forEachIndexed { idx, p ->
                                SegmentedButton(
                                    selected = leaderboardPeriod == p,
                                    onClick = { leaderboardPeriod = p },
                                    shape = SegmentedButtonDefaults.itemShape(idx, AnalyticsPeriod.entries.size),
                                    label = { Text(p.label) },
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            LeaderboardMetric.entries.forEach { metric ->
                                FilterChip(
                                    selected = leaderboardMetric == metric,
                                    onClick = { leaderboardMetric = metric },
                                    label = { Text(metric.label) },
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Consistency rankings reward steady daily habits and cap single-day credit at 12 hours to discourage burnout.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    val myMinutes = when (leaderboardPeriod) {
                        AnalyticsPeriod.DAY -> analytics.todayMinutes.coerceAtMost(720)
                        AnalyticsPeriod.WEEK -> analytics.weekMinutes.coerceAtMost(720 * 7)
                        AnalyticsPeriod.MONTH -> analytics.monthMinutes.coerceAtMost(720 * 30)
                    }
                    val myTargetPct = ((analytics.todayMinutes * 100f) / profile.dailyStudyTargetMinutes.coerceAtLeast(15)).toInt().coerceIn(0, 100)
                    val myConsistency = ((analytics.targetCompletionRatePercent * 0.6f) + (analytics.currentStreakDays.coerceAtMost(14) * 3f)).toInt().coerceIn(0, 100)

                    val rows = (listOf(
                        LeaderboardRow(
                            id = "me",
                            displayName = "${profile.displayName} (You)",
                            username = profile.username,
                            isMe = true,
                            minutes = myMinutes,
                            consistencyScore = myConsistency,
                            targetPercent = myTargetPct,
                            sessionsCount = analytics.totalCompletedSessions,
                            streakDays = analytics.currentStreakDays,
                        ),
                    ) + activeFriends.map { f ->
                        val mins = when (leaderboardPeriod) {
                            AnalyticsPeriod.DAY -> f.todayStudyMinutes.coerceAtMost(720)
                            AnalyticsPeriod.WEEK -> f.weeklyStudyMinutes.coerceAtMost(720 * 7)
                            AnalyticsPeriod.MONTH -> f.monthlyStudyMinutes.coerceAtMost(720 * 30)
                        }
                        LeaderboardRow(
                            id = f.id,
                            displayName = f.displayName,
                            username = f.username,
                            isMe = false,
                            minutes = mins,
                            consistencyScore = f.consistencyScore.coerceIn(0, 100),
                            targetPercent = ((f.todayStudyMinutes * 100f) / f.dailyTargetMinutes.coerceAtLeast(15)).toInt().coerceIn(0, 100),
                            sessionsCount = f.completedSessionsWeek,
                            streakDays = f.streakDays,
                        )
                    }).sortedByDescending { row ->
                        when (leaderboardMetric) {
                            LeaderboardMetric.CONSISTENCY -> row.consistencyScore
                            LeaderboardMetric.STUDY_TIME -> row.minutes
                            LeaderboardMetric.TARGET_RATE -> row.targetPercent
                            LeaderboardMetric.SESSIONS -> row.sessionsCount
                        }
                    }

                    itemsIndexed(rows, key = { _, r -> r.id }) { rank, row ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (row.isMe) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "#${rank + 1}",
                                    style = CadenceMetricMono,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.width(34.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(row.displayName, style = MaterialTheme.typography.titleMedium)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Rounded.LocalFireDepartment,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "${row.streakDays}d streak · ${row.targetPercent}% daily target",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Text(
                                    text = when (leaderboardMetric) {
                                        LeaderboardMetric.CONSISTENCY -> "${row.consistencyScore} pts"
                                        LeaderboardMetric.STUDY_TIME -> formatMinutesReadable(row.minutes)
                                        LeaderboardMetric.TARGET_RATE -> "${row.targetPercent}%"
                                        LeaderboardMetric.SESSIONS -> "${row.sessionsCount}"
                                    },
                                    style = CadenceMetricMono,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

                2 -> {
                    // --- COLLABORATIVE STUDY ROOMS ---
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = { showCreateRoomDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("create_study_room_button"),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Create Room")
                            }
                            OutlinedButton(
                                onClick = { showJoinRoomDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Join by Code")
                            }
                        }
                    }

                    if (rooms.isEmpty()) {
                        item {
                            CadenceEmptyState(
                                icon = Icons.Rounded.Groups,
                                title = "No active study rooms",
                                message = "Create a private study room with a shareable room code so friends can start a focus block together.",
                                actionLabel = "Create Study Room",
                                onAction = { showCreateRoomDialog = true },
                            )
                        }
                    } else {
                        items(rooms, key = { it.id }) { room ->
                            val members = participants.filter { it.roomId == room.id }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = room.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "${room.subjectFocus} · ${room.sessionMinutes}m · Code ${room.roomCode}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(
                                                        Intent.EXTRA_TEXT,
                                                        "Join my Cadence study room \"${room.name}\" (${room.sessionMinutes}m ${room.subjectFocus}). Room code: ${room.roomCode}",
                                                    )
                                                }
                                                context.startActivity(Intent.createChooser(shareIntent, "Share Study Room"))
                                            },
                                        ) {
                                            Icon(Icons.Rounded.Share, contentDescription = "Share room code")
                                        }
                                        IconButton(onClick = { onDeleteRoom(room.id) }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Leave room")
                                        }
                                    }

                                    if (members.isNotEmpty()) {
                                        CadenceHairlineDivider()
                                        members.forEach { member ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Text(member.displayName, style = MaterialTheme.typography.bodyMedium)
                                                Text(
                                                    "${member.currentSubject} · ${formatMinutesReadable(member.focusedMinutes)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                        }
                                    }

                                    Button(
                                        onClick = { onStartRoomFocus(room) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Start ${room.sessionMinutes}m Group Focus")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(20.dp)) }
        }
    }

    if (showAddFriendDialog) {
        var input by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddFriendDialog = false },
            title = { Text("Add Study Friend") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Enter a friend's username, Cadence code (e.g. CAD-4821), or paste a shared Cadence invite link.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        label = { Text("Username, code, or invite link") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddFriend(input)
                        showAddFriendDialog = false
                    },
                ) { Text("Connect") }
            },
            dismissButton = {
                TextButton(onClick = { showAddFriendDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showCreateRoomDialog) {
        var name by remember { mutableStateOf("") }
        var subject by remember { mutableStateOf(subjects.firstOrNull()?.name ?: "Deep Focus") }
        var mins by remember { mutableStateOf("45") }
        AlertDialog(
            onDismissRequest = { showCreateRoomDialog = false },
            title = { Text("Create Study Room") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Room name") },
                        placeholder = { Text("e.g. Evening Calculus Quiet Room") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = subject,
                        onValueChange = { subject = it },
                        label = { Text("Subject focus") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = mins,
                        onValueChange = { if (it.all(Char::isDigit) && it.length <= 3) mins = it },
                        label = { Text("Session duration (minutes)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateRoom(name, subject, (mins.toIntOrNull() ?: 45).coerceIn(15, 180))
                        showCreateRoomDialog = false
                    },
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateRoomDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showJoinRoomDialog) {
        var code by remember { mutableStateOf("") }
        var label by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showJoinRoomDialog = false },
            title = { Text("Join Study Room") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it },
                        label = { Text("Room code") },
                        placeholder = { Text("e.g. RM-4F9A") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it },
                        label = { Text("Room name (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onJoinRoom(code, label)
                        showJoinRoomDialog = false
                    },
                ) { Text("Join") }
            },
            dismissButton = {
                TextButton(onClick = { showJoinRoomDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun PrivacyToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
