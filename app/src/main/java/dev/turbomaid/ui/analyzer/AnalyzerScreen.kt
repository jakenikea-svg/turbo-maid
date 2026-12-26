package dev.turbomaid.ui.analyzer

import android.os.Environment
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.turbomaid.TurboMaidApp
import dev.turbomaid.core.analyze.Category
import dev.turbomaid.core.analyze.CategoryClassifier
import dev.turbomaid.core.analyze.Squarifier
import dev.turbomaid.core.analyze.TreemapTile
import dev.turbomaid.core.fs.FileMeta
import dev.turbomaid.core.fs.SizeFormatter
import dev.turbomaid.ui.EmptyState
import dev.turbomaid.ui.storageFilter
import java.io.File

private val CATEGORY_COLORS = mapOf(
    Category.IMAGES to Color(0xFF43A047),
    Category.VIDEO to Color(0xFF5C6BC0),
    Category.AUDIO to Color(0xFFFFA726),
    Category.DOCUMENTS to Color(0xFF42A5F5),
    Category.ARCHIVES to Color(0xFF8D6E63),
    Category.APPS to Color(0xFFEC407A),
    Category.OTHER to Color(0xFF9E9E9E),
)

/**
 * Storage tab: what is taking up space. Treemap for the shape of storage,
 * flat list for exact numbers; both views drill into folders and system back
 * walks up one level before leaving the app.
 */
@Composable
fun AnalyzerScreen(hasAccess: Boolean) {
    val context = LocalContext.current
    val container = (context.applicationContext as TurboMaidApp).container
    val rootPath = Environment.getExternalStorageDirectory().absolutePath
    var currentPath by rememberSaveable { mutableStateOf<String?>(null) }
    var metas by remember { mutableStateOf<List<FileMeta>>(emptyList()) }
    var loading by remember { mutableStateOf(hasAccess) }
    var showList by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(currentPath, hasAccess) {
        if (!hasAccess) return@LaunchedEffect
        loading = true
        var target = currentPath ?: rootPath
        var walked = container.scanEngine.walk(listOf(File(target)), storageFilter)
        // If the directory can't be read anymore, fall back to the nearest readable ancestor.
        var guard = 0
        while (walked.isEmpty() && !File(target).canRead() && target != rootPath && guard < 10) {
            target = File(target).parent ?: break
            walked = container.scanEngine.walk(listOf(File(target)), storageFilter)
            guard++
        }
        if (target == rootPath) {
            currentPath = null
        } else if (currentPath != target) {
            currentPath = target
        }
        metas = walked
        loading = false
    }

    // System back first walks up one level; only at the root does it leave the app.
    BackHandler(enabled = currentPath != null) {
        val parent = currentPath?.let { File(it).parent }
        currentPath = parent?.takeIf { it.startsWith(rootPath) && it != rootPath }
    }

    if (!hasAccess) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
            EmptyState(
                icon = Icons.Filled.PieChart,
                title = "Storage access needed",
                subtitle = "TurboMaid maps your storage locally. Grant access with the button above to see what is taking up space.",
            )
        }
        return
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                enabled = currentPath != null,
                onClick = {
                    val parent = currentPath?.let { File(it).parent }
                    currentPath = parent?.takeIf { it.startsWith(rootPath) && it != rootPath }
                },
            ) {
                Icon(Icons.Filled.ArrowUpward, contentDescription = "Up one level")
            }
            Text(
                "Storage",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { showList = !showList }) {
                Icon(
                    if (showList) Icons.Filled.GridView else Icons.AutoMirrored.Filled.List,
                    contentDescription = if (showList) "Switch to treemap view" else "Switch to list view",
                )
            }
        }
        Breadcrumbs(currentPath = currentPath, rootPath = rootPath, onNavigate = { currentPath = it })

        when {
            loading -> {
                Column(
                    Modifier.fillMaxWidth().padding(top = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(8.dp))
                    Text("Scanning…")
                }
            }
            else -> {
                val current = currentPath ?: rootPath
                val childTiles = remember(metas, current) { childrenWithSizes(metas, current) }
                if (childTiles.isEmpty()) {
                    Column(
                        Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            "This folder is empty.",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center,
                        )
                    }
                } else if (showList) {
                    LazyColumn(Modifier.weight(1f)) {
                        items(childTiles.sortedByDescending { it.second }, key = { it.first.path }) { (meta, size) ->
                            ListRow(meta = meta, sizeBytes = size)
                        }
                    }
                } else {
                    TreemapContent(
                        childTiles = childTiles,
                        onDrillDown = { currentPath = it },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/** Breadcrumb chips: Storage › folder › subfolder; every crumb is clickable. */
@Composable
private fun Breadcrumbs(currentPath: String?, rootPath: String, onNavigate: (String?) -> Unit) {
    val crumbs = remember(currentPath) {
        val stack = ArrayDeque<String>()
        var cur = currentPath
        while (cur != null && cur.startsWith(rootPath) && cur.length > rootPath.length) {
            stack.addFirst(File(cur).name)
            cur = File(cur).parent
        }
        buildList {
            add("Storage" to null)
            var acc = rootPath
            for (name in stack) {
                acc = "$acc/$name"
                add(name to acc)
            }
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        crumbs.forEachIndexed { index, (label, path) ->
            if (index > 0) {
                Text(
                    "›",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            val last = index == crumbs.lastIndex
            Text(
                label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (last) FontWeight.Bold else FontWeight.Medium,
                color = if (last) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.primary
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onNavigate(path) }
                    .padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }
    }
}

/** Direct children of [path] paired with their recursive byte size. */
private fun childrenWithSizes(metas: List<FileMeta>, path: String): List<Pair<FileMeta, Long>> {
    val children = metas.filter { it.parentPath == path }
    if (children.isEmpty()) return emptyList()
    val byParent = metas.groupBy { it.parentPath }
    fun sizeOf(meta: FileMeta): Long = if (meta.isDirectory) {
        byParent[meta.path]?.sumOf { sizeOf(it) } ?: 0L
    } else {
        meta.sizeBytes
    }
    return children.map { it to sizeOf(it) }
}

@Composable
private fun ListRow(meta: FileMeta, sizeBytes: Long) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(categoryColor(meta)),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                meta.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                if (meta.isDirectory) "Folder" else CategoryClassifier.classify(meta.name).label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            SizeFormatter.format(sizeBytes),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun TreemapContent(
    childTiles: List<Pair<FileMeta, Long>>,
    onDrillDown: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val areaW = maxWidth.value
        val areaH = maxHeight.value
        val tiles = remember(childTiles, areaW, areaH) {
            Squarifier.squarify(childTiles, areaW, areaH)
        }
        val maxWeight = tiles.maxOfOrNull { it.weight } ?: 1L

        Canvas(Modifier.fillMaxSize()) {
            tiles.forEach { tile ->
                drawRect(
                    color = tileColor(tile, maxWeight),
                    topLeft = Offset(tile.rect.x.dp.toPx(), tile.rect.y.dp.toPx()),
                    size = Size(tile.rect.width.dp.toPx(), tile.rect.height.dp.toPx()),
                )
            }
        }
        tiles.forEach { tile ->
            if (tile.rect.width >= 24f && tile.rect.height >= 18f) {
                Box(
                    Modifier
                        .offset(x = tile.rect.x.dp, y = tile.rect.y.dp)
                        .size(width = tile.rect.width.dp, height = tile.rect.height.dp)
                        .padding(1.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .clickable(enabled = tile.data.isDirectory) { onDrillDown(tile.data.path) }
                        .padding(4.dp),
                ) {
                    Column {
                        Text(
                            tile.data.name,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            SizeFormatter.format(tile.weight),
                            style = MaterialTheme.typography.labelSmall,
                        )
                        if (tile.data.isDirectory && tile.rect.height > 48f) {
                            Spacer(Modifier.height(2.dp))
                            Text("tap to open", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

private fun categoryColor(meta: FileMeta): Color = if (meta.isDirectory) {
    Color(0xFF2E7D32)
} else {
    CATEGORY_COLORS[CategoryClassifier.classify(meta.name)] ?: CATEGORY_COLORS.getValue(Category.OTHER)
}

private fun tileColor(tile: TreemapTile<FileMeta>, maxWeight: Long): Color {
    val base = categoryColor(tile.data)
    val intensity = if (maxWeight <= 0L) {
        0.6f
    } else {
        0.35f + 0.55f * (tile.weight.toFloat() / maxWeight.toFloat())
    }
    return base.copy(alpha = intensity.coerceIn(0.3f, 0.95f))
}
