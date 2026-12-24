package dev.turbomaid.data

import android.content.Context
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.statsDataStore by preferencesDataStore(name = "turbomaid_stats")

/** Persists the lifetime total of bytes cleaned by TurboMaid. */
class StatsStore(private val context: Context) {

    private val KEY_TOTAL = longPreferencesKey("total_cleaned_bytes")

    val totalCleaned: Flow<Long> = context.statsDataStore.data.map { prefs -> prefs[KEY_TOTAL] ?: 0L }

    suspend fun recordClean(bytes: Long) {
        if (bytes <= 0L) return
        context.statsDataStore.edit { prefs ->
            prefs[KEY_TOTAL] = (prefs[KEY_TOTAL] ?: 0L) + bytes
        }
    }
}
