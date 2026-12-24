package dev.turbomaid.di

import android.content.Context
import dev.turbomaid.core.analyze.CategoryClassifier
import dev.turbomaid.core.automation.ThresholdEvaluator
import dev.turbomaid.core.dup.DuplicateGrouper
import dev.turbomaid.core.dup.Md5ContentHasher
import dev.turbomaid.core.fs.ScanEngine
import dev.turbomaid.core.junk.JunkScanner
import dev.turbomaid.core.privacy.LeftoverMatcher
import dev.turbomaid.data.AutoPrefsStore
import dev.turbomaid.data.StatsStore

/**
 * Hand-rolled dependency container — intentionally tiny. TurboMaid has
 * exactly one of everything; a DI framework would add weight without value.
 */
class AppContainer(private val context: Context) {

    val scanEngine: ScanEngine by lazy { ScanEngine() }
    val junkScanner: JunkScanner by lazy { JunkScanner() }
    val contentHasher: Md5ContentHasher by lazy { Md5ContentHasher() }
    val duplicateGrouper: DuplicateGrouper by lazy { DuplicateGrouper(minSizeBytes = 1L) }
    val statsStore: StatsStore by lazy { StatsStore(context) }
    val autoPrefsStore: AutoPrefsStore by lazy { AutoPrefsStore(context) }

    val categoryClassifier: CategoryClassifier = CategoryClassifier
    val thresholdEvaluator: ThresholdEvaluator = ThresholdEvaluator
    val leftoverMatcher: LeftoverMatcher = LeftoverMatcher
}
