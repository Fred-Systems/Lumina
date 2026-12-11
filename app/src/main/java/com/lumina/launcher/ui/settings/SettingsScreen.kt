package com.lumina.launcher.ui.settings

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.provider.Settings as AndroidSettings
import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumina.launcher.BuildConfig
import com.lumina.launcher.ai.AIChatScreen
import com.lumina.launcher.data.*
import com.lumina.launcher.hidden.HiddenAppsManager
import com.lumina.launcher.model.*
import com.lumina.launcher.ui.home.AndroidIcon
import com.lumina.launcher.ui.home.LauncherViewModel
import com.lumina.launcher.updates.UpdateChecker
import com.lumina.launcher.usage.UsageBucket
import com.lumina.launcher.usage.UsageTracker
import com.lumina.launcher.wallpaper.BuiltInWallpapers
import com.lumina.launcher.wallpaper.WallpaperManagerHelper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

enum class SettingsCategory(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    HOME("Home screen", Icons.Default.Home),
    DRAWER("App drawer", Icons.Default.Apps),
    DOCK("Dock", Icons.Default.Dashboard),
    APPEARANCE("Appearance & wallpapers", Icons.Default.Palette),
    ICONS("Icons & shapes", Icons.Default.PhotoCamera),
    WIDGETS("Widgets", Icons.Default.Widgets),
    PRIVACY("Privacy & locked apps", Icons.Default.Lock),
    AI("AI assistant", Icons.Default.AutoAwesome),
    SEARCH("Search & T9 dialing", Icons.Default.Search),
    SHORTCUTS("Shortcuts & gestures", Icons.Default.Gesture),
    USAGE("Usage statistics", Icons.Default.QueryStats),
    UPDATES("Updates", Icons.Default.SystemUpdate),
    PERMISSIONS("Permissions", Icons.Default.Key),
    ABOUT("About & setup", Icons.Default.Info)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: LauncherViewModel, onClose: () -> Unit) {
    var category by remember { mutableStateOf(SettingsCategory.HOME) }
    var showAi by remember { mutableStateOf(false) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    if (showAi) {
        AIChatScreen(onClose = { showAi = false })
        return
    }

    ModalNavigationDrawer(
        drawerContent = {
            ModalDrawerSheet {
                Spacer(Modifier.height(20.dp))
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Lumina Settings", style = MaterialTheme.typography.titleLarge)
                }
                HorizontalDivider()
                LazyColumn {
                    items(SettingsCategory.entries) { cat ->
                        NavigationDrawerItem(
                            icon = { Icon(cat.icon, null) },
                            label = { Text(cat.label) },
                            selected = category == cat,
                            onClick = { category = cat; scope.launch { drawerState.close() } }
                        )
                    }
                }
            }
        },
        drawerState = drawerState
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(category.label) },
                    navigationIcon = { IconButton(onClick = { scope.launch { drawerState.open() } }) { Icon(Icons.Default.Menu, null) } },
                    actions = { IconButton(onClick = onClose) { Icon(Icons.Default.Close, null) } }
                )
            }
        ) { padding ->
            Column(Modifier.padding(padding).fillMaxSize()) {
                when (category) {
                    SettingsCategory.HOME -> HomeSettings(vm)
                    SettingsCategory.DRAWER -> DrawerSettings(vm)
                    SettingsCategory.DOCK -> DockSettings(vm)
                    SettingsCategory.APPEARANCE -> AppearanceSettings(vm)
                    SettingsCategory.ICONS -> IconSettings(vm)
                    SettingsCategory.WIDGETS -> WidgetSettings(vm, onOpenAi = { showAi = true })
                    SettingsCategory.PRIVACY -> PrivacySettings(vm)
                    SettingsCategory.AI -> AiSettings(vm, onOpenChat = { showAi = true })
                    SettingsCategory.SEARCH -> SearchSettings(vm)
                    SettingsCategory.SHORTCUTS -> ShortcutSettings(vm)
                    SettingsCategory.USAGE -> UsageSettings(vm)
                    SettingsCategory.UPDATES -> UpdateSettings(vm)
                    SettingsCategory.PERMISSIONS -> PermissionSettings(vm)
                    SettingsCategory.ABOUT -> AboutSettings(vm)
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text.uppercase(), style = MaterialTheme.typography.titleSmall.copy(letterSpacing = 2.sp),
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp))
}

@Composable
private fun IntSlider(label: String, value: Int, range: IntRange, onChanged: (Int) -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text("$label: $value", fontSize = 13.sp)
        Slider(value = value.toFloat(), valueRange = range.first.toFloat()..range.last.toFloat(),
            onValueChange = { onChanged(it.toInt()) }, steps = range.last - range.first - 1)
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, subtitle: String? = null, onChanged: (Boolean) -> Unit) {
    Column {
        ListItem(
            headlineContent = { Text(label, fontSize = 14.sp) },
            supportingContent = subtitle?.let { { Text(it, fontSize = 11.sp) } },
            trailingContent = { Switch(checked, onChanged) }
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f),
            modifier = Modifier.padding(horizontal = 16.dp))
    }
}

@Composable
private fun HomeSettings(vm: LauncherViewModel) {
    val scope = rememberCoroutineScope()
    val cols by vm.homeColumns.collectAsState()
    val rows by vm.homeRows.collectAsState()
    val loop by vm.settings.homeLoop.collectAsState(true)
    val labels by vm.showLabels.collectAsState()
    val anim by vm.animations.collectAsState()
    val swipe by vm.swipeUpSearch.collectAsState()
    val haptics by vm.settings.haptics.collectAsState(true)
    val dockAuto by vm.settings.flow.collectAsState(null)
    LazyColumn(Modifier.fillMaxSize()) {
        item { SectionTitle("Grid") }
        item { IntSlider("Apps per row", cols, 2..8) { scope.launch { vm.settings.setHomeColumns(it) } } }
        item { IntSlider("Rows per page", rows, 3..9) { scope.launch { vm.settings.setHomeRows(it) } } }
        item { SwitchRow("Loop home pages", loop) { scope.launch { vm.settings.setHomeLoop(it) } } }
        item { SwitchRow("Show app labels", labels) { scope.launch { vm.settings.setShowLabels(it) } } }
        item { SwitchRow("Smooth animations", anim) { scope.launch { vm.settings.setAnimations(it) } } }
        item { SwitchRow("Haptic feedback", haptics) { scope.launch { vm.settings.setHaptics(it) } } }
        item { SwitchRow("Swipe up opens search", swipe, "Swipe up anywhere on the home screen") { scope.launch { vm.settings.setSwipeUpSearch(it) } } }
        item { SectionTitle("Layout presets") }
        item {
            Row(Modifier.padding(horizontal = 16.dp)) {
                listOf("Default", "Minimal", "Power user").forEach { p ->
                    Button(onClick = { vm.layout.applyPreset(p) }, Modifier.padding(end = 8.dp)) { Text(p) }
                }
            }
        }
    }
}

@Composable
private fun DrawerSettings(vm: LauncherViewModel) {
    val scope = rememberCoroutineScope()
    val layout by vm.drawerLayout.collectAsState()
    val sort by vm.sortMode.collectAsState()
    val cols by vm.drawerColumns.collectAsState()
    val icons by vm.categoryIcons.collectAsState("{}")
    var customCategory by remember { mutableStateOf("") }
    val categories = vm.visibleApps.value.map { it.category }.distinct().sorted()
    LazyColumn(Modifier.fillMaxSize()) {
        item { SectionTitle("Layout") }
        item {
            ListItem(headlineContent = { Text("Drawer style") }, trailingContent = {
                var expanded by remember { mutableStateOf(false) }
                Box {
                    Button(onClick = { expanded = true }) { Text(layout.label) }
                    DropdownMenu(expanded, { expanded = false }) {
                        DrawerLayout.entries.forEach { o ->
                            DropdownMenuItem(text = { Text(o.label) }, onClick = { scope.launch { vm.settings.setDrawerLayout(o) }; expanded = false })
                        }
                    }
                }
            })
        }
        item {
            ListItem(headlineContent = { Text("Sort apps") }, trailingContent = {
                var expanded by remember { mutableStateOf(false) }
                Box {
                    Button(onClick = { expanded = true }) { Text(sort.label) }
                    DropdownMenu(expanded, { expanded = false }) {
                        SortMode.entries.forEach { o ->
                            DropdownMenuItem(text = { Text(o.label) }, onClick = { scope.launch { vm.settings.setSortMode(o) }; expanded = false })
                        }
                    }
                }
            })
        }
        item { IntSlider("Apps per row", cols, 2..9) { scope.launch { vm.settings.setDrawerColumns(it) } } }
        item { SectionTitle("Category icons") }
        items(categories) { cat ->
            val emoji = runCatching { org.json.JSONObject(icons).optString(cat, "📁") }.getOrDefault("📁")
            ListItem(
                headlineContent = { Text(cat) },
                leadingContent = { Text(emoji, fontSize = 20.sp) },
                trailingContent = {
                    OutlinedTextField(customCategory, { customCategory = it }, label = { Text("Emoji") },
                        singleLine = true, modifier = Modifier.width(110.dp))
                    TextButton(onClick = {
                        val map = runCatching { org.json.JSONObject(icons) }.getOrDefault(org.json.JSONObject())
                        map.put(cat, customCategory)
                        scope.launch { vm.settings.setCategoryIcons(map.toString()) }
                    }) { Text("Save") }
                }
            )
        }
        item {
            Text("Most used updates automatically as you open apps. Alphabetical, recently used and by-category are available.",
                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.6f),
                modifier = Modifier.padding(16.dp))
        }
    }
}

@Composable
private fun DockSettings(vm: LauncherViewModel) {
    val scope = rememberCoroutineScope()
    val cols by vm.dockColumns.collectAsState()
    val rows by vm.settings.flow.collectAsState(null)
    val loop by vm.settings.dockLoop.collectAsState(true)
    val pagesEnabled by vm.settings.flow.collectAsState(null)
    LazyColumn(Modifier.fillMaxSize()) {
        item { SectionTitle("Dock") }
        item { IntSlider("Apps per row", cols, 2..8) { scope.launch { vm.settings.setDockColumns(it) } } }
        item { SwitchRow("Loop dock pages", loop) { scope.launch { vm.settings.setDockLoop(it) } } }
        item { SwitchRow("Learn my habits", vm.habitLearning.value, "On by default. Lumina learns which apps you open at different times of day, on-device only.") { scope.launch { vm.settings.setHabitLearning(it) } } }
        item { SwitchRow("Smart dock (time-aware)", vm.smartDockEnabled.value, "First dock page always shows the apps you use most at this time of day, and keeps changing.") { scope.launch { vm.settings.setSmartDock(it) } } }
        item {
            Text("Long-press an app → Add to dock. When there are more apps than fit, swipe the dock to reach page 2 and 3. " +
                    "Enable looping to wrap back to the first page.", fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(0.7f), modifier = Modifier.padding(16.dp))
        }
    }
}

@Composable
private fun DeviceThemeControls(context: Context) {
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("") }
    fun applyDeviceTheme(modeName: String) {
        val mode = when (modeName) {
            "Dark" -> 2 // UiModeManager.MODE_NIGHT_YES
            "Light" -> 1 // UiModeManager.MODE_NIGHT_NO
            else -> 0 // UiModeManager.MODE_NIGHT_AUTO
        }
        try {
            val um = context.getSystemService("uimode") ?: throw IllegalStateException("UiMode service unavailable")
            val cls = Class.forName("android.app.UiModeManager")
            cls.getMethod("setNightMode", Int::class.javaPrimitiveType).invoke(um, mode)
            status = "Device theme set to $modeName"
        } catch (e: Exception) {
            status = "Android only lets system apps set the whole-device theme directly. " +
                "Opening Display settings — set Dark theme there, or grant Lumina the WRITE_SECURE_SETTINGS permission via adb."
            context.startActivity(android.content.Intent(android.provider.Settings.ACTION_DISPLAY_SETTINGS).apply {
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        }
    }
    Column(Modifier.padding(16.dp)) {
        Text("Also switch the entire phone (other apps included) between Light, Dark and Auto.",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.7f))
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Light", "Dark", "Auto").forEach { name ->
                Button(onClick = { applyDeviceTheme(name) }) { Text(name) }
            }
        }
        if (status.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(status, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun AppearanceSettings(vm: LauncherViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val theme by vm.themeMode.collectAsState()
    val mode by vm.settings.wallpaperMode.collectAsState(WallpaperMode.STATIC)
    val wpHelper = remember { WallpaperManagerHelper(context) }
    var aiPreviewUrl by remember { mutableStateOf<String?>(null) }
    var aiPreviewTarget by remember { mutableStateOf(WallpaperTarget.HOME) }
    val launcher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) scope.launch {
            val (target, _) = wallpaperTarget.value ?: (WallpaperTarget.HOME to "")
            wpHelper.apply(target, uri)
        }
    }
    LazyColumn(Modifier.fillMaxSize()) {
        item { SectionTitle("Theme") }
        item {
            ListItem(headlineContent = { Text("Theme mode") }, trailingContent = {
                var expanded by remember { mutableStateOf(false) }
                Box {
                    Button(onClick = { expanded = true }) { Text(theme.label) }
                    DropdownMenu(expanded, { expanded = false }) {
                        ThemeMode.entries.forEach { o ->
                            DropdownMenuItem(text = { Text(o.label) }, onClick = { scope.launch { vm.settings.setThemeMode(o) }; expanded = false })
                        }
                    }
                }
            })
        }
        item { Text("Includes Light, Dark, Midnight, AMOLED, Sunrise, Forest, Ocean, Lavender, Monochrome, auto by time and auto by weather. Dark is the default.",
            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.6f), modifier = Modifier.padding(16.dp)) }
        item { SectionTitle("Whole-device theme") }
        item { DeviceThemeControls(context) }
        item { SectionTitle("Wallpaper mode") }
        item {
            ListItem(headlineContent = { Text("Behavior") }, trailingContent = {
                var expanded by remember { mutableStateOf(false) }
                Box {
                    Button(onClick = { expanded = true }) { Text(mode.label) }
                    DropdownMenu(expanded, { expanded = false }) {
                        WallpaperMode.entries.forEach { o ->
                            DropdownMenuItem(text = { Text(o.label) }, onClick = { scope.launch { vm.settings.setWallpaperMode(o) }; expanded = false })
                        }
                    }
                }
            })
        }
        item { SectionTitle("Set wallpaper") }
        items(WallpaperTarget.entries) { target ->
            ListItem(headlineContent = { Text(target.label) },
                trailingContent = {
                    TextButton(onClick = { wallpaperTarget.value = target to ""; launcher.launch("image/*") }) { Text("Gallery") }
                })
        }
        item { SectionTitle("Built-in wallpapers (weather-aware)") }
        item {
            LazyVerticalGrid(GridCells.Fixed(3), Modifier.height(320.dp)) {
                gridItems(BuiltInWallpapers.ALL) { wall ->
                    Box(Modifier.padding(4.dp).height(100.dp).clip(MaterialTheme.shapes.medium)
                        .background(androidx.compose.ui.graphics.Brush.verticalGradient(wall.colors.map { Color(it) }))
                        .clickable { scope.launch { wpHelper.apply(WallpaperTarget.HOME, null); vm.settings.setWallpaperUri(WallpaperTarget.HOME, "builtin:${wall.id}") } },
                        contentAlignment = Alignment.BottomCenter) {
                        Text(wall.name, color = Color.White, fontSize = 10.sp,
                            modifier = Modifier.background(Color.Black.copy(0.4f)).fillMaxWidth().padding(4.dp))
                    }
                }
            }
        }
        item { SectionTitle("AI wallpaper (free, no sign-up)") }
        item {
            var prompt by remember { mutableStateOf("") }
            var target by remember(wallpaperTarget) { mutableStateOf(WallpaperTarget.HOME) }
            Column(Modifier.padding(16.dp)) {
                Text("Describe any wallpaper — nature, ocean, sunset, space… Lumina generates it with a free image service (no account or key).",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.7f))
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(prompt, { prompt = it }, label = { Text("e.g. misty pine forest at sunrise, cinematic") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WallpaperTarget.entries.filter { it != WallpaperTarget.ALL }.forEach { t ->
                        FilterChip(selected = target == t, onClick = { target = t }, label = { Text(t.label) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                Button(onClick = {
                    if (prompt.isBlank()) return@Button
                    val encoded = java.net.URLEncoder.encode(prompt, "UTF-8")
                    aiPreviewUrl = "https://image.pollinations.ai/prompt/$encoded?width=1080&height=1920&seed=${(Math.random() * 100000).toInt()}&nologo=true&enhance=true"
                    aiPreviewTarget = target
                }, enabled = prompt.isNotBlank()) { Text("Generate & preview") }
            }
        }
        item { Text("Choose Weather mode to switch to a matching wallpaper automatically, or Daily for a fresh look each day.",
            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.6f), modifier = Modifier.padding(16.dp)) }
    }

    aiPreviewUrl?.let { url ->
        AlertDialog(
            onDismissRequest = { aiPreviewUrl = null },
            title = { Text("Your AI wallpaper") },
            text = {
                Column {
                    coil.compose.AsyncImage(
                        model = url, contentDescription = "AI wallpaper preview",
                        modifier = Modifier.fillMaxWidth().height(320.dp).clip(MaterialTheme.shapes.medium),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("Use it as wallpaper, save it to Lumina's gallery, or save it to your device gallery.",
                        fontSize = 12.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        wpHelper.apply(aiPreviewTarget, Uri.parse(url))
                        vm.settings.setWallpaperUri(aiPreviewTarget, url)
                    }
                    aiPreviewUrl = null
                }) { Text("Use as ${aiPreviewTarget.label} wallpaper") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        scope.launch {
                            com.lumina.launcher.util.ImageSaver.download(url)?.let { bmp ->
                                com.lumina.launcher.util.ImageSaver.saveToLumina(context, bmp, "wallpapers", "ai_wallpaper_${System.currentTimeMillis()}")
                            }
                        }
                    }) { Text("Save to Lumina") }
                    TextButton(onClick = {
                        scope.launch {
                            com.lumina.launcher.util.ImageSaver.download(url)?.let { bmp ->
                                com.lumina.launcher.util.ImageSaver.saveToDeviceGallery(context, bmp, "lumina_wallpaper_${System.currentTimeMillis()}")
                            }
                        }
                    }) { Text("Save to gallery") }
                }
            }
        )
    }
}

private val wallpaperTarget = mutableStateOf<Pair<WallpaperTarget, String>?>(null)

@Composable
private fun IconSettings(vm: LauncherViewModel) {
    val scope = rememberCoroutineScope()
    val home by vm.homeShape.collectAsState()
    val drawer by vm.drawerShape.collectAsState()
    val iconStyle by vm.settings.iconStyle.collectAsState("GLASS")
    val size by vm.settings.iconSize.collectAsState(100)
    val labels by vm.showLabels.collectAsState()
    LazyColumn(Modifier.fillMaxSize()) {
        item { SectionTitle("Icon shapes") }
        item { ShapePicker("Home", home) { scope.launch { vm.settings.setHomeIconShape(it) } } }
        item { ShapePicker("Drawer", drawer) { scope.launch { vm.settings.setDrawerIconShape(it) } } }
        item {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text("Icon style", fontSize = 13.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = iconStyle == "GLASS",
                        onClick = { scope.launch { vm.settings.setIconStyle("GLASS") } },
                        label = { Text("✨ Glass (semi-transparent)") })
                    FilterChip(selected = iconStyle == "ORIGINAL",
                        onClick = { scope.launch { vm.settings.setIconStyle("ORIGINAL") } },
                        label = { Text("🎨 Original colors") })
                }
            }
        }
        item { IntSlider("Icon size", size, 70..130) { scope.launch { vm.settings.setIconSize(it) } } }
        item { SwitchRow("Show labels", labels) { scope.launch { vm.settings.setShowLabels(it) } } }
        item { SectionTitle("Per-app icons") }
        item {
            Text("Long-press any app → Change icon. Pick from your gallery or describe any image; Lumina generates it with a free, no-signup image service. You can also rename any app and choose a 3D, glass, neon or other shape just for it.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.7f), modifier = Modifier.padding(16.dp))
        }
    }
}

@Composable
private fun ShapePicker(label: String, current: IconShape, onPick: (IconShape) -> Unit) {
    Column(Modifier.padding(16.dp)) {
        Text(label, fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            IconShape.entries.forEach { s ->
                FilterChip(selected = current == s, onClick = { onPick(s) }, label = { Text(s.label) })
                Spacer(Modifier.width(6.dp))
            }
        }
    }
}

@Composable
private fun WidgetSettings(vm: LauncherViewModel, onOpenAi: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember { LuminaDatabase.get(context).widgets() }
    val widgets by dao.flow().collectAsState(emptyList())
    var showAdd by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize()) {
        item { SectionTitle("Your widgets") }
        items(widgets) { w ->
            ListItem(headlineContent = { Text(runCatching { WidgetType.valueOf(w.type) }.getOrDefault(WidgetType.DIGITAL_CLOCK).label) },
                supportingContent = { Text("Page ${w.page + 1} · ${w.widthCells}×${w.heightCells}") },
                trailingContent = { IconButton(onClick = { scope.launch { dao.remove(w.id) } }) { Icon(Icons.Default.Delete, null) } })
        }
        item {
            Button(onClick = { showAdd = true }, Modifier.padding(16.dp)) { Text("Add widget") }
        }
        item {
            ListItem(headlineContent = { Text("Notification access") },
                supportingContent = { Text("Required for the notification widget") },
                trailingContent = {
                    TextButton(onClick = {
                        context.startActivity(android.content.Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS").apply {
                            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        })
                    }) { Text("Enable") }
                })
        }
        item {
            ListItem(headlineContent = { Text("Weather city") },
                trailingContent = {
                    var city by remember { mutableStateOf(vm.weatherCity.value) }
                    OutlinedTextField(city, { city = it }, singleLine = true, modifier = Modifier.width(130.dp))
                    TextButton(onClick = { scope.launch { vm.settings.setWeatherCity(city) } }) { Text("Save") }
                })
        }
        item {
            ListItem(headlineContent = { Text("Zmanim location") },
                trailingContent = {
                    var loc by remember { mutableStateOf(vm.zmanimLocation.value) }
                    OutlinedTextField(loc, { loc = it }, singleLine = true, modifier = Modifier.width(110.dp))
                    TextButton(onClick = { scope.launch { vm.settings.setZmanimLocation(loc) } }) { Text("Save") }
                })
        }
        item { SwitchRow("24-hour clock", vm.clock24h.value) { scope.launch { vm.settings.setClock24h(it) } } }
        item { SwitchRow("Show seconds", vm.showSeconds.value) { scope.launch { vm.settings.setShowSeconds(it) } } }
        item { Text("Available: analog & digital clocks, weather, Jewish zmanim (sunrise, sunset, candle lighting, shacharit, mincha, havdalah), notifications, status bar, battery, calendar, notes, to-do, music, steps, AI assistant, search, shortcuts, countdown, daily quote, world clock and more.",
            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.6f), modifier = Modifier.padding(16.dp)) }
    }
    if (showAdd) {
        AlertDialog(onDismissRequest = { showAdd = false }, title = { Text("Add a widget") },
            text = {
                LazyColumn {
                    items(WidgetType.entries) { t ->
                        ListItem(headlineContent = { Text(t.label) }, modifier = Modifier.clickable {
                            scope.launch { dao.add(WidgetEntity(type = t.name, page = vm.layout.homePage)) }
                            showAdd = false
                        })
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAdd = false }) { Text("Done") } })
    }
}

@Composable
private fun PrivacySettings(vm: LauncherViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val manager = remember { HiddenAppsManager(context) }
    val hasPassword by vm.passwordConfigured.collectAsState(false)
    val biometric by vm.settings.biometricEnabled.collectAsState(false)
    val timeout by vm.settings.lockTimeout.collectAsState(60_000)
    val lockOnExit by vm.settings.lockOnExit.collectAsState(true)
    val lockedAccess by vm.lockedAccess.collectAsState()
    var pass by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }
    LazyColumn(Modifier.fillMaxSize()) {
        item { SectionTitle("Locked area password") }
        item {
            Column(Modifier.padding(16.dp)) {
                OutlinedTextField(pass, { pass = it }, label = { Text("New password") },
                    visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(confirm, { confirm = it }, label = { Text("Confirm password") },
                    visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
                Row {
                    Button(onClick = {
                        scope.launch {
                            val r = manager.setPassword(pass, confirm)
                            msg = if (r.isSuccess) "Password set" else r.exceptionOrNull()?.message
                        }
                    }) { Text("Set / change") }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(onClick = { scope.launch { manager.removePassword(); msg = "Password removed" } }) { Text("Remove") }
                }
                msg?.let { Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary) }
            }
        }
        item { SwitchRow("Biometric unlock", biometric, "Use fingerprint / face when available") {
            scope.launch { vm.settings.setBiometric(it) }
        } }
        item {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text("Where to open Locked Apps", fontSize = 13.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                Text(if (lockedAccess == "TOP_BAR") "The lock button is in the top-right corner."
                else "No lock button on top — use your chosen hidden gesture (password still required).",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.6f))
                Spacer(Modifier.height(8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "TOP_BAR" to "🔒 Top bar button",
                        "LONG_PRESS_TITLE" to "✋ Long-press 'Lumina'",
                        "DOUBLE_TAP" to "👆👆 Double-tap home",
                        "CLOCK_TAP" to "🕐 Tap clock widget"
                    ).forEach { (value, label) ->
                        FilterChip(selected = lockedAccess == value,
                            onClick = { scope.launch { vm.settings.setLockedAccess(value) } },
                            label = { Text(label, fontSize = 11.sp) })
                    }
                }
            }
        }
        item { IntSlider("Auto-lock after (minutes)", (timeout / 60000).toInt(), 1..60) {
            scope.launch { vm.settings.setLockTimeout(it * 60000L) }
        } }
        item { SwitchRow("Lock on leaving app", lockOnExit) { scope.launch { vm.settings.setLockOnExit(it) } } }
        item { SectionTitle("Hidden apps") }
        item {
            ListItem(headlineContent = { Text("Manage locked apps") },
                supportingContent = { Text("Set a password, hide apps, unhide apps") },
                modifier = Modifier.clickable { /* opened from launcher */ })
        }
        item {
            Text("Hidden apps are excluded from the app drawer, home screen, search (including contacts/messages results), " +
                    "suggestions, recents, widget pickers and shortcut creation. Your phone's stock Settings app cannot hide " +
                    "apps from Lumina — hide that app here and manage everything in Lumina Settings.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.7f), modifier = Modifier.padding(16.dp))
        }
        item { SectionTitle("Safe Mode") }
        item { SafeModeSettings(vm) }
        item {
            Text("Safe Mode is separate from Locked Apps. Set its password (you must confirm it), choose which apps are allowed, " +
                    "then lock down: only those apps are available and exiting — or changing them — needs the Safe Mode password. " +
                    "Locked apps stay hidden in Safe Mode too.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.7f), modifier = Modifier.padding(16.dp))
        }
    }
}

@Composable
private fun SafeModeSettings(vm: LauncherViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val manager = remember { com.lumina.launcher.hidden.SafeModeManager(context) }
    val pwSet by vm.safePasswordSet.collectAsState()
    val active by vm.safeModeActive.collectAsState()
    var pass by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }
    val safeApps = remember(refreshKey) { manager.safeApps() }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(if (pwSet) "Safe Mode password is set" else "No Safe Mode password yet",
            fontSize = 13.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
        OutlinedTextField(pass, { pass = it }, label = { Text("New Safe Mode password") },
            visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(confirm, { confirm = it }, label = { Text("Confirm password") },
            visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
        Row {
            Button(onClick = {
                scope.launch {
                    val r = manager.setPassword(pass, confirm)
                    msg = if (r.isSuccess) { pass = ""; confirm = ""; "Safe Mode password saved" }
                    else r.exceptionOrNull()?.message
                }
            }) { Text("Set / change") }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = {
                scope.launch { manager.removePassword(); msg = "Safe Mode password removed (Safe Mode off)" }
            }) { Text("Remove") }
        }
        msg?.let { Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary) }
        Spacer(Modifier.height(8.dp))
        Button(onClick = {
            scope.launch { manager.lockDown(); msg = "Safe Mode locked down — only allowed apps will show" }
        }, enabled = pwSet && !active) { Text("Lock down into Safe Mode") }
        if (active) {
            Text("Safe Mode is currently active. Exit from the Safe Mode screen with its password.",
                fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(8.dp))
        Text("Allowed apps (${safeApps.size}) — manage the list inside Safe Mode with + (password required):",
            fontSize = 12.sp)
        safeApps.forEach { pkg ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(pkg.substringAfterLast('.'), fontSize = 12.sp, modifier = Modifier.weight(1f))
                IconButton(onClick = {
                    manager.removeSafeApp(pkg); refreshKey++
                }) { Icon(Icons.Default.Delete, null, Modifier.size(18.dp)) }
            }
        }
    }
}

@Composable
private fun AiSettings(vm: LauncherViewModel, onOpenChat: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val provider by vm.settings.aiProvider.collectAsState("pollinations")
    val model by vm.settings.aiModel.collectAsState("")
    val key by vm.settings.aiKey.collectAsState("")
    val prompt by vm.settings.aiSystemPrompt.collectAsState("")
    val memory by vm.settings.aiMemoryEnabled.collectAsState(true)
    val temp by vm.settings.aiTemperature.collectAsState(0.7f)
    val aiName by vm.settings.aiName.collectAsState("")
    val memoryText by vm.settings.memoryText.collectAsState("")
    var showModelPicker by remember { mutableStateOf(false) }
    var fetchedModels by remember { mutableStateOf<List<String>>(emptyList()) }
    var fetchingModels by remember { mutableStateOf(false) }
    var fetchError by remember { mutableStateOf<String?>(null) }
    val aiRepo = remember { com.lumina.launcher.ai.AIRepository(context) }
    val currentPreset = AI_PRESETS.firstOrNull { it.id == provider } ?: AI_PRESETS[0]

    // Auto-fetch the live model list whenever the provider changes; auto-select the newest.
    LaunchedEffect(provider) {
        val preset = AI_PRESETS.firstOrNull { it.id == provider } ?: return@LaunchedEffect
        if (preset.id == "custom" || preset.baseUrl.isBlank()) return@LaunchedEffect
        fetchingModels = true
        fetchError = null
        aiRepo.fetchModels(preset, key)
            .onSuccess { list ->
                fetchedModels = list
                if (list.isNotEmpty() && (model.isBlank() || model !in list)) {
                    scope.launch { vm.settings.setAiModel(list.first()) }
                }
            }
            .onFailure { fetchError = it.message }
        fetchingModels = false
    }
    LazyColumn(Modifier.fillMaxSize()) {
        item { SectionTitle("Provider") }
        items(AI_PRESETS) { p ->
            ListItem(
                headlineContent = { Text(p.displayName) },
                supportingContent = { Text(p.defaultModel) },
                trailingContent = { if (provider == p.id) Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary) },
                modifier = Modifier.clickable { scope.launch { vm.settings.setAiProvider(p.id); vm.settings.setAiModel("") } }
            )
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                OutlinedTextField(aiName, { scope.launch { vm.settings.setAiName(it) } },
                    label = { Text("Assistant name (what you call me)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text("Model: ${model.ifBlank { currentPreset.defaultModel }}", fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                Button(onClick = {
                    fetchingModels = true
                    scope.launch {
                        aiRepo.fetchModels(currentPreset, key)
                            .onSuccess { fetchedModels = it; fetchError = null }
                            .onFailure { fetchedModels = emptyList(); fetchError = it.message }
                        fetchingModels = false
                        showModelPicker = true
                    }
                }, enabled = !fetchingModels) {
                    Text(if (fetchingModels) "Fetching models…" else "Fetch current models for ${currentPreset.displayName}")
                }
                Text("Grabs the live model list from ${currentPreset.displayName} with your API key, so the choice is always up to date.",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.6f))
            }
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text("Available models (live from ${currentPreset.displayName})", fontSize = 13.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                when {
                    fetchingModels -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Fetching live models…", fontSize = 12.sp)
                    }
                    fetchedModels.isNotEmpty() -> fetchedModels.take(25).forEach { m ->
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable { scope.launch { vm.settings.setAiModel(m) } }
                                .padding(vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = model == m, onClick = { scope.launch { vm.settings.setAiModel(m) } })
                            Text(m, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            if (model == m) Text("current", fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    else -> Text(
                        fetchError?.let { "Couldn't load models: $it" } ?: "Tap Fetch to load the current live list.",
                        fontSize = 11.sp, color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
        item { SectionTitle("Credentials") }
        item {
            Column(Modifier.padding(16.dp)) {
                OutlinedTextField(key, { scope.launch { vm.settings.setAiKey(it) } },
                    label = { Text("API key") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    visualTransformation = PasswordVisualTransformation())
                OutlinedTextField(model, { scope.launch { vm.settings.setAiModel(it) } },
                    label = { Text("Model override (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Keys are stored only on your device. Ollama (local) needs no key.",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.6f))
            }
        }
        item { SwitchRow("Memory (saved facts)", memory) { scope.launch { vm.settings.setAiMemory(it) } } }
        run {
            val facts = memoryText.lines().filter { it.isNotBlank() }
            if (memory && facts.isNotEmpty()) {
                item { SectionTitle("What ${aiName.ifBlank { "your assistant" }} remembers") }
                items(facts) { fact ->
                    ListItem(
                        headlineContent = { Text(fact.removePrefix("- ").trim(), fontSize = 12.sp) },
                        trailingContent = {
                            IconButton(onClick = {
                                scope.launch {
                                    val remaining = memoryText.lines().filter { it != fact }.joinToString("\n")
                                    vm.settings.setMemoryText(remaining)
                                }
                            }) { Icon(Icons.Default.Delete, "Forget this", tint = MaterialTheme.colorScheme.error) }
                        }
                    )
                }
                item {
                    TextButton(onClick = { scope.launch { vm.settings.setMemoryText("") } }, modifier = Modifier.padding(horizontal = 12.dp)) {
                        Text("Forget everything", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
        item {
            Column(Modifier.padding(16.dp)) {
                Text("Temperature: ${String.format("%.1f", temp)}", fontSize = 13.sp)
                Slider(value = temp, onValueChange = { scope.launch { vm.settings.setAiTemperature(it) } }, valueRange = 0f..2f)
                OutlinedTextField(prompt, { scope.launch { vm.settings.setAiSystemPrompt(it) } },
                    label = { Text("System prompt") }, modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp))
            }
        }
        item { Button(onClick = onOpenChat, Modifier.padding(16.dp)) { Text("Open AI chat") } }
        item { Text("Say “open WhatsApp”, “call Mom” or “search weather” in chat and Lumina will act on your phone. " +
            "Images are always generated with Pollinations AI (free, no sign-up) when your provider can't make images.",
            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.6f), modifier = Modifier.padding(16.dp)) }
    }

    if (showModelPicker) {
        AlertDialog(
            onDismissRequest = { showModelPicker = false },
            title = { Text("Models from ${currentPreset.displayName}") },
            text = {
                if (fetchedModels.isEmpty()) {
                    Text("No models returned.${fetchError?.let { "\n\nError: $it" } ?: ""} Check your API key / provider, or type a model name manually.", fontSize = 12.sp)
                } else {
                    LazyColumn(Modifier.heightIn(max = 420.dp)) {
                        items(fetchedModels) { m ->
                            ListItem(
                                headlineContent = { Text(m, fontSize = 13.sp) },
                                trailingContent = { if (model == m) Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary) },
                                modifier = Modifier.clickable {
                                    scope.launch { vm.settings.setAiModel(m) }
                                    showModelPicker = false
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showModelPicker = false }) { Text("Close") } }
        )
    }
}

@Composable
private fun SearchSettings(vm: LauncherViewModel) {
    val scope = rememberCoroutineScope()
    val s = vm.settings
    val t9 by vm.t9Dialing.collectAsState(true)
    val auto by vm.t9AutoOpen.collectAsState(true)
    val swipe by vm.swipeUpSearch.collectAsState(true)
    val contacts by s.searchContacts.collectAsState(false)
    val messages by s.searchMessages.collectAsState(false)
    val files by s.searchFiles.collectAsState(false)
    val apps by s.searchApps.collectAsState(true)
    val web by s.searchWeb.collectAsState(true)
    val recents by s.recentsEnabled.collectAsState(true)
    val suggestions by s.suggestionsEnabled.collectAsState(true)
    LazyColumn(Modifier.fillMaxSize()) {
        item { SectionTitle("Search sources") }
        item { SwitchRow("Apps", apps) { scope.launch { s.setSearchApps(it) } } }
        item { SwitchRow("Contacts (needs permission)", contacts) { scope.launch { s.setSearchContacts(it) } } }
        item { SwitchRow("Message threads (needs permission)", messages) { scope.launch { s.setSearchMessages(it) } } }
        item { SwitchRow("Files (needs permission)", files) { scope.launch { s.setSearchFiles(it) } } }
        item { SwitchRow("Web search", web) { scope.launch { s.setSearchWeb(it) } } }
        item { SectionTitle("Behavior") }
        item { SwitchRow("Swipe up gesture enabled", swipe) { scope.launch { s.setSwipeUpSearch(it) } } }
        item {
            val swipeAction by vm.swipeUpAction.collectAsState()
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text("Swipe up opens", fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = swipeAction == "DRAWER", onClick = { scope.launch { s.setSwipeUpAction("DRAWER") } }, label = { Text("App drawer") })
                    FilterChip(selected = swipeAction == "SEARCH", onClick = { scope.launch { s.setSwipeUpAction("SEARCH") } }, label = { Text("Search") })
                }
            }
        }
        item { SwitchRow("T9 dialing", t9, "Typing numbers searches names and dials instantly") { scope.launch { s.setT9Dialing(it) } } }
        item { SwitchRow("Open dialer automatically", auto, "After typing a phone number") { scope.launch { s.setT9AutoOpen(it) } } }
        item { SwitchRow("Show recents", recents) { scope.launch { s.setFlowBool("recents_enabled", it) } } }
        item { SwitchRow("Show suggestions", suggestions) { scope.launch { s.setFlowBool("suggestions_enabled", it) } } }
    }
}

@Composable
private fun ShortcutSettings(vm: LauncherViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val manager = remember { com.lumina.launcher.shortcuts.ShortcutManager(context) }
    val shortcuts by manager.shortcuts.collectAsState(emptyList())
    var app by remember { mutableStateOf<AppInfo?>(null) }
    var gesture by remember { mutableStateOf(GestureType.SINGLE_CLICK) }
    var keys by remember { mutableStateOf("") }
    var allowLocked by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize()) {
        item { SectionTitle("Gestures & shortcuts") }
        items(shortcuts) { sc ->
            ListItem(
                headlineContent = { Text(sc.packageName.substringAfterLast('.')) },
                supportingContent = { Text("${sc.gesture}${if (sc.keys.isNotBlank()) " · ${sc.keys}" else ""}") },
                trailingContent = {
                    Switch(sc.enabled, onCheckedChange = { scope.launch { manager.setEnabled(sc.id, it) } })
                    IconButton(onClick = { scope.launch { manager.remove(sc.id) } }) { Icon(Icons.Default.Delete, null) }
                }
            )
        }
        item {
            Column(Modifier.padding(16.dp)) {
                Text("Create a shortcut for any app. Locked apps are excluded unless you explicitly allow it for that app.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.7f))
                Spacer(Modifier.height(8.dp))
                Button(onClick = { app = vm.visibleApps.value.firstOrNull() }) { Text("Choose app") }
                app?.let { Text("Selected: ${it.displayLabel}", fontSize = 12.sp) }
                var expanded by remember { mutableStateOf(false) }
                Box {
                    Button(onClick = { expanded = true }) { Text(gesture.label) }
                    DropdownMenu(expanded, { expanded = false }) {
                        GestureType.entries.forEach { g ->
                            DropdownMenuItem(text = { Text(g.label) }, onClick = { gesture = g; expanded = false })
                        }
                    }
                }
                OutlinedTextField(keys, { keys = it }, label = { Text("Keys (for key combination)") }, singleLine = true)
                SwitchRow("Allow locked apps in shortcuts", allowLocked) { allowLocked = it }
                Button(onClick = {
                    app?.let {
                        scope.launch { manager.add(it.packageName, gesture, keys, allowLocked) }
                    }
                }) { Text("Add shortcut") }
            }
        }
        item {
            Text("Enable the Lumina accessibility service in Permissions for hardware key combinations. " +
                    "Single/double/triple click, long press, swipes, two-finger tap and shake are handled on the home screen.",
                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.6f), modifier = Modifier.padding(16.dp))
        }
    }
}

@Composable
private fun UsageSettings(vm: LauncherViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tracker = remember { UsageTracker(context) }
    val enabled by vm.settings.usageTracking.collectAsState(false)
    var period by remember { mutableIntStateOf(7) }
    var sortBy by remember { mutableStateOf("Time") }
    var breakdown by remember { mutableStateOf<List<UsageBucket>>(emptyList()) }
    var launches by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var cats by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    var trend by remember { mutableStateOf<List<UsageBucket>>(emptyList()) }
    var totalMin by remember { mutableLongStateOf(0) }
    var totalLaunches by remember { mutableIntStateOf(0) }
    var focus by remember { mutableIntStateOf(0) }

    LaunchedEffect(enabled, period) {
        if (enabled) {
            tracker.syncFromSystem()
            breakdown = tracker.appBreakdown(period)
            launches = tracker.launchCounts(period)
            cats = tracker.categories(period)
            trend = tracker.weeklyTrend(period)
            totalMin = tracker.totalMinutes(period)
            totalLaunches = tracker.totalLaunches(period)
            focus = tracker.focusScore(period)
        }
    }

    val sortedApps = remember(breakdown, sortBy, launches) {
        when (sortBy) {
            "Launches" -> breakdown.sortedByDescending { launches[it.packageName] ?: 0 }
            "Name" -> breakdown.sortedBy { it.label.lowercase() }
            else -> breakdown.sortedByDescending { it.minutes }
        }
    }
    val periodLabel = when (period) { 1 -> "today"; 30 -> "last 30 days"; else -> "last 7 days" }

    LazyColumn(Modifier.fillMaxSize()) {
        item { SwitchRow("Track phone & app usage", enabled, "All statistics stay on your device") {
            scope.launch {
                vm.settings.setUsageTracking(it)
                if (it && !tracker.hasPermission()) tracker.requestPermission()
            }
        } }
        if (!enabled) {
            item { Text("Turn on tracking to see totals, daily trends, per-app time and launches, category breakdown and a focus score. Habit learning for the smart dock is separate (Settings → Dock).",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.7f), modifier = Modifier.padding(16.dp)) }
        } else {
            item {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1 to "Today", 7 to "7 days", 30 to "30 days").forEach { (days, label) ->
                        FilterChip(selected = period == days, onClick = { period = days }, label = { Text(label) })
                    }
                }
            }
            item {
                Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(Modifier.padding(18.dp)) {
                        Text("Total screen time $periodLabel", fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(0.75f))
                        Text("${totalMin / 60}h ${totalMin % 60}m", fontSize = 30.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text("$totalLaunches app launches · focus score $focus% (share of top 3 apps)",
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(0.8f))
                    }
                }
            }
            item { SectionTitle("Trend ($periodLabel)") }
            items(trend) { b ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(b.label, Modifier.width(52.dp), fontSize = 11.sp)
                    Box(Modifier.height(14.dp).weight(1f).clip(MaterialTheme.shapes.small)
                        .background(MaterialTheme.colorScheme.surfaceVariant)) {
                        val pct = if (trend.isEmpty()) 0 else (b.minutes * 100 / (trend.maxOfOrNull { it.minutes } ?: 1)).toInt()
                        Box(Modifier.fillMaxHeight().width((pct.coerceIn(0, 100) / 2).coerceAtLeast(2).dp)
                            .background(MaterialTheme.colorScheme.primary))
                    }
                    Spacer(Modifier.width(8.dp)); Text("${b.minutes}m", fontSize = 11.sp)
                }
            }
            item { SectionTitle("By category ($periodLabel)") }
            if (cats.isEmpty()) {
                item { Text("No category data yet for this period.", fontSize = 12.sp, modifier = Modifier.padding(16.dp)) }
            } else {
                val catTotal = cats.values.sum().coerceAtLeast(1)
                items(cats.entries.sortedByDescending { it.value }.toList()) { (cat, mins) ->
                    ListItem(
                        headlineContent = { Text(cat) },
                        supportingContent = { Text("${mins}m · ${String.format("%.0f%%", mins * 100.0 / catTotal)}") }
                    )
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("APPS ($periodLabel)", style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                    var expanded by remember { mutableStateOf(false) }
                    Box {
                        TextButton(onClick = { expanded = true }) { Text("Sort: $sortBy") }
                        DropdownMenu(expanded, { expanded = false }) {
                            listOf("Time", "Launches", "Name").forEach { opt ->
                                DropdownMenuItem(text = { Text(opt) }, onClick = { sortBy = opt; expanded = false })
                            }
                        }
                    }
                }
            }
            items(sortedApps) { b ->
                val pkg = b.packageName ?: ""
                ListItem(
                    headlineContent = { Text(b.label) },
                    supportingContent = {
                        Text("${b.minutes} min · ${String.format("%.0f%%", b.percent)} · ${launches[pkg] ?: 0} launches")
                    }
                )
            }
        }
    }
}

@Composable
private fun UpdateSettings(vm: LauncherViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val checker = remember { UpdateChecker(context) }
    val enabled by vm.updateEnabled.collectAsState(true)
    val repo by vm.settings.updateRepo.collectAsState("Fred-Systems/Lumina")
    var release by remember { mutableStateOf<com.lumina.launcher.updates.GithubRelease?>(null) }
    var status by remember { mutableStateOf("") }
    LazyColumn(Modifier.fillMaxSize()) {
        item { SwitchRow("Check for updates automatically", enabled) { scope.launch { vm.settings.setUpdateCheck(it) } } }
        item {
            Column(Modifier.padding(16.dp)) {
                Text("Current version: ${BuildConfig.VERSION_NAME}", fontSize = 13.sp)
                OutlinedTextField(repo, { scope.launch { /* repo is fixed for this build */ } },
                    label = { Text("GitHub repository") }, singleLine = true, modifier = Modifier.fillMaxWidth(), enabled = false)
                Button(onClick = {
                    scope.launch {
                        status = "Checking…"
                        val r = checker.check()
                        release = r.getOrNull()
                        status = r.exceptionOrNull()?.message?.let { "Error: $it" }
                            ?: if (release == null) "You're up to date" else "Update available: ${release!!.tag_name}"
                    }
                }) { Text("Check for updates") }
                Text(status, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
            }
        }
        item {
            release?.let { rel ->
                val asset = checker.apkAsset(rel)
                if (asset != null) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Release notes: ${rel.body?.take(300) ?: "—"}", fontSize = 12.sp)
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = {
                            if (!checker.installPermission(context)) {
                                checker.requestInstallPermission()
                                status = "Allow installing unknown apps, then tap download again"
                            } else {
                                val request = DownloadManager.Request(Uri.parse(asset.browser_download_url))
                                    .setTitle("Lumina ${rel.tag_name}")
                                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                    .setDestinationInExternalPublicDir(android.os.Environment.DIRECTORY_DOWNLOADS, asset.name)
                                runCatching {
                                    val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                                    dm.enqueue(request)
                                    status = "Downloading ${asset.name}…"
                                }.onFailure {
                                    status = "Download failed: ${it.message}"
                                    Toast.makeText(context, "Download failed — check storage and connection", Toast.LENGTH_LONG).show()
                                }
                            }
                        }) { Text("Download & install ${rel.tag_name}") }
                        Text("The APK is downloaded from the official GitHub release and installed only with your consent.",
                            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.6f))
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionSettings(vm: LauncherViewModel) {
    val context = LocalContext.current
    val tracker = remember { UsageTracker(context) }
    val perm = remember { mutableStateOf(tracker.hasPermission()) }
    LazyColumn(Modifier.fillMaxSize()) {
        item { SectionTitle("Optional permissions") }
        item { Text("Lumina asks only for what each feature needs. Every search source can be turned off in Search settings.",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.7f), modifier = Modifier.padding(16.dp)) }
        item {
            PermissionRow("Usage access", "App & phone usage tracking and stats", perm.value) {
                tracker.requestPermission(); perm.value = tracker.hasPermission()
            }
        }
        item {
            PermissionRow("Contacts", "Search contacts from the search screen", false) {
                context.startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            }
        }
        item {
            PermissionRow("Notifications", "Notification widget", false) {
                context.startActivity(android.content.Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS").apply {
                    addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            }
        }
        item {
            PermissionRow("Accessibility", "Hardware key-combination shortcuts", false) {
                context.startActivity(android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                    addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            }
        }
        item {
            PermissionRow("Install unknown apps", "Install GitHub updates", false) {
                context.startActivity(android.content.Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            }
        }
    }
}

@Composable
private fun PermissionRow(title: String, subtitle: String, granted: Boolean, onClick: () -> Unit) {
    ListItem(headlineContent = { Text(title) }, supportingContent = { Text(subtitle, fontSize = 11.sp) },
        trailingContent = {
            TextButton(onClick = onClick) { Text(if (granted) "Granted" else "Open") }
        })
}

@Composable
private fun AboutSettings(vm: LauncherViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.AutoAwesome, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
                Text("Lumina Launcher", style = MaterialTheme.typography.headlineSmall)
                Text("Version ${BuildConfig.VERSION_NAME}", fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(0.6f))
                Text("The launcher that does it all.", fontSize = 13.sp)
            }
        }
        item { Button(onClick = {
            scope.launch {
                val f = java.io.File(context.filesDir, "lumina_settings_export.json")
                f.writeText(Settings(context).exportAll())
                Toast.makeText(context, "Saved to ${f.absolutePath}", Toast.LENGTH_LONG).show()
            }
        }, Modifier.padding(16.dp).fillMaxWidth()) { Text("Export settings") } }
        item {
            ListItem(headlineContent = { Text("Replay welcome tour") },
                modifier = Modifier.clickable { scope.launch { vm.settings.setWelcomeDone(false) } })
        }
        item {
            Text("Made for every screen — from large tablets to small phones. " +
                    "All data stays on your device except AI requests to your chosen provider and free weather/image services.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.7f), modifier = Modifier.padding(16.dp))
        }
    }
}
