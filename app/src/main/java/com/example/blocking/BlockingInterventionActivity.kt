package com.example.blocking

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.CadenceApplication
import com.example.MainActivity
import com.example.data.local.AppearancePrefs
import com.example.ui.components.CadenceHairlineDivider
import com.example.ui.theme.CadenceMetricMono
import com.example.ui.theme.CadenceTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class BlockingInterventionActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as CadenceApplication
        val packageName = intent.getStringExtra(EXTRA_PACKAGE_NAME).orEmpty()
        val appLabel = intent.getStringExtra(EXTRA_APP_LABEL).orEmpty().ifBlank { "Distracting App" }
        val reasonTitle = intent.getStringExtra(EXTRA_REASON_TITLE).orEmpty().ifBlank { "Focus shield active" }
        val subtitle = intent.getStringExtra(EXTRA_SUBTITLE).orEmpty()
        val objective = intent.getStringExtra(EXTRA_OBJECTIVE).orEmpty()
        val remainingSessionMins = intent.getIntExtra(EXTRA_REMAINING_SESSION_MINS, 0)
        val dailyLimitMins = intent.getIntExtra(EXTRA_DAILY_LIMIT_MINS, 0)
        val usedTodayMins = intent.getIntExtra(EXTRA_USED_TODAY_MINS, 0)
        val unlocksRemaining = intent.getIntExtra(EXTRA_UNLOCKS_REMAINING, 0)
        val unlockDurationMins = intent.getIntExtra(EXTRA_UNLOCK_DURATION_MINS, 5)
        val waitSeconds = intent.getIntExtra(EXTRA_WAIT_SECONDS, 15)
        val isPreview = intent.getBooleanExtra(EXTRA_IS_PREVIEW, false)

        setContent {
            val appearance by app.prefs.appearanceFlow.collectAsStateWithLifecycle(initialValue = AppearancePrefs())
            CadenceTheme(themeMode = appearance.themeMode, dynamicColor = appearance.dynamicColor) {
                BlockingInterventionScreen(
                    packageName = packageName,
                    appLabel = appLabel,
                    reasonTitle = reasonTitle,
                    encouragingSubtitle = subtitle,
                    currentObjective = objective,
                    remainingSessionMinutes = remainingSessionMins,
                    dailyLimitMinutes = dailyLimitMins,
                    usedTodayMinutes = usedTodayMins,
                    unlocksRemaining = unlocksRemaining,
                    unlockDurationMinutes = unlockDurationMins,
                    waitSeconds = waitSeconds,
                    onReturnToStudying = {
                        val backIntent = Intent(this, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        }
                        startActivity(backIntent)
                        finish()
                    },
                    onConfirmEmergencyUnlock = { reason ->
                        if (!isPreview && packageName.isNotBlank()) {
                            app.repository.recordEmergencyUnlock(
                                packageName = packageName,
                                appLabel = appLabel,
                                durationMinutes = unlockDurationMins,
                                reason = reason,
                            )
                        }
                        finish()
                    },
                )
            }
        }
    }

    companion object {
        private const val EXTRA_PACKAGE_NAME = "pkg"
        private const val EXTRA_APP_LABEL = "label"
        private const val EXTRA_REASON_TITLE = "reason"
        private const val EXTRA_SUBTITLE = "subtitle"
        private const val EXTRA_OBJECTIVE = "objective"
        private const val EXTRA_REMAINING_SESSION_MINS = "rem_mins"
        private const val EXTRA_DAILY_LIMIT_MINS = "limit_mins"
        private const val EXTRA_USED_TODAY_MINS = "used_mins"
        private const val EXTRA_UNLOCKS_REMAINING = "unlocks_rem"
        private const val EXTRA_UNLOCK_DURATION_MINS = "unlock_dur"
        private const val EXTRA_WAIT_SECONDS = "wait_secs"
        private const val EXTRA_IS_PREVIEW = "is_preview"

        fun createIntent(context: Context, decision: BlockDecision, isPreview: Boolean = false): Intent {
            return Intent(context, BlockingInterventionActivity::class.java).apply {
                putExtra(EXTRA_PACKAGE_NAME, decision.packageName)
                putExtra(EXTRA_APP_LABEL, decision.appLabel)
                putExtra(EXTRA_REASON_TITLE, decision.reasonTitle)
                putExtra(EXTRA_SUBTITLE, decision.encouragingSubtitle)
                putExtra(EXTRA_OBJECTIVE, decision.currentObjective)
                putExtra(EXTRA_REMAINING_SESSION_MINS, decision.remainingSessionMinutes)
                putExtra(EXTRA_DAILY_LIMIT_MINS, decision.dailyLimitMinutes)
                putExtra(EXTRA_USED_TODAY_MINS, decision.usedTodayMinutes)
                putExtra(EXTRA_UNLOCKS_REMAINING, decision.emergencyUnlocksRemaining)
                putExtra(EXTRA_UNLOCK_DURATION_MINS, decision.emergencyDurationMinutes)
                putExtra(EXTRA_WAIT_SECONDS, decision.emergencyWaitSeconds)
                putExtra(EXTRA_IS_PREVIEW, isPreview)
            }
        }
    }
}

@Composable
private fun BlockingInterventionScreen(
    packageName: String,
    appLabel: String,
    reasonTitle: String,
    encouragingSubtitle: String,
    currentObjective: String,
    remainingSessionMinutes: Int,
    dailyLimitMinutes: Int,
    usedTodayMinutes: Int,
    unlocksRemaining: Int,
    unlockDurationMinutes: Int,
    waitSeconds: Int,
    onReturnToStudying: () -> Unit,
    onConfirmEmergencyUnlock: suspend (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showEmergencyFlow by remember { mutableStateOf(false) }
    var countdownSecs by remember { mutableIntStateOf(waitSeconds) }
    var reason by remember { mutableStateOf("") }

    val appIconBitmap = remember(packageName) {
        if (packageName.isBlank()) null else loadAppIconBitmap(context, packageName)
    }

    LaunchedEffect(showEmergencyFlow) {
        if (showEmergencyFlow) {
            countdownSecs = waitSeconds
            while (countdownSecs > 0) {
                delay(1000L)
                countdownSecs--
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier.widthIn(max = 460.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Blocked app icon or hourglass symbol
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.size(72.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (appIconBitmap != null) {
                            Image(
                                bitmap = appIconBitmap.asImageBitmap(),
                                contentDescription = appLabel,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.HourglassTop,
                                contentDescription = appLabel,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    }
                }

                Text(
                    text = appLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Text(
                    text = reasonTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )

                Text(
                    text = encouragingSubtitle.ifBlank {
                        "Take a quiet breath and return to what matters right now."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                CadenceHairlineDivider(Modifier.padding(vertical = 4.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (remainingSessionMinutes > 0) {
                        Text(
                            text = "${remainingSessionMinutes}m remaining",
                            style = CadenceMetricMono,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    } else if (dailyLimitMinutes > 0) {
                        Text(
                            text = "${usedTodayMinutes}m / ${dailyLimitMinutes}m daily allowance",
                            style = CadenceMetricMono,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    if (currentObjective.isNotBlank()) {
                        Text(
                            text = currentObjective,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                Button(
                    onClick = onReturnToStudying,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("return_to_studying_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(
                        text = "Return to studying",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                if (unlocksRemaining > 0) {
                    if (!showEmergencyFlow) {
                        TextButton(
                            onClick = { showEmergencyFlow = true },
                            modifier = Modifier.testTag("emergency_unlock_trigger"),
                        ) {
                            Text(
                                text = "Emergency access ($unlocksRemaining left today)",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    AnimatedVisibility(visible = showEmergencyFlow) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = "Temporary $unlockDurationMinutes-minute access",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            OutlinedTextField(
                                value = reason,
                                onValueChange = { reason = it },
                                label = { Text("Optional reason") },
                                placeholder = { Text("e.g. Checking class update") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedButton(
                                onClick = {
                                    scope.launch { onConfirmEmergencyUnlock(reason) }
                                },
                                enabled = countdownSecs == 0,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("confirm_emergency_unlock_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text(
                                    text = if (countdownSecs > 0) {
                                        "Wait ${countdownSecs}s to unlock"
                                    } else {
                                        "Allow for $unlockDurationMinutes min"
                                    },
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = "No emergency unlocks remaining today",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private fun loadAppIconBitmap(context: Context, packageName: String): Bitmap? {
    return try {
        val drawable: Drawable = context.packageManager.getApplicationIcon(packageName)
        val width = drawable.intrinsicWidth.coerceIn(48, 128)
        val height = drawable.intrinsicHeight.coerceIn(48, 128)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        bitmap
    } catch (_: Exception) {
        null
    }
}
