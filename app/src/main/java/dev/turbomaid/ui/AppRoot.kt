package dev.turbomaid.ui

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Build
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import dev.turbomaid.platform.hasAllFilesAccess
import dev.turbomaid.platform.openAllFilesAccessSettings
import dev.turbomaid.ui.analyzer.AnalyzerScreen
import dev.turbomaid.ui.clean.CleanScreen
import dev.turbomaid.ui.home.HomeScreen
import dev.turbomaid.ui.theme.TurboMaidTheme
import dev.turbomaid.ui.tools.ToolsHost
import dev.turbomaid.ui.tools.ToolsSection

/**
 * Four top-level destinations. Duplicates, Leftovers and Auto clean live behind
 * the Tools tab instead of the bottom bar, so navigation stays scannable.
 */
enum class Tab(val label: String) {
    HOME("Home"),
    STORAGE("Storage"),
    CLEAN("Clean"),
    TOOLS("Tools"),
}

private fun Tab.icon(): ImageVector = when (this) {
    Tab.HOME -> Icons.Filled.Home
    Tab.STORAGE -> Icons.Filled.PieChart
    Tab.CLEAN -> Icons.Filled.CleaningServices
    Tab.TOOLS -> Icons.Filled.Build
}

@Composable
fun AppRoot(onRequestWriteAccess: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var accessBump by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) accessBump++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    // Re-evaluated on every resume so returning from system settings refreshes the UI.
    val hasAccess = remember(accessBump) { hasAllFilesAccess(context) }
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var toolsSection by rememberSaveable { mutableStateOf<ToolsSection?>(null) }

    val requestAccess: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            openAllFilesAccessSettings(context)
        } else {
            onRequestWriteAccess()
        }
    }

    // System back pops a Tools sub-screen before it leaves the app.
    BackHandler(enabled = tab == Tab.TOOLS && toolsSection != null) {
        toolsSection = null
    }

    TurboMaidTheme {
        Scaffold(
            bottomBar = {
                NavigationBar {
                    Tab.entries.forEach { entry ->
                        NavigationBarItem(
                            selected = tab == entry,
                            onClick = {
                                tab = entry
                                if (entry != Tab.TOOLS) toolsSection = null
                            },
                            icon = { Icon(entry.icon(), contentDescription = entry.label) },
                            label = { Text(entry.label) },
                        )
                    }
                }
            },
        ) { padding ->
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                if (!hasAccess) {
                    PermissionBanner(onRequest = requestAccess)
                }
                Box(Modifier.weight(1f)) {
                    when (tab) {
                        Tab.HOME -> HomeScreen(
                            hasAccess = hasAccess,
                            onRequestAccess = requestAccess,
                            onOpenClean = { tab = Tab.CLEAN },
                            onOpenStorage = { tab = Tab.STORAGE },
                            onOpenTool = { toolsSection = it },
                        )
                        Tab.STORAGE -> AnalyzerScreen(hasAccess)
                        Tab.CLEAN -> CleanScreen(hasAccess)
                        Tab.TOOLS -> ToolsHost(
                            hasAccess = hasAccess,
                            section = toolsSection,
                            onOpenSection = { toolsSection = it },
                            onBack = { toolsSection = null },
                        )
                    }
                }
            }
        }
    }
}
