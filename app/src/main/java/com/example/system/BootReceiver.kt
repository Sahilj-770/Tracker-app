package com.example.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.CadenceApplication
import com.example.timer.FocusTimerService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        val app = context.applicationContext as? CadenceApplication
        if (app == null) {
            pendingResult.finish()
            return
        }
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val timer = app.prefs.getTimerStateOnce()
                if (timer.isActive) {
                    FocusTimerService.syncService(context.applicationContext)
                }
                val notif = app.prefs.getNotificationPrefsOnce()
                CadenceWorkScheduler.scheduleDailySummary(
                    context.applicationContext,
                    notif.dailySummaryEnabled,
                    notif.dailySummaryHour,
                    notif.dailySummaryMinute,
                )
                CadenceWorkScheduler.scheduleWidgetRefresh(context.applicationContext)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
