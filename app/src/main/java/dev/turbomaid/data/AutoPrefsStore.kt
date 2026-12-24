package dev.turbomaid.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.autoPrefsDataStore by preferencesDataStore(name = "turbomaid_auto")

/**
 * Settings for the scheduled auto-clean worker.
 */
class AutoPrefsStore(private val context: Context) {

    private object Keys {
        val ENABLED = booleanPreferencesKey("enabled")
        val THRESHOLD_PERCENT = intPreferencesKey("threshold_percent")
        val LAST_RUN_AT = longPreferencesKey("last_run_at")
    }

    companion object {
        const val DEFAULT_THRESHOLD_PERCENT = 20
    }

    val enabled: Flow<Boolean> = context.autoPrefsDataStore.data.map { it[Keys.ENABLED] ?: false }

    val thresholdPercent: Flow<Int> =
        context.autoPrefsDataStore.data.map { it[Keys.THRESHOLD_PERCENT] ?: DEFAULT_THRESHOLD_PERCENT }

    val lastRunAt: Flow<Long> = context.autoPrefsDataStore.data.map { it[Keys.LAST_RUN_AT] ?: 0L }

    suspend fun setEnabled(value: Boolean) {
        context.autoPrefsDataStore.edit { it[Keys.ENABLED] = value }
    }

    suspend fun setThresholdPercent(value: Int) {
        context.autoPrefsDataStore.edit { it[Keys.THRESHOLD_PERCENT] = value.coerceIn(5, 50) }
    }

    suspend fun setLastRunAt(value: Long) {
        context.autoPrefsDataStore.edit { it[Keys.LAST_RUN_AT] = value }
    }

    suspend fun enabledNow(): Boolean = enabled.first()
    suspend fun thresholdNow(): Int = thresholdPercent.first()
    suspend fun lastRunAtNow(): Long = lastRunAt.first()
}
