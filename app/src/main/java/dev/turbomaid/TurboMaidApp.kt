package dev.turbomaid

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import dev.turbomaid.di.AppContainer
import dev.turbomaid.work.AutomationScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class TurboMaidApp : Application() {

    lateinit var container: AppContainer
        private set

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        createNotificationChannel()
        appScope.launch {
            if (container.autoPrefsStore.enabledNow()) {
                AutomationScheduler.schedule(this@TurboMaidApp)
            }
        }
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_AUTO_CLEAN,
            "Auto-clean",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Results of scheduled automatic cleaning"
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_AUTO_CLEAN = "turbomaid_auto_clean"
    }
}
