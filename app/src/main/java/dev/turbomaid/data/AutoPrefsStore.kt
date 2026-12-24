package dev.turbomaid.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.autoDataStore by preferencesDataStore(name = "turbomaid_auto")

data class AutoPrefs(
    val enabled: Boolean,
    val thresholdPercent: Int,
    val lastRunAtMs: Long,
)

/** Persists auto-clean preferences: on/off switch, free-space threshold, last run stamp. */
class AutoPrefsStore(private val context: Context) {

    companion object {
        const val DEFAULT_THRESHOLD_PERCENT = 20
        const val MIN_THRESHOLD_PERCENT = 5
        const val MAX_THRESHOLD_PERCENT = 50
        private val KEY_ENABLED = booleanPreferencesKey("enabled")
        private val KEY_THRESHOLD = intPreferencesKey("threshold_percent")
        private val KEY_LAST_RUN = longPreferencesKey("last_run_at_ms")
    }

    val prefs: Flow<AutoPrefs> = context.autoDataStore.data.map { raw ->
        AutoPrefs(
            enabled = raw[KEY_ENABLED] ?: false,
            thresholdPercent = raw[KEY_THRESHOLD] ?: DEFAULT_THRESHOLD_PERCENT,
            lastRunAtMs = raw[KEY_LAST_RUN] ?: 0L,
        )
    }

    suspend fun setEnabled(enabled: Boolean) {
        context.autoDataStore.edit { it[KEY_ENABLED] = enabled }
    }

    suspend fun setThresholdPercent(percent: Int) {
        val clamped = percent.coerceIn(MIN_THRESHOLD_PERCENT, MAX_THRESHOLD_PERCENT)
        context.autoDataStore.edit { it[KEY_THRESHOLD] = clamped }
    }

    suspend fun markRan(atMs: Long) {
        context.autoDataStore.edit { it[KEY_LAST_RUN] = atMs }
    }
}
