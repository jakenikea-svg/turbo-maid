package dev.turbomaid.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.statsDataStore by preferencesDataStore(name = "turbomaid_stats")

/**
 * Persistent usage statistics shown on the home screen.
 */
class StatsStore(private val context: Context) {

    data class CleanRecord(val bytesFreed: Long, val at: Long)

    private object Keys {
        val LAST_CLEAN_BYTES = longPreferencesKey("last_clean_bytes")
        val LAST_CLEAN_AT = longPreferencesKey("last_clean_at")
        val TOTAL_CLEANED_BYTES = longPreferencesKey("total_cleaned_bytes")
        val LAST_SCAN_TOTAL = longPreferencesKey("last_scan_total")
    }

    val lastClean: Flow<CleanRecord?> = context.statsDataStore.data.map { prefs ->
        val bytes = prefs[Keys.LAST_CLEAN_BYTES] ?: 0L
        val at = prefs[Keys.LAST_CLEAN_AT] ?: 0L
        if (at > 0L) CleanRecord(bytes, at) else null
    }

    val totalCleaned: Flow<Long> = context.statsDataStore.data.map { it[Keys.TOTAL_CLEANED_BYTES] ?: 0L }

    val lastScanTotal: Flow<Long> = context.statsDataStore.data.map { it[Keys.LAST_SCAN_TOTAL] ?: 0L }

    suspend fun recordClean(bytesFreed: Long, at: Long = System.currentTimeMillis()) {
        if (bytesFreed <= 0) return
        context.statsDataStore.edit { prefs ->
            prefs[Keys.LAST_CLEAN_BYTES] = bytesFreed
            prefs[Keys.LAST_CLEAN_AT] = at
            prefs[Keys.TOTAL_CLEANED_BYTES] = (prefs[Keys.TOTAL_CLEANED_BYTES] ?: 0L) + bytesFreed
        }
    }

    suspend fun recordScan(totalBytes: Long) {
        context.statsDataStore.edit { it[Keys.LAST_SCAN_TOTAL] = totalBytes }
    }
}
