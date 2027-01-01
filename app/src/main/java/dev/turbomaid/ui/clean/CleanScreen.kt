package dev.turbomaid.ui.clean

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Error
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.turbomaid.TurboMaidApp
import dev.turbomaid.core.fs.SizeFormatter
import dev.turbomaid.core.junk.JunkItem
import dev.turbomaid.ui.EmptyState
import dev.turbomaid.platform.storageRoots
import kotlinx.coroutines.launch

/** Lifecycle of the Clean tab: nothing runs or is deleted without the user asking. */
private enum class CleanPhase { IDLE, SCANNING, EMPTY, RESULTS, DELETING, ERROR }

/**
 * Clean tab: explicit scan, explicit review, one delete button. TurboMaid
 * never removes anything the user did not see and confirm.
 */
@Composable
fun CleanScreen(hasAccess: Boolean) {
    val context = LocalContext.current
    val container = (context.applicationContext as TurboMaidApp).container
    val scope = rememberCoroutineScope()
    var phase by remember { mutableStateOf(CleanPhase.IDLE) }
    var scanTick by remember { mutableIntStateOf(0) }
    var items by remember { mutableStateOf<List<JunkItem>>(emptyList()) }
    var selected by remember { mutableStateOf(emptySet<String>()) }
    var result by remember { mutableStateOf<String?>(null) }

    fun startScan() {
        result = null
        scanTick++
    }

    LaunchedEffect(scanTick) {
        if (scanTick == 0 || !hasAccess) return@LaunchedEffect
        phase = CleanPhase.SCANNING
        try {
            val found = container.junkScanner.scan(storageRoots(context))
            items = found
            selected = found.map { it.path }.toSet()
            phase = if (found.isEmpty()) CleanPhase.EMPTY else CleanPhase.RESULTS
        } catch (_: Exception) {
            phase = CleanPhase.ERROR
        }
    }

    fun deleteSelected() {
        val chosen = items.filter { it.path in selected }
        if (chosen.isEmpty()) return
        scope.launch {
            phase = CleanPhase.DELETING
            try {
                val freed = container.junkScanner.delete(chosen, storageRoots(context))
                if (freed > 0L) {
                    container.statsStore.recordClean(freed)
                    result = "Freed ${SizeFormatter.format(freed)}"
                } else {
                    result = "No files removed; secure access was unavailable or findings changed."
                }
                val refreshed = container.junkScanner.scan(storageRoots(context))
                items = refreshed
                selected = refreshed.map { it.path }.toSet()
                phase = if (refreshed.isEmpty()) CleanPhase.EMPTY else CleanPhase.RESULTS
            } catch (_: Exception) {
                phase = CleanPhase.ERROR
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Clean junk", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text(
            "Rebuildable files only: caches, thumbnails, temp files, logs and trash. " +
                "App data under Android/ is never touched.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        result?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
        }

        when (phase) {
            CleanPhase.IDLE -> {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                    EmptyState(
                        icon = Icons.Filled.CleaningServices,
                        title = "Ready to scan",
                        subtitle = "TurboMaid will look through your storage for junk that is safe " +
                            "to rebuild. Scanning runs on-device and nothing is deleted yet.",
                        actionLabel = if (hasAccess) "Scan now" else null,
                        onAction = if (hasAccess) {
                            { startScan() }
                        } else {
                            null
                        },
                    )
                }
            }
            CleanPhase.SCANNING, CleanPhase.DELETING -> {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                    Column(
                        Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator()
                        Text(
                            if (phase == CleanPhase.SCANNING) "Scanning storage…" else "Deleting selected items…",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        if (phase == CleanPhase.DELETING) {
                            Text(
                                "Cleanup uses open directory handles and skips unsafe path changes.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            CleanPhase.EMPTY -> {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                    EmptyState(
                        icon = Icons.Filled.CheckCircle,
                        title = "No junk found",
                        subtitle = "Storage looks clean — nothing rebuildable is lying around right now. " +
                            "Scan again later or after heavy app use.",
                        actionLabel = "Scan again",
                        onAction = { startScan() },
                    )
                }
            }
            CleanPhase.ERROR -> {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                    EmptyState(
                        icon = Icons.Filled.Error,
                        title = "Something went wrong",
                        subtitle = "The scan could not finish. Your files are untouched — " +
                            "check storage access and try again.",
                        actionLabel = "Try again",
                        onAction = { startScan() },
                    )
                }
            }
            CleanPhase.RESULTS -> {
                val selectedBytes = items.filter { it.path in selected }.sumOf { it.sizeBytes }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${items.size} items · ${SizeFormatter.format(selectedBytes)} selected",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            "Uncheck anything you want to keep.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = {
                        selected = if (selected.size == items.size) emptySet() else items.map { it.path }.toSet()
                    }) {
                        Text(if (selected.size == items.size) "Clear all" else "Select all")
                    }
                }
                LazyColumn(Modifier.weight(1f)) {
                    items(items, key = { it.path }) { junk ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        ) {
                            Checkbox(
                                checked = junk.path in selected,
                                onCheckedChange = { checked ->
                                    selected = if (checked) selected + junk.path else selected - junk.path
                                },
                            )
                            Spacer(Modifier.width(4.dp))
                            Column(Modifier.weight(1f)) {
                                Text(junk.ruleName, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    junk.path,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                SizeFormatter.format(junk.sizeBytes),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
                Button(
                    onClick = { deleteSelected() },
                    enabled = selected.isNotEmpty() && phase != CleanPhase.DELETING,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text("Delete ${selected.size} item${if (selected.size == 1) "" else "s"}")
                }
            }
        }
    }
}
