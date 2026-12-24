package dev.turbomaid.di

import android.content.Context
import dev.turbomaid.core.automation.ThresholdEvaluator
import dev.turbomaid.core.dup.DuplicateGrouper
import dev.turbomaid.core.fs.ScanEngine
import dev.turbomaid.core.junk.JunkScanner
import dev.turbomaid.core.privacy.LeftoverMatcher
import dev.turbomaid.data.AutoPrefsStore
import dev.turbomaid.data.StatsStore
import dev.turbomaid.work.AutomationScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Hand-rolled dependency container: one lazy singleton graph for the whole app.
 * Keeps the build free of annotation processors and reflection.
 */
class AppContainer(private val context: Context) {

    val appScope: CoroutineScope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Default) }

    val scanEngine: ScanEngine by lazy { ScanEngine() }
    val junkScanner: JunkScanner by lazy { JunkScanner() }
    val duplicateGrouper: DuplicateGrouper by lazy { DuplicateGrouper() }
    val leftoverMatcher: LeftoverMatcher by lazy { LeftoverMatcher() }

    val statsStore: StatsStore by lazy { StatsStore(context) }
    val autoPrefsStore: AutoPrefsStore by lazy { AutoPrefsStore(context) }
    val automationScheduler: AutomationScheduler by lazy { AutomationScheduler(context) }

    /** Constant referenced by the auto screen to explain the scheduling floor. */
    val minIntervalMs: Long = ThresholdEvaluator.MIN_INTERVAL_MS
}
