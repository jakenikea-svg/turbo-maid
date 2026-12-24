package dev.turbomaid.ui.home

import android.os.Environment
import android.os.StatFs
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.turbomaid.core.fs.SizeFormatter
import dev.turbomaid.di.AppContainer
import dev.turbomaid.ui.PermissionBanner
import dev.turbomaid.ui.Tab
import java.text.DateFormat
import java.util.Date

@Composable
fun HomeScreen(
    container: AppContainer,
    modifier: Modifier = Modifier,
    onNavigate: (Tab) -> Unit,
) {
    var totalBytes by remember { mutableStateOf(0L) }
    var freeBytes by remember { mutableStateOf(0L) }
    val lastClean by container.statsStore.lastClean.collectAsState(initial = null)
    val totalCleaned by container.statsStore.totalCleaned.collectAsState(initial = 0L)

    LaunchedEffect(Unit) {
        val root = Environment.getExternalStorageDirectory()
        if (root.exists()) {
            val stat = StatFs(root.absolutePath)
            totalBytes = stat.totalBytes
            freeBytes = stat.availableBytes
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        PermissionBanner()

        Text("TurboMaid", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(
            "Free, offline storage cleaner. No ads, no Pro paywall, no internet permission.",
            style = MaterialTheme.typography.bodyMedium,
        )

        StorageRing(
            usedFraction = usedFraction(totalBytes, freeBytes),
            modifier = Modifier
                .size(220.dp)
                .align(Alignment.CenterHorizontally),
            centerTop = SizeFormatter.format(totalBytes - freeBytes),
            centerBottom = "of ${SizeFormatter.format(totalBytes)} used",
        )

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("Free", SizeFormatter.format(freeBytes), Modifier.weight(1f))
            StatCard("Total", SizeFormatter.format(totalBytes), Modifier.weight(1f))
            StatCard("All-time cleaned", SizeFormatter.format(totalCleaned), Modifier.weight(1f))
        }

        lastClean?.let { record ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Last clean", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${SizeFormatter.format(record.bytesFreed)} freed on " +
                            DateFormat.getDateTimeInstance().format(Date(record.at)),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { onNavigate(Tab.ANALYZE) }, modifier = Modifier.weight(1f)) {
                Text("Analyze")
            }
            Button(onClick = { onNavigate(Tab.CLEAN) }, modifier = Modifier.weight(1f)) {
                Text("Clean now")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = { onNavigate(Tab.DUPES) }, modifier = Modifier.weight(1f)) {
                Text("Find duplicates")
            }
            OutlinedButton(onClick = { onNavigate(Tab.AUTO) }, modifier = Modifier.weight(1f)) {
                Text("Automation")
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier) {
        Column(Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun StorageRing(
    usedFraction: Float,
    modifier: Modifier = Modifier,
    centerTop: String,
    centerBottom: String,
) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    val ring = MaterialTheme.colorScheme.primary
    val inner = MaterialTheme.colorScheme.onSurface

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 26.dp.toPx()
            val inset = stroke
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            drawArc(
                color = track,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            drawArc(
                color = ring,
                startAngle = -90f,
                sweepAngle = 360f * usedFraction.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(centerTop, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = inner)
            Text(centerBottom, style = MaterialTheme.typography.bodySmall, color = inner)
        }
    }
}

private fun usedFraction(total: Long, free: Long): Float {
    if (total <= 0) return 0f
    val used = (total - free).coerceAtLeast(0)
    return (used.toFloat() / total.toFloat())
}
