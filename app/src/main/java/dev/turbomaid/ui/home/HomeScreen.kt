package dev.turbomaid.ui.home

import android.os.StatFs
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.turbomaid.TurboMaidApp
import dev.turbomaid.core.fs.SizeFormatter
import android.os.Build
import android.os.Environment

@Composable
fun HomeScreen(
    hasAccess: Boolean,
    onOpenAnalyzer: () -> Unit,
    onOpenClean: () -> Unit,
) {
    val context = LocalContext.current
    val container = (context.applicationContext as TurboMaidApp).container
    val totalCleaned by container.statsStore.totalCleaned.collectAsState(initial = 0L)

    val stats = remember(hasAccess) {
        if (hasAccess) {
            runCatching {
                StatFs(Environment.getExternalStorageDirectory().absolutePath)
            }.getOrNull()
        } else {
            null
        }
    }
    val totalBytes = stats?.totalBytes ?: 0L
    val freeBytes = stats?.availableBytes ?: 0L
    val usedPercent = if (totalBytes > 0L) {
        (((totalBytes - freeBytes) * 100.0) / totalBytes).toInt()
    } else {
        0
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text("TurboMaid", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Fast storage cleaner. Free, on-device, no internet permission.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(16.dp))

        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            StorageRing(usedPercent = usedPercent)
        }
        Spacer(Modifier.height(12.dp))
        StatRow("Total", SizeFormatter.format(totalBytes))
        StatRow("Free", SizeFormatter.format(freeBytes))
        StatRow("Freed so far", SizeFormatter.format(totalCleaned))
        Spacer(Modifier.height(16.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onOpenAnalyzer, enabled = hasAccess, modifier = Modifier.weight(1f)) {
                Text("Analyze")
            }
            OutlinedButton(onClick = onOpenClean, enabled = hasAccess, modifier = Modifier.weight(1f)) {
                Text("Clean junk")
            }
        }
        if (!hasAccess) {
            Spacer(Modifier.height(8.dp))
            Text(
                "Grant storage access above to enable scanning.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(value, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun StorageRing(usedPercent: Int, modifier: Modifier = Modifier) {
    val ringColor = MaterialTheme.colorScheme.primary
    Box(modifier.size(180.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 26.dp.toPx()
            val inset = stroke / 2f
            val diameter = size.minDimension - stroke
            drawArc(
                color = Color(0x33000000),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(diameter, diameter),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = usedPercent.coerceIn(0, 100) * 3.6f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(diameter, diameter),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
        Text("$usedPercent% used", style = MaterialTheme.typography.titleMedium)
    }
}
