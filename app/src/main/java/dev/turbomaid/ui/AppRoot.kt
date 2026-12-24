package dev.turbomaid.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import dev.turbomaid.di.AppContainer
import dev.turbomaid.ui.analyzer.AnalyzerScreen
import dev.turbomaid.ui.auto.AutoScreen
import dev.turbomaid.ui.clean.CleanScreen
import dev.turbomaid.ui.dupes.DuplicatesScreen
import dev.turbomaid.ui.home.HomeScreen
import dev.turbomaid.ui.privacy.PrivacyScreen

enum class Tab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Filled.Home),
    ANALYZE("Analyze", Icons.Filled.DonutLarge),
    CLEAN("Clean", Icons.Filled.CleaningServices),
    DUPES("Dupes", Icons.Filled.ContentCopy),
    AUTO("Auto", Icons.Filled.Schedule),
    PRIVACY("Privacy", Icons.Filled.Shield),
}

private val TurboGreen: Color = Color(0xFF0E5A46)

private fun lightScheme(): ColorScheme = lightColorScheme(
    primary = TurboGreen,
    secondary = Color(0xFF2E7D32),
    tertiary = Color(0xFFF9A825),
)

private fun darkScheme(): ColorScheme = darkColorScheme(
    primary = Color(0xFF7BD8B4),
    secondary = Color(0xFFA5D6A7),
    tertiary = Color(0xFFFFD54F),
)

@Composable
fun TurboMaidTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val scheme = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        if (dark) darkScheme() else lightScheme()
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
fun AppRoot(container: AppContainer) {
    var tab by rememberSaveable { mutableStateOf(Tab.HOME.name) }
    val current = Tab.valueOf(tab)

    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { entry ->
                    NavigationBarItem(
                        selected = entry == current,
                        onClick = { tab = entry.name },
                        icon = { Icon(entry.icon, contentDescription = entry.label) },
                        label = { Text(entry.label) },
                    )
                }
            }
        },
    ) { padding ->
        val modifier = Modifier.padding(padding)
        when (current) {
            Tab.HOME -> HomeScreen(container, modifier, onNavigate = { tab = it.name })
            Tab.ANALYZE -> AnalyzerScreen(container, modifier)
            Tab.CLEAN -> CleanScreen(container, modifier)
            Tab.DUPES -> DuplicatesScreen(container, modifier)
            Tab.AUTO -> AutoScreen(container, modifier)
            Tab.PRIVACY -> PrivacyScreen(container, modifier)
        }
    }
}
