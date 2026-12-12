package org.southtyrol.transit

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import org.southtyrol.transit.work.BackgroundWork
import org.southtyrol.transit.work.Notifications
import javax.inject.Inject
import kotlinx.coroutines.launch

@HiltAndroidApp
class TransitApplication : Application(), Configuration.Provider {
    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var backgroundWork: dagger.Lazy<BackgroundWork>
    @Inject lateinit var settings: dagger.Lazy<org.southtyrol.transit.data.SettingsRepository>
    @Inject lateinit var scheduleStore: dagger.Lazy<org.southtyrol.transit.data.ScheduleStore>
    @Inject lateinit var userDao: dagger.Lazy<org.southtyrol.transit.data.UserDao>
    @Inject lateinit var efa: dagger.Lazy<org.southtyrol.transit.data.EfaClient>

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        Notifications.createChannels(this)
        org.southtyrol.transit.di.AppLanguage.dropLadin()
        // Registering the periodic sync replaces its constraints, so it must use the saved mobile-data
        // choice; reading settings is a suspend call, hence off the main thread. The one-off initial sync
        // is only for installs that have no timetable yet.
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO).launch {
            // First, so an update never leaves two launcher entries for longer than needed; off the main
            // thread, since every icon check is a call into the package manager.
            org.southtyrol.transit.ui.AppIcons.reconcile(this@TransitApplication)
            syncBackupState()
            val store = scheduleStore.get()
            backgroundWork.get().scheduleTimetableRefresh(
                allowMetered = settings.get().current().scheduleOnMetered,
                initialSync = store.activeName() == null,
            )
            // A timetable imported before the German-name fill existed (or while offline) gets it now;
            // once done for a timetable this is a single meta lookup.
            runCatching { store.fillStopNames { efa.get().regionStopNames("de") } }
        }
    }

    /**
     * After a restore: drop what the backup must not bring back and re-apply the launcher icon, which
     * Android does not restore. Otherwise record the current icon in the settings so the next backup
     * carries it.
     */
    private suspend fun syncBackupState() {
        val prefs = settings.get()
        val marker = org.southtyrol.transit.data.RestoreCleanup.marker(noBackupFilesDir)
        if (marker.exists()) {
            org.southtyrol.transit.data.RestoreCleanup.apply(prefs, userDao.get())
            val icon = org.southtyrol.transit.ui.AppIcon.entries.firstOrNull { it.name == prefs.current().appIcon }
            if (icon != null && icon != org.southtyrol.transit.ui.AppIcons.current(this)) org.southtyrol.transit.ui.AppIcons.set(this, icon)
            marker.delete()
        } else {
            val icon = org.southtyrol.transit.ui.AppIcons.current(this).name
            if (prefs.current().appIcon != icon) prefs.setAppIcon(icon)
        }
    }
}
