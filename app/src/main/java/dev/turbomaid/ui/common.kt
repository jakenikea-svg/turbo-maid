package dev.turbomaid.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import java.io.File

/** Shared storage roots TurboMaid is allowed to scan (primary external storage). */
fun storageRoots(context: Context): List<File> {
    val root = Environment.getExternalStorageDirectory()
    return listOfNotNull(root.takeIf { it.exists() })
}

/** Global walk filter: everything on disk is interesting (hidden junk dirs included). */
val storageFilter: (File) -> Boolean = { true }

/** Unified check for the storage access level TurboMaid needs, across Android 8→14+. */
fun hasAllFilesAccess(context: Context): Boolean = when {
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> Environment.isExternalStorageManager()
    else -> ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.WRITE_EXTERNAL_STORAGE,
    ) == PackageManager.PERMISSION_GRANTED
}

/** Opens the system screen that grants All-Files-Access (or app details below Android 11). */
fun openAllFilesAccessSettings(context: Context) {
    val uri = Uri.parse("package:${context.packageName}")
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, uri)
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, uri)
    }
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        val fallback = Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(fallback)
    }
}

/** Prominent banner shown while storage access is missing, with an explanation dialog. */
@Composable
fun PermissionBanner(onRequest: () -> Unit, modifier: Modifier = Modifier) {
    var showExplanation by remember { mutableStateOf(false) }
    Card(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text("Storage access needed", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                "TurboMaid scans and cleans your storage entirely on-device. " +
                    "Grant access to start analyzing.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(8.dp))
            Button(onClick = { showExplanation = true }) { Text("Grant access") }
        }
    }
    if (showExplanation) {
        AlertDialog(
            onDismissRequest = { showExplanation = false },
            title = { Text("Allow all files access") },
            text = {
                Text(
                    "Android only lets TurboMaid scan storage after you flip a switch in " +
                        "system settings. Nothing leaves your phone either way.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showExplanation = false
                    onRequest()
                }) { Text("Continue") }
            },
            dismissButton = {
                TextButton(onClick = { showExplanation = false }) { Text("Not now") }
            },
        )
    }
}
