package com.lumina.launcher.ui.home

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lumina.launcher.data.Settings
import com.lumina.launcher.model.*
import org.json.JSONObject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDrawer(
    vm: LauncherViewModel,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val settings = remember { Settings(context) }
    val apps by vm.visibleApps.collectAsState()
    val layout by vm.drawerLayout.collectAsState()
    val sorting by vm.sortMode.collectAsState()
    val columns by vm.drawerColumns.collectAsState()
    val shape by vm.drawerShape.collectAsState()
    val labels by vm.showLabels.collectAsState()
    val labelSize by settings.labelSize.collectAsState(12)
    val iconSize by settings.iconSize.collectAsState(100)
    val iconJson by vm.categoryIcons.collectAsState()
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf<AppInfo?>(null) }
    var tab by remember { mutableStateOf(0) }

    val emojiFor = { cat: String ->
        runCatching { JSONObject(iconJson).optString(cat, "📁") }.getOrDefault("📁")
    }

    val filtered = remember(apps, query, selectedCategory, layout, sorting, tab) {
        var list = apps.filter { it.displayLabel.contains(query, true) }
        when (tab) {
            1 -> list = list.filter { vm.metaFlow.value.firstOrNull { m -> m.packageName == it.packageName }?.favorite == true }
            2 -> list = list.sortedByDescending { it.usageCount }
        }
        if (selectedCategory != null) list = list.filter { it.category == selectedCategory }
        vm.sortedApps(list, sorting)
    }

    Column(modifier.fillMaxSize().padding(horizontal = 8.dp)) {
        Spacer(Modifier.height(40.dp))
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            placeholder = { Text("Search apps…") },
            leadingIcon = { Icon(Icons.Default.Search, null) },
            trailingIcon = {
                IconButton(onClick = onOpenSearch) { Icon(Icons.Default.AutoAwesome, "Ask AI") }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors()
        )
        Spacer(Modifier.height(8.dp))

        PrimaryTabRow(selectedTabIndex = tab) {
            listOf("All", "Favorites", "Most used").forEachIndexed { i, label ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(label) })
            }
        }

        if (layout == DrawerLayout.CATEGORIES) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
                val categories = apps.map { it.category }.distinct().sorted()
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text("All") }
                )
                categories.forEach { cat ->
                    Spacer(Modifier.width(6.dp))
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                        label = { Text("${emojiFor(cat)} $cat") }
                    )
                }
            }
        }

        if (layout == DrawerLayout.CATEGORIES && selectedCategory == null) {
            val categories = filtered.groupBy { it.category }.toSortedMap()
            LazyVerticalGrid(GridCells.Fixed(columns.coerceAtLeast(1)), modifier = Modifier.fillMaxSize()) {
                categories.forEach { (cat, list) ->
                    item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                        Text("${emojiFor(cat)} ${cat.uppercase()}", style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(vertical = 10.dp))
                    }
                    items(list) { app -> DrawerApp(app, shape, labels, labelSize, iconSize, vm, { selected = it }) }
                }
            }
        } else {
            LazyVerticalGrid(GridCells.Fixed(columns.coerceAtLeast(1)), modifier = Modifier.fillMaxSize()) {
                items(filtered) { app ->
                    DrawerApp(app, shape, labels, labelSize, iconSize, vm, { selected = it })
                }
            }
        }
    }

    AppLongPressSheet(selected, { selected = null }, vm)
}

@Composable
private fun DrawerApp(
    app: AppInfo,
    shape: IconShape,
    labels: Boolean,
    labelSize: Int,
    iconSize: Int,
    vm: LauncherViewModel,
    onLong: (AppInfo) -> Unit
) {
    AppIcon(
        app = app, shape = shape, size = iconSize, showLabel = labels, labelSize = labelSize,
        onClick = { vm.launch(app) }, onLongClick = { onLong(app) },
        modifier = Modifier.fillMaxWidth()
    )
}
