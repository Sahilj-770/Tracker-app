package com.example

import android.app.Application
import androidx.work.Configuration
import com.example.blocking.AppBlockingManager
import com.example.data.local.CadenceDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.cadenceDataStore
import com.example.data.repository.CadenceRepository
import com.example.data.repository.ScreenTimeRepository
import com.example.system.CadenceWorkScheduler
import com.example.system.NotificationHelper
import com.example.timer.AmbientSoundEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class CadenceApplication : Application(), Configuration.Provider {

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().build()

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: CadenceDatabase by lazy { CadenceDatabase.getInstance(this) }
    val prefs: UserPreferencesRepository by lazy { UserPreferencesRepository(cadenceDataStore) }
    val screenTimeRepository: ScreenTimeRepository by lazy { ScreenTimeRepository(this) }
    val repository: CadenceRepository by lazy {
        CadenceRepository(
            database = database,
            prefs = prefs,
            screenTimeRepository = screenTimeRepository,
        )
    }
    val appBlockingManager: AppBlockingManager by lazy {
        AppBlockingManager(
            context = this,
            database = database,
            prefs = prefs,
            screenTimeRepository = screenTimeRepository,
        )
    }
    val ambientSoundEngine: AmbientSoundEngine by lazy { AmbientSoundEngine() }

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createChannels(this)
        CadenceWorkScheduler.scheduleWidgetRefresh(this)
        appScope.launch {
            val notif = prefs.getNotificationPrefsOnce()
            CadenceWorkScheduler.scheduleDailySummary(
                this@CadenceApplication,
                notif.dailySummaryEnabled,
                notif.dailySummaryHour,
                notif.dailySummaryMinute,
            )
        }
    }
}
