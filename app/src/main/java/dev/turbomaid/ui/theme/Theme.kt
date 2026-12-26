package dev.turbomaid.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/**
 * App theme: Material You dynamic color on Android 12+, deterministic
 * green brand scheme below that, with full dark-mode support.
 */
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
