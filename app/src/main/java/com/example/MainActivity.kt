package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.example.system.NotificationHelper
import com.example.ui.CadenceApp
import com.example.ui.CadenceViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: CadenceViewModel by viewModels()

    private var navHint by mutableStateOf<String?>(null)
    private var incomingInviteUri by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            CadenceApp(
                viewModel = viewModel,
                initialNavHint = navHint,
                incomingInviteUri = incomingInviteUri,
                onConsumeExternalEvents = {
                    navHint = null
                    incomingInviteUri = null
                },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        intent.getStringExtra(NotificationHelper.EXTRA_NAV_DESTINATION)?.let { dest ->
            navHint = dest
        }
        val uriString = intent.dataString
        if (!uriString.isNullOrBlank() && uriString.startsWith("cadence://invite")) {
            incomingInviteUri = uriString
        }
    }
}
