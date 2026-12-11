package com.lumina.launcher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import kotlinx.coroutines.launch
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.lumina.launcher.data.Settings
import com.lumina.launcher.model.*
import org.json.JSONObject

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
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
    val columnsPref by vm.drawerColumns.collectAsState()
    val shape by vm.drawerShape.collectAsState()
    val labels by vm.showLabels.collectAsState()
    val labelSize by settings.labelSize.collectAsState(12)
    val iconSizePref by settings.iconSize.collectAsState(100)
    val iconJson by vm.categoryIcons.collectAsState()
    val drawerWpUri by settings.wallpaperDrawerUri.collectAsState("")
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val columns = minOf(columnsPref, if (screenWidthDp < 340) 3 else if (screenWidthDp < 400) 4 else 9).coerceAtLeast(2)
    val iconSize = if (screenWidthDp < 340) (iconSizePref * 0.85f).toInt() else iconSizePref
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf<AppInfo?>(null) }
    var tab by remember { mutableStateOf(0) }

    val emojiFor = { cat: String ->
        runCatching { JSONObject(iconJson).optString(cat, "📁") }.getOrDefault("📁")
    }

    val filtered = remember(apps, query, selectedCategory, tab, sorting, layout) {
        var list = apps.filter { it.displayLabel.contains(query, true) }
        when (tab) {
            1 -> list = list.filter { vm.metaFlow.value.firstOrNull { m -> m.packageName == it.packageName }?.favorite == true }
            2 -> list = list.sortedByDescending { it.usageCount }
        }
        if (selectedCategory != null && layout != DrawerLayout.CATEGORIES)
            list = list.filter { it.category == selectedCategory }
        vm.sortedApps(list, sorting)
    }

    Box(modifier.fillMaxSize()) {
        if (drawerWpUri.startsWith("http") || drawerWpUri.startsWith("content://")) {
            AsyncImage(model = drawerWpUri, contentDescription = null,
                modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(
                    MaterialTheme.colorScheme.background.copy(alpha = 0.45f),
                    MaterialTheme.colorScheme.background.copy(alpha = 0.75f)))))
        }

        Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
            Spacer(Modifier.height(52.dp))

            // Modern pill search (filters drawer; trailing icons open full search / AI)
            Box(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(30.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f))
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 6.dp)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search apps…", fontSize = 14.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                        trailingIcon = {
                            Row {
                                if (query.isNotEmpty()) {
                                    IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, null, Modifier.size(18.dp)) }
                                }
                                IconButton(onClick = onOpenSearch) { Icon(Icons.Default.Public, "Search everything") }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent
                        )
                    )
                    IconButton(onClick = onOpenSearch) { Icon(Icons.Default.AutoAwesome, "Ask AI", tint = MaterialTheme.colorScheme.primary) }
                }
            }
            TextButton(onClick = onOpenSearch, modifier = Modifier.align(Alignment.End)) {
                Text("Search contacts, messages, files & web →", fontSize = 11.sp)
            }

            PrimaryTabRow(
                selectedTabIndex = tab,
                containerColor = Color.Transparent
            ) {
                listOf("All", "Favorites", "Most used").forEachIndexed { i, label ->
                    Tab(selected = tab == i, onClick = { tab = i }, text = { Text(label, fontSize = 13.sp) })
                }
            }

            val catNames = remember(filtered) { filtered.map { it.category }.distinct().sorted() }
            val catPages = listOf<String?>(null) + catNames
            val catPageCount by rememberUpdatedState(catPages.size)
            val catPager = rememberPagerState(pageCount = { catPageCount.coerceAtLeast(1) })
            val catScope = rememberCoroutineScope()
            LaunchedEffect(catPager.currentPage) {
                selectedCategory = catPages.getOrNull(catPager.currentPage)
            }
            if (layout == DrawerLayout.CATEGORIES) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 6.dp)) {
                    catPages.forEachIndexed { i, cat ->
                        val selectedTab = catPager.currentPage == i
                        Column(
                            Modifier.clickable { catScope.launch { catPager.animateScrollToPage(i) } }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                if (cat == null) "All" else cat,
                                fontSize = 14.sp,
                                fontWeight = if (selectedTab) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Normal,
                                color = if (selectedTab) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                            )
                            Spacer(Modifier.height(4.dp))
                            Box(Modifier.width(20.dp).height(2.dp).clip(RoundedCornerShape(2.dp))
                                .background(if (selectedTab) MaterialTheme.colorScheme.primary else Color.Transparent))
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.SearchOff, null, Modifier.size(44.dp),
                            tint = MaterialTheme.colorScheme.onSurface.copy(0.4f))
                        Spacer(Modifier.height(10.dp))
                        Text("No apps found", color = MaterialTheme.colorScheme.onSurface.copy(0.6f))
                    }
                }
            } else if (layout == DrawerLayout.LIST) {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(filtered) { app ->
                        DrawerListRow(app, vm, { selected = it })
                    }
                }
            } else if (layout == DrawerLayout.CATEGORIES) {
                val groups = filtered.groupBy { it.category }.toSortedMap()
                val pageCats = listOf<String?>(null) + groups.keys.toList()
                HorizontalPager(state = catPager, modifier = Modifier.fillMaxSize()) { pageIdx ->
                    val cat = pageCats.getOrNull(pageIdx)
                    val pageApps = if (cat == null) filtered else groups[cat].orEmpty()
                    Column(Modifier.fillMaxSize()) {
                        if (cat == null && query.isBlank()) {
                            val recents = pageApps.sortedByDescending { it.lastUsed }.take(8)
                            if (recents.isNotEmpty()) {
                                Text("🕒 Recent", style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(vertical = 8.dp))
                                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                                    recents.forEach { app ->
                                        DrawerGridApp(app, shape, labels, labelSize, iconSize, vm, { selected = it })
                                    }
                                }
                            }
                        } else if (cat != null) {
                            Text("${cat.uppercase()}  ·  ${pageApps.size}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(vertical = 10.dp))
                        }
                        LazyVerticalGrid(GridCells.Fixed(columns), modifier = Modifier.fillMaxSize()) {
                            gridItems(pageApps) { app -> DrawerGridApp(app, shape, labels, labelSize, iconSize, vm, { selected = it }) }
                        }
                    }
                }
            } else {
                LazyVerticalGrid(GridCells.Fixed(columns), modifier = Modifier.fillMaxSize()) {
                    gridItems(filtered) { app ->
                        DrawerGridApp(app, shape, labels, labelSize, iconSize, vm, { selected = it })
                    }
                }
            }
        }
    }

    AppLongPressSheet(selected, { selected = null }, vm)
}

@Composable
private fun DrawerGridApp(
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

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun DrawerListRow(app: AppInfo, vm: LauncherViewModel, onLong: (AppInfo) -> Unit) {
    ListItem(
        headlineContent = { Text(app.displayLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = { Text(app.category, fontSize = 11.sp, maxLines = 1) },
        leadingContent = { AndroidIcon(app.icon, Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))) },
        trailingContent = {
            Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurface.copy(0.35f))
        },
        modifier = Modifier
            .padding(vertical = 2.dp)
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = { vm.launch(app) },
                onLongClick = { onLong(app) }
            )
    )
}
