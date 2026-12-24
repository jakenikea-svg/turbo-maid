package dev.turbomaid.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.io.File

/** Public storage roots TurboMaid is allowed to scan. */
fun storageRoots(): List<File> =
    listOfNotNull(Environment.getExternalStorageDirectory()).filter { it.exists() }

/**
 * Prune filter for all scans: never descend into "Android" app-private
 * storage (unreadable on modern Android and never user junk anyway).
 */
val storageFilter: (File) -> Boolean = { file ->
    file.absolutePath.split('/').none { it.equals("Android", ignoreCase = true) }
}

fun hasAllFilesAccess(): Boolean = Environment.isExternalStorageManager()

fun openAllFilesAccessSettings(context: Context) {
    val appSpecific = Intent(
        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
        Uri.parse("package:${context.packageName}"),
    )
    val fallback = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
    try {
        context.startActivity(appSpecific)
    } catch (_: Exception) {
        try {
            context.startActivity(fallback)
        } catch (_: Exception) {
            // settings unavailable; nothing else we can do
        }
    }
}

/** Prominent banner shown until All-Files-Access is granted. */
@Composable
fun PermissionBanner(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var showExplain by remember { mutableStateOf(false) }

    if (hasAllFilesAccess()) return

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
        ),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Storage access needed",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                "TurboMaid can only analyze and clean your storage with the " +
                    "\"All files access\" permission. It works fully offline — " +
                    "the app has no internet permission at all.",
                style = MaterialTheme.typography.bodySmall,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = { showExplain = true }) {
                    Text("Grant access")
                }
                TextButton(onClick = { openAllFilesAccessSettings(context) }) {
                    Text("Open settings")
                }
            }
        }
    }

    if (showExplain) {
        AlertDialog(
            onDismissRequest = { showExplain = false },
            title = { Text("Why this permission?") },
            text = {
                Text(
                    "TurboMaid reads file names and sizes on shared storage to " +
                        "build the storage map and find junk, duplicates and " +
                        "uninstalled-app leftovers. Deleting only happens when " +
                        "you tap it. The app has NO internet permission, so no " +
                        "data can ever be sent anywhere.",
                )
            },
            confirmButton = {
                Button(onClick = {
                    showExplain = false
                    openAllFilesAccessSettings(context)
                }) { Text("Continue") }
            },
            dismissButton = {
                TextButton(onClick = { showExplain = false }) { Text("Not now") }
            },
        )
    }
}
