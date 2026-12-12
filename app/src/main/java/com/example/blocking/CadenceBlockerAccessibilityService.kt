package com.example.blocking

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.example.CadenceApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Minimal-privilege AccessibilityService that observes ONLY window package changes
 * (canRetrieveWindowContent = false) to present Cadence's calm intervention screen
 * when a user-configured distracting app is opened during focus mode or after its daily limit.
 */
class CadenceBlockerAccessibilityService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var lastHandledPackage: String = ""
    private var lastHandledAtMs: Long = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString().orEmpty()
        if (pkg.isBlank()) return

        val now = System.currentTimeMillis()
        if (pkg == lastHandledPackage && now - lastHandledAtMs < 1500L) return

        val app = application as? CadenceApplication ?: return
        scope.launch {
            val decision = app.appBlockingManager.evaluatePackage(pkg)
            if (decision.shouldBlock) {
                lastHandledPackage = pkg
                lastHandledAtMs = System.currentTimeMillis()
                val intent = BlockingInterventionActivity.createIntent(applicationContext, decision).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
                startActivity(intent)
            }
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
