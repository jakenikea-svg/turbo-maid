package dev.turbomaid.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import dev.turbomaid.ui.analyzer.AnalyzerScreen
import dev.turbomaid.ui.auto.AutoScreen
import dev.turbomaid.ui.clean.CleanScreen
import dev.turbomaid.ui.dupes.DuplicatesScreen
import dev.turbomaid.ui.home.HomeScreen
import dev.turbomaid.ui.privacy.PrivacyScreen

enum class Tab(val label: String) {
    HOME("Home"),
    ANALYZER("Analyzer"),
    CLEAN("Clean"),
    DUPES("Dupes"),
    AUTO("Auto"),
    PRIVACY("Privacy"),
}

/** Material You dynamic color on Android 12+, hand-tuned fallback below that. */
@Composable
fun TurboMaidTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val scheme = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else if (dark) {
        darkColorScheme(
            primary = Color(0xFF6FC2A0),
            onPrimary = Color(0xFF00382A),
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF0E5A46),
            onPrimary = Color.White,
        )
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

private fun Tab.icon(): androidx.compose.ui.graphics.vector.ImageVector = when (this) {
    Tab.HOME -> Icons.Filled.Home
    Tab.ANALYZER -> Icons.Filled.Search
    Tab.CLEAN -> Icons.Filled.Delete
    Tab.DUPES -> Icons.Filled.List
    Tab.AUTO -> Icons.Filled.Settings
    Tab.PRIVACY -> Icons.Filled.Person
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

    TurboMaidTheme {
        Scaffold(
            bottomBar = {
                NavigationBar {
                    Tab.entries.forEach { entry ->
                        NavigationBarItem(
                            selected = tab == entry,
                            onClick = { tab = entry },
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
                    PermissionBanner(onRequest = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            openAllFilesAccessSettings(context)
                        } else {
                            onRequestWriteAccess()
                        }
                    })
                }
                Box(Modifier.weight(1f)) {
                    when (tab) {
                        Tab.HOME -> HomeScreen(
                            hasAccess = hasAccess,
                            onOpenAnalyzer = { tab = Tab.ANALYZER },
                            onOpenClean = { tab = Tab.CLEAN },
                        )
                        Tab.ANALYZER -> AnalyzerScreen(hasAccess)
                        Tab.CLEAN -> CleanScreen(hasAccess)
                        Tab.DUPES -> DuplicatesScreen(hasAccess)
                        Tab.AUTO -> AutoScreen(hasAccess)
                        Tab.PRIVACY -> PrivacyScreen(hasAccess)
                    }
                }
            }
        }
    }
}
