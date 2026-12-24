package dev.turbomaid

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import dev.turbomaid.di.AppContainer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class TurboMaidApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        createNotificationChannel()
        // Re-arm the periodic auto-clean job when the process starts, but only
        // if the user actually turned the feature on.
        container.appScope.launch {
            val prefs = container.autoPrefsStore.prefs.first()
            if (prefs.enabled) {
                container.automationScheduler.schedule()
            }
        }
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_AUTO_CLEAN,
            getString(R.string.channel_auto_clean_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_AUTO_CLEAN = "turbomaid_auto_clean"
    }
}
