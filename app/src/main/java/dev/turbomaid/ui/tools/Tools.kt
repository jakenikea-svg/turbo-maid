package dev.turbomaid.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.turbomaid.TurboMaidApp
import dev.turbomaid.core.dup.DuplicateGroup
import dev.turbomaid.core.fs.FileMeta
import dev.turbomaid.core.fs.SizeFormatter
import dev.turbomaid.core.privacy.LeftoverMatcher
import dev.turbomaid.data.AutoPrefs
import dev.turbomaid.data.AutoPrefsStore
import dev.turbomaid.ui.EmptyState
import dev.turbomaid.ui.StatLine
import dev.turbomaid.ui.storageFilter
import dev.turbomaid.platform.storageRoots
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/** Sub-screens behind the Tools tab. */
enum class ToolsSection(val label: String, val caption: String, val icon: ImageVector) {
    AUTO("Auto clean", "Free space automatically before it fills up", Icons.Filled.LockClock),
    DUPLICATES("Duplicates", "Find and remove identical copies", Icons.Filled.ContentCopy),
    LEFTOVERS("Privacy leftovers", "Folders left behind by uninstalled apps", Icons.Filled.Delete),
}

/**
 * Tools tab host: shows the menu when no section is open, otherwise renders
 * the chosen sub-screen with an explicit back affordance.
 */
@Composable
fun ToolsHost(
    hasAccess: Boolean,
    section: ToolsSection?,
    onOpenSection: (ToolsSection) -> Unit,
    onBack: () -> Unit,
) {
    if (section == null) {
        ToolsMenu(hasAccess = hasAccess, onOpenSection = onOpenSection)
    } else {
        when (section) {
            ToolsSection.AUTO -> AutoSection(hasAccess = hasAccess, onBack = onBack)
            ToolsSection.DUPLICATES -> DuplicatesSection(hasAccess = hasAccess, onBack = onBack)
            ToolsSection.LEFTOVERS -> LeftoversSection(hasAccess = hasAccess, onBack = onBack)
        }
    }
}

@Composable
private fun ToolsMenu(hasAccess: Boolean, onOpenSection: (ToolsSection) -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Tools", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text(
            "Lesser-used helpers live here so the bottom bar stays simple.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ToolsSection.entries.forEach { section ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .background(MaterialTheme.colorScheme.surface, CircleShape)
                    .clickable { onOpenSection(section) }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(40.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        section.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(section.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        section.caption,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    "›",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (!hasAccess) {
            Text(
                "Note: grant storage access first — tools cannot scan without it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun SectionHeader(title: String, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to tools")
        }
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
    }
}

// ---------------------------------------------------------------------------
// Auto clean
// ---------------------------------------------------------------------------

@Composable
private fun AutoSection(hasAccess: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    val container = (context.applicationContext as TurboMaidApp).container
    val scope = rememberCoroutineScope()
    val prefs by container.autoPrefsStore.prefs.collectAsState(
        initial = AutoPrefs(false, AutoPrefsStore.DEFAULT_THRESHOLD_PERCENT, 0L),
    )
    // Local slider position follows the stored value but doesn't persist until release.
    var sliderValue by remember(prefs.thresholdPercent) {
        mutableStateOf(prefs.thresholdPercent.toFloat())
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionHeader(title = "Auto clean", onBack = onBack)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Enable auto clean", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Runs in the background, at most every 15 minutes",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = prefs.enabled,
                        onCheckedChange = { enabled ->
                            scope.launch { container.autoPrefsStore.setEnabled(enabled) }
                        },
                    )
                }
                Text(
                    "Trigger when free space drops below ${sliderValue.roundToInt()}%",
                    style = MaterialTheme.typography.bodyLarge,
                )
                Slider(
                    value = sliderValue,
                    onValueChange = { sliderValue = it },
                    valueRange = AutoPrefsStore.MIN_THRESHOLD_PERCENT.toFloat()..
                        AutoPrefsStore.MAX_THRESHOLD_PERCENT.toFloat(),
                    onValueChangeFinished = {
                        scope.launch { container.autoPrefsStore.setThresholdPercent(sliderValue.roundToInt()) }
                    },
                )
                Text(
                    "Range 5%–50%. Lower values clean less often.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("How it works", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    "A background job checks free space against this threshold. When storage runs low, " +
                        "it deletes rebuildable junk (caches, thumbnails, temp files) and posts a " +
                        "notification with what it freed. It never touches app data or personal files.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                StatLine(
                    label = "Last run",
                    value = if (prefs.lastRunAtMs > 0L) {
                        SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(prefs.lastRunAtMs))
                    } else {
                        "Never"
                    },
                )
            }
        }
        if (!hasAccess) {
            Text(
                "Grant storage access first — auto clean cannot run without it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Duplicates
// ---------------------------------------------------------------------------

@Composable
private fun DuplicatesSection(hasAccess: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    val container = (context.applicationContext as TurboMaidApp).container
    val scope = rememberCoroutineScope()
    var groups by remember { mutableStateOf<List<DuplicateGroup>>(emptyList()) }
    var scanning by remember { mutableStateOf(hasAccess) }
    var keepNewest by remember { mutableStateOf(true) }
    var result by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(hasAccess) {
        if (!hasAccess) return@LaunchedEffect
        scanning = true
        try {
            val files = container.scanEngine.walk(storageRoots(context), storageFilter)
            groups = container.duplicateGrouper.group(files)
        } catch (_: Exception) {
            groups = emptyList()
        }
        scanning = false
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)) {
        SectionHeader(title = "Duplicates", onBack = onBack)
        Text(
            "Files with identical content, found anywhere in your storage.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        when {
            scanning -> {
                Column(
                    Modifier.fillMaxWidth().padding(top = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator()
                    Text("Hashing files…")
                }
            }
            groups.isEmpty() -> {
                EmptyState(
                    icon = Icons.Filled.ContentCopy,
                    title = "No duplicate files",
                    subtitle = "Every file has a unique content hash. Scan again after copying " +
                        "photos or downloads around.",
                )
            }
            else -> {
                val reclaimable = groups.sumOf { group ->
                    (group.files.size - 1).coerceAtLeast(0).toLong() * (group.files.firstOrNull()?.sizeBytes ?: 0L)
                }
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatLine("${groups.size} duplicate groups", "reclaim ${SizeFormatter.format(reclaimable)}")
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Keep the newest copy", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "Older copies get deleted",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(checked = keepNewest, onCheckedChange = { keepNewest = it })
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(groups, key = { it.hash }) { group ->
                        DuplicateGroupCard(
                            group = group,
                            keepNewest = keepNewest,
                            pickKeep = { container.duplicateGrouper.pickKeep(it, keepNewest) },
                            onDelete = { target, toDelete ->
                                scope.launch {
                                    val freed = withContext(Dispatchers.IO) {
                                        var bytes = 0L
                                        for (meta in toDelete) {
                                            if (File(meta.path).delete()) bytes += meta.sizeBytes
                                        }
                                        bytes
                                    }
                                    container.statsStore.recordClean(freed)
                                    groups = groups.filter { it.hash != target.hash }
                                    result = "Freed ${SizeFormatter.format(freed)}"
                                }
                            },
                        )
                    }
                }
                result?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun DuplicateGroupCard(
    group: DuplicateGroup,
    keepNewest: Boolean,
    pickKeep: (DuplicateGroup) -> FileMeta,
    onDelete: (DuplicateGroup, List<FileMeta>) -> Unit,
) {
    val keep = remember(group, keepNewest) { pickKeep(group) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "${group.files.size} identical copies · " +
                    "${SizeFormatter.format(group.files.firstOrNull()?.sizeBytes ?: 0L)} each",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            group.files.forEach { meta ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (meta.path == keep.path) "KEEP" else "delete",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (meta.path == keep.path) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                        modifier = Modifier.width(48.dp),
                    )
                    Text(
                        meta.path,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Button(
                enabled = group.files.size > 1,
                onClick = { onDelete(group, group.files.filter { it.path != keep.path }) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Delete ${group.files.size - 1} cop${if (group.files.size - 1 == 1) "y" else "ies"}")
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Privacy leftovers
// ---------------------------------------------------------------------------

@Composable
private fun LeftoversSection(hasAccess: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    val container = (context.applicationContext as TurboMaidApp).container
    val scope = rememberCoroutineScope()
    val installed = remember {
        runCatching {
            context.packageManager.getInstalledPackages(0).map { it.packageName }.toSet()
        }.getOrDefault(emptySet())
    }
    var leftovers by remember { mutableStateOf<List<File>>(emptyList()) }
    var scanning by remember { mutableStateOf(hasAccess) }
    var pendingDelete by remember { mutableStateOf<File?>(null) }

    LaunchedEffect(hasAccess) {
        if (!hasAccess) return@LaunchedEffect
        scanning = true
        leftovers = findLeftovers(context, container.leftoverMatcher, installed)
        scanning = false
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)) {
        SectionHeader(title = "Privacy leftovers", onBack = onBack)
        Text(
            "Folders in shared storage that look like they belong to apps you already uninstalled. " +
                "Installed apps protect themselves and their sub-packages.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        when {
            scanning -> {
                Column(
                    Modifier.fillMaxWidth().padding(top = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator()
                    Text("Checking installed apps…")
                }
            }
            leftovers.isEmpty() -> {
                EmptyState(
                    icon = Icons.Filled.Delete,
                    title = "No leftovers found",
                    subtitle = "Nothing in shared storage looks abandoned. Deleted apps left no " +
                        "folders behind.",
                )
            }
            else -> {
                Text(
                    "${leftovers.size} leftover folder${if (leftovers.size == 1) "" else "s"} — " +
                        "deleting is permanent and confirmed first",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                LazyColumn(Modifier.weight(1f)) {
                    items(leftovers, key = { it.absolutePath }) { dir ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(dir.name, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    dir.absolutePath,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { pendingDelete = dir }) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "Delete ${dir.name}",
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { dir ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete leftover folder?") },
            text = {
                Text(
                    "This permanently removes \"${dir.name}\" and everything inside it. " +
                        "Only continue if no app you still use stores data there.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    scope.launch {
                        withContext(Dispatchers.IO) { dir.deleteRecursively() }
                        scanning = true
                        leftovers = findLeftovers(context, container.leftoverMatcher, installed)
                        scanning = false
                    }
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            },
        )
    }
}

/** Folders directly under a storage root that match the leftover heuristic. */
private suspend fun findLeftovers(
    context: android.content.Context,
    matcher: LeftoverMatcher,
    installed: Set<String>,
): List<File> = withContext(Dispatchers.IO) {
    storageRoots(context).flatMap { root ->
        root.listFiles()
            ?.filter { it.isDirectory && matcher.isLeftover(it.name, installed) }
            .orEmpty()
    }.sortedBy { it.name }
}
