package dev.turbomaid.ui.home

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import dev.turbomaid.TurboMaidApp
import dev.turbomaid.core.fs.SizeFormatter
import dev.turbomaid.platform.StorageStats
import dev.turbomaid.platform.storageStats
import dev.turbomaid.ui.EmptyState
import dev.turbomaid.ui.PrimaryAction
import dev.turbomaid.ui.SectionCard
import dev.turbomaid.ui.StatLine
import dev.turbomaid.ui.StorageRing
import dev.turbomaid.ui.tools.ToolsSection

/**
 * Home: one glanceable hero (storage ring), three quick actions and the
 * lifetime cleanup history. Everything scrolls; nothing is clipped.
 */
@Composable
fun HomeScreen(
    hasAccess: Boolean,
    onRequestAccess: () -> Unit,
    onOpenClean: () -> Unit,
    onOpenStorage: () -> Unit,
    onOpenTool: (ToolsSection) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var bump by remember { mutableStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) bump++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var stats by remember { mutableStateOf<StorageStats?>(null) }
    var cleanedBytes by remember { mutableLongStateOf(0L) }

    LaunchedEffect(hasAccess, bump) {
        if (hasAccess) stats = storageStats()
    }
    // Lifetime counters come from the persisted stats store.
    LaunchedEffect(Unit) {
        runCatching {
            val container = (context.applicationContext as TurboMaidApp).container
            container.statsStore.totalCleaned.collect { cleanedBytes = it }
        }
    }

    if (!hasAccess) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center,
        ) {
            EmptyState(
                icon = Icons.Filled.PieChart,
                title = "Welcome to TurboMaid",
                subtitle = "Grant storage access to see what is taking up space " +
                    "and clean it — all on your phone, with no internet at all.",
                actionLabel = "Grant access",
                onAction = onRequestAccess,
            )
        }
        return
    }

    val total = stats?.totalBytes ?: 0L
    val free = stats?.freeBytes ?: 0L
    val usedPercent = if (total > 0L) (((total - free) * 100.0) / total).toInt().coerceIn(0, 100) else 0

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // ---- Hero: storage ring ---------------------------------------------
        SectionCard(
            title = "Your storage",
            subtitle = if (total > 0L) {
                "${SizeFormatter.format(total - free)} used · ${SizeFormatter.format(free)} free"
            } else {
                "Reading storage…"
            },
        ) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                StorageRing(usedPercent = usedPercent) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "$usedPercent%",
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "used",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            PrimaryAction(text = "Analyze storage", onClick = onOpenStorage)
        }

        // ---- Quick actions ----------------------------------------------------
        SectionCard(title = "Quick actions") {
            QuickActionRow(
                icon = Icons.Filled.CleaningServices,
                label = "Clean junk",
                caption = "Caches, temp files, trash",
                onClick = onOpenClean,
            )
            QuickActionRow(
                icon = Icons.Filled.ContentCopy,
                label = "Find duplicates",
                caption = "Identical files across folders",
                onClick = { onOpenTool(ToolsSection.DUPLICATES) },
            )
            QuickActionRow(
                icon = Icons.Filled.LockClock,
                label = "Auto clean",
                caption = "Free space before it fills up",
                onClick = { onOpenTool(ToolsSection.AUTO) },
            )
        }

        // ---- Lifetime history -------------------------------------------------
        SectionCard(
            title = "History",
            subtitle = "Everything TurboMaid has cleaned on this device",
        ) {
            StatLine("Total cleaned", SizeFormatter.format(cleanedBytes))
        }
        Spacer(Modifier.height(8.dp))
    }
}

/** One tappable action row: tonal icon disc, title, caption and chevron. */
@Composable
private fun QuickActionRow(
    icon: ImageVector,
    label: String,
    caption: String,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(64.dp)
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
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
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                caption,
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
