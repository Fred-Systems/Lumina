package com.lumina.launcher.ui.home

import android.graphics.drawable.Drawable
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.lumina.launcher.R
import com.lumina.launcher.data.LuminaDatabase
import com.lumina.launcher.data.Settings
import com.lumina.launcher.icons.iconClipShape
import com.lumina.launcher.model.*
import com.lumina.launcher.ui.widgets.WidgetHost
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

@Composable
fun AndroidIcon(drawable: Drawable?, modifier: Modifier = Modifier) {
    if (drawable == null) {
        Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant))
        return
    }
    Canvas(modifier = modifier) {
        val w = size.width.toInt().coerceAtLeast(1)
        val h = size.height.toInt().coerceAtLeast(1)
        drawable.setBounds(0, 0, w, h)
        drawIntoCanvas { canvas -> drawable.draw(canvas.nativeCanvas) }
    }
}

@Composable
fun AppIcon(
    app: AppInfo,
    shape: IconShape,
    size: Int = 100,
    showLabel: Boolean = true,
    labelSize: Int = 12,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val iconStyle by remember { Settings(context) }.iconStyle.collectAsState("GLASS")
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable { onClick() }
            .pointerInput(Unit) { detectTapGestures(onLongPress = { onLongClick() }) }
            .padding(vertical = 4.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier.size((size * 0.62f).dp).clip(iconClipShape(shape)),
            contentAlignment = Alignment.Center
        ) {
            if (!app.customIconUri.isNullOrBlank()) {
                AsyncImage(
                    model = app.customIconUri, contentDescription = app.displayLabel,
                    modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop
                )
            } else {
                AndroidIcon(app.icon, Modifier.fillMaxSize())
                if (iconStyle == "GLASS") {
                    Box(Modifier.fillMaxSize().background(
                        Brush.linearGradient(listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.20f),
                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.12f)))))
                }
            }
        }
        if (showLabel) {
            Spacer(Modifier.height(4.dp))
            val labelFont = if (app.displayLabel.length > 16) labelSize * 0.82f else labelSize.toFloat()
            Text(
                app.displayLabel, fontSize = labelFont.sp, lineHeight = (labelFont * 1.15f).sp, maxLines = 2,
                textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth().height(30.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppLongPressSheet(
    app: AppInfo?,
    onDismiss: () -> Unit,
    vm: LauncherViewModel
) {
    if (app == null) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showRename by remember { mutableStateOf(false) }
    var renameText by remember { mutableStateOf(app.displayLabel) }
    var showCategory by remember { mutableStateOf(false) }
    var categoryText by remember { mutableStateOf(app.category) }
    var showIconPicker by remember { mutableStateOf(false) }
    var showSplitPicker by remember { mutableStateOf(false) }
    var iconPrompt by remember { mutableStateOf("") }
    var generatedIconUrl by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(16.dp).fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AndroidIcon(app.icon, Modifier.size(44.dp))
                Spacer(Modifier.width(12.dp))
                Text(app.displayLabel, style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(12.dp))
            val action = @Composable { text: String, icon: @Composable () -> Unit, click: () -> Unit ->
                ListItem(
                    headlineContent = { Text(text) },
                    leadingContent = icon,
                    modifier = Modifier.clickable { click(); onDismiss() }
                )
            }
            action("Launcher settings", { Icon(Icons.Default.Home, null) }) { vm.openSettings() }
            action("Phone settings (Lumina)", { Icon(Icons.Default.Settings, null) }) { vm.openSettings() }
            action("Hidden apps", { Icon(Icons.Default.Lock, null) }) { vm.openSettings() }
            action("Rename app", { Icon(Icons.Default.Edit, null) }) { showRename = true }
            action("Change icon", { Icon(Icons.Default.PhotoCamera, null) }) { showIconPicker = true }
            action("Rename / pick category", { Icon(Icons.Default.Category, null) }) { showCategory = true }
            action("Add to home", { Icon(Icons.Default.Add, null) }) { vm.addToHome(app, vm.layout.homePage) }
            action("Add to dock", { Icon(Icons.Default.Home, null) }) { vm.addToDock(app, vm.layout.dockPage) }
            action("Toggle favorite", { Icon(Icons.Default.Star, null) }) { vm.toggleFavorite(app) }
            action("Open in split screen with…", { Icon(Icons.Default.ViewColumn, null) }) { showSplitPicker = true }
            action("Create shortcut / gesture", { Icon(Icons.Default.Link, null) }) { vm.openSettings() }
            action("Allow in locked shortcuts", { Icon(Icons.Default.Key, null) }) { vm.allowLockedShortcut(app, true) }
            action("Hide app", { Icon(Icons.Default.VisibilityOff, null) }) { vm.hide(app) }
        }
    }

    if (showRename) {
        AlertDialog(
            onDismissRequest = { showRename = false },
            title = { Text("Rename ${app.displayLabel}") },
            text = { OutlinedTextField(renameText, { renameText = it }, singleLine = true) },
            confirmButton = { TextButton(onClick = { vm.rename(app, renameText); showRename = false }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { showRename = false }) { Text("Cancel") } }
        )
    }

    if (showCategory) {
        val categories = vm.visibleApps.value.map { it.category }.distinct().sorted() + "Custom…"
        AlertDialog(
            onDismissRequest = { showCategory = false },
            title = { Text("Category") },
            text = {
                Column {
                    categories.forEach { cat ->
                        TextButton(onClick = {
                            val name = if (cat == "Custom…") categoryText else cat
                            vm.setCategory(app, name); showCategory = false
                        }) { Text(cat) }
                    }
                    OutlinedTextField(categoryText, { categoryText = it }, label = { Text("Custom category name") }, singleLine = true)
                }
            },
            confirmButton = { TextButton(onClick = { vm.setCategory(app, categoryText); showCategory = false }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { showCategory = false }) { Text("Cancel") } }
        )
    }

    if (showSplitPicker) {
        AlertDialog(
            onDismissRequest = { showSplitPicker = false },
            title = { Text("Split screen with…") },
            text = {
                androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    items(vm.visibleApps.value.filter { it.packageName != app.packageName }) { other ->
                        ListItem(
                            headlineContent = { Text(other.displayLabel) },
                            leadingContent = { AndroidIcon(other.icon, Modifier.size(36.dp)) },
                            modifier = Modifier.clickable {
                                vm.launchSplit(app, other)
                                showSplitPicker = false
                            }
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSplitPicker = false }) { Text("Cancel") } }
        )
    }

    if (showIconPicker) {
        AlertDialog(
            onDismissRequest = { showIconPicker = false },
            title = { Text("Change icon") },
            text = {
                Column {
                    Text("Describe an icon and Lumina generates it with a free, no-signup image service. Preview it first — then use it, save it to Lumina's gallery, or save it to your device gallery.", fontSize = 12.sp)
                    OutlinedTextField(iconPrompt, { iconPrompt = it }, label = { Text("e.g. golden fox on purple") }, singleLine = true)
                    generatedIconUrl?.let { url ->
                        Spacer(Modifier.height(10.dp))
                        AsyncImage(model = url, contentDescription = "Generated icon preview",
                            modifier = Modifier.fillMaxWidth().height(170.dp).clip(MaterialTheme.shapes.medium),
                            contentScale = ContentScale.Crop)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton(onClick = {
                                vm.setIcon(app, url); showIconPicker = false
                            }) { Text("Use as icon") }
                            TextButton(onClick = {
                                scope.launch {
                                    com.lumina.launcher.util.ImageSaver.download(url)?.let { bmp ->
                                        com.lumina.launcher.util.ImageSaver.saveToLumina(context, bmp, "icons", "icon_${app.packageName}")
                                    }
                                }
                            }) { Text("Save to Lumina") }
                            TextButton(onClick = {
                                scope.launch {
                                    com.lumina.launcher.util.ImageSaver.download(url)?.let { bmp ->
                                        com.lumina.launcher.util.ImageSaver.saveToDeviceGallery(context, bmp, "lumina_icon_${app.label}")
                                    }
                                }
                            }) { Text("Save to gallery") }
                        }
                    }
                    val launcher = androidx.activity.compose.rememberLauncherForActivityResult(
                        androidx.activity.result.contract.ActivityResultContracts.GetContent()
                    ) { uri -> if (uri != null) { vm.setIcon(app, uri.toString()); showIconPicker = false } }
                    TextButton(onClick = { launcher.launch("image/*") }) { Text("Pick from gallery") }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (iconPrompt.isNotBlank()) {
                        generatedIconUrl = com.lumina.launcher.icons.ImageGenerator.url(iconPrompt)
                    }
                }) { Text(if (generatedIconUrl == null) "Generate & preview" else "Regenerate") }
            },
            dismissButton = { TextButton(onClick = { showIconPicker = false }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    vm: LauncherViewModel,
    onOpenSearch: () -> Unit,
    onOpenAi: () -> Unit,
    onOpenHidden: () -> Unit,
    onOpenDrawer: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings = remember { Settings(context) }
    val byPackage by vm.visibleApps.collectAsState()
    val homeCols by vm.homeColumns.collectAsState()
    val homeRows by vm.homeRows.collectAsState()
    val shape by vm.homeShape.collectAsState()
    val labels by vm.showLabels.collectAsState()
    val labelSize by settings.labelSize.collectAsState(12)
    val iconSize by settings.iconSize.collectAsState(100)
    val loop by settings.homeLoop.collectAsState(true)
    val dockLoop by settings.dockLoop.collectAsState(true)
    val dockCols by vm.dockColumns.collectAsState()
    val dockShape by vm.dockShape.collectAsState()
    val layoutVersion by vm.layoutVersion.collectAsState()
    val dockPages = remember(layoutVersion) { vm.layout.dockPages }
    val smartDockOn by vm.smartDockEnabled.collectAsState()
    val smartDockApps by vm.smartDockApps.collectAsState()
    val displayDockPages = if (smartDockOn && smartDockApps.isNotEmpty())
        listOf(smartDockApps) + dockPages else dockPages
    val homePages = remember(layoutVersion) { vm.layout.homePages }
    val widgets by LuminaDatabase.get(context).widgets().flow().collectAsState(emptyList())
    var selected by remember { mutableStateOf<AppInfo?>(null) }
    val homeWpUri by settings.wallpaperHomeUri.collectAsState("")
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val effHomeCols = minOf(homeCols, if (screenWidthDp < 340) 3 else if (screenWidthDp < 400) 4 else 8).coerceAtLeast(2)
    val effIconSize = if (screenWidthDp < 340) (iconSize * 0.85f).toInt() else iconSize

    val actualHomePages = homePages.ifEmpty { listOf(emptyList()) }
    val pageCount = if (loop && actualHomePages.size > 1) Int.MAX_VALUE / 2 else actualHomePages.size
    val startPage = if (loop && actualHomePages.size > 1) (Int.MAX_VALUE / 4 / actualHomePages.size) * actualHomePages.size else vm.layout.homePage
    val pager = rememberPagerState(initialPage = startPage, pageCount = { pageCount })

    val dockCount = displayDockPages.ifEmpty { listOf(emptyList()) }.size
    val dockPageCount = if (dockLoop && dockCount > 1) Int.MAX_VALUE / 2 else dockCount
    val dockStart = if (dockLoop && dockCount > 1) (Int.MAX_VALUE / 4 / dockCount) * dockCount else vm.layout.dockPage
    val dockPager = rememberPagerState(initialPage = dockStart, pageCount = { dockPageCount })

    LaunchedEffect(pager.currentPage) {
        val p = if (pageCount == Int.MAX_VALUE / 2) pager.currentPage % actualHomePages.size else pager.currentPage
        vm.setHomePage(p.coerceIn(0, actualHomePages.size - 1))
    }
    LaunchedEffect(dockPager.currentPage) {
        val p = if (dockPageCount == Int.MAX_VALUE / 2) dockPager.currentPage % dockCount else dockPager.currentPage
        vm.setDockPage(p.coerceIn(0, (dockCount - 1).coerceAtLeast(0)))
    }

    val swipeAction by vm.swipeUpAction.collectAsState()
    val lockedAccess by vm.lockedAccess.collectAsState()
    val curSwipeAction by rememberUpdatedState(swipeAction)
    val curLockedAccess by rememberUpdatedState(lockedAccess)
    val curSearch by rememberUpdatedState(onOpenSearch)
    val curDrawer by rememberUpdatedState(onOpenDrawer)
    val curHidden by rememberUpdatedState(onOpenHidden)

    Box(
        Modifier.fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    var totalDy = 0f
                    var tracking = false
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull() ?: continue
                        if (change.pressed) {
                            if (!tracking) { tracking = true; totalDy = 0f }
                        } else if (tracking) {
                            totalDy += change.position.y - change.previousPosition.y
                            if (totalDy < -170f) {
                                if (curSwipeAction == "SEARCH") curSearch() else curDrawer()
                            }
                            tracking = false
                        }
                    }
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { if (curLockedAccess == "DOUBLE_TAP") curHidden() })
            }
    ) {
        if (homeWpUri.startsWith("http") || homeWpUri.startsWith("content://")) {
            AsyncImage(model = homeWpUri, contentDescription = null,
                modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        Box(Modifier.fillMaxSize().background(
            Brush.verticalGradient(
                listOf(Color.Transparent, MaterialTheme.colorScheme.background.copy(alpha = 0.25f), MaterialTheme.colorScheme.background.copy(alpha = 0.55f))
            )))
        HorizontalPager(state = pager) { page ->
            val real = if (pageCount == Int.MAX_VALUE / 2) page % actualHomePages.size else page
            Column(Modifier.fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 8.dp, end = 8.dp, top = 66.dp, bottom = 150.dp)) {
                val pageWidgets = widgets.filter { it.page == real }
                if (pageWidgets.size == 1) {
                    val w = pageWidgets.first()
                    Box(Modifier.fillMaxWidth().padding(bottom = 6.dp), contentAlignment = Alignment.Center) {
                        WidgetHost(
                            type = runCatching { WidgetType.valueOf(w.type) }.getOrDefault(WidgetType.DIGITAL_CLOCK),
                            modifier = Modifier.width(300.dp),
                            settings = settings, onOpenSearch = onOpenSearch, onOpenAi = onOpenAi,
                            onClockClick = { vm.lockedAccess.value.let { if (it == "CLOCK_TAP") onOpenHidden() } }
                        )
                    }
                } else if (pageWidgets.isNotEmpty()) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(bottom = 10.dp)
                    ) {
                        pageWidgets.forEach { w ->
                            WidgetHost(
                                type = runCatching { WidgetType.valueOf(w.type) }.getOrDefault(WidgetType.DIGITAL_CLOCK),
                                modifier = Modifier.width(230.dp).heightIn(max = 172.dp).padding(end = 8.dp),
                                settings = settings, onOpenSearch = onOpenSearch, onOpenAi = onOpenAi,
                                onClockClick = { vm.lockedAccess.value.let { if (it == "CLOCK_TAP") onOpenHidden() } }
                            )
                        }
                    }
                }
                val pkgs = actualHomePages.getOrElse(real) { emptyList() }
                val apps = pkgs.mapNotNull { p -> byPackage.firstOrNull { it.packageName == p } }
                val columns = effHomeCols.coerceAtLeast(1)
                val rows = homeRows.coerceAtLeast(1)
                Column(Modifier.fillMaxWidth()) {
                    repeat(rows) { r ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            repeat(columns) { c ->
                                val index = r * columns + c
                                if (index < apps.size) {
                                    val app = apps[index]
                                    AppIcon(
                                        app = app, shape = shape, size = effIconSize,
                                        showLabel = labels, labelSize = labelSize,
                                        onClick = { vm.launch(app) },
                                        onLongClick = { selected = app },
                                        modifier = Modifier.weight(1f)
                                    )
                                } else Spacer(Modifier.weight(1f).height(64.dp))
                            }
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
            }
        }

        Row(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            repeat(actualHomePages.size) { i ->
                val current = if (pageCount == Int.MAX_VALUE / 2) pager.currentPage % actualHomePages.size else pager.currentPage
                Box(
                    Modifier.size(if (i == current) 8.dp else 5.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(if (i == current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(0.4f))
                )
                Spacer(Modifier.width(4.dp))
            }
        }

        Dock(
            vm = vm,
            pagerState = dockPager,
            pages = displayDockPages,
            apps = byPackage,
            columns = dockCols,
            shape = dockShape,
            labels = labels,
            onLongPress = { selected = it },
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 30.dp)
        )

        AppLongPressSheet(selected, { selected = null }, vm)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Dock(
    vm: LauncherViewModel,
    pagerState: androidx.compose.foundation.pager.PagerState,
    pages: List<List<String>>,
    apps: List<AppInfo>,
    columns: Int,
    shape: IconShape,
    labels: Boolean,
    onLongPress: (AppInfo) -> Unit,
    modifier: Modifier = Modifier
) {
    val list = pages.ifEmpty { listOf(emptyList()) }
    Box(
        modifier
            .clip(MaterialTheme.shapes.extraLarge)
            .background(MaterialTheme.colorScheme.surface.copy(0.32f))
            .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(0.12f), MaterialTheme.shapes.extraLarge)
    ) {
        HorizontalPager(state = pagerState, modifier = Modifier.widthIn(max = 460.dp)) { page ->
            val real = if (pagerState.pageCount == Int.MAX_VALUE / 2) page % list.size else page
            val pkgs = list.getOrElse(real) { emptyList() }
            val items = pkgs.mapNotNull { p -> apps.firstOrNull { it.packageName == p } }
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                repeat(columns.coerceAtLeast(1)) { i ->
                    if (i < items.size) {
                        val app = items[i]
                        AppIcon(
                            app, shape, 84, labels, 10,
                            { vm.launch(app) }, { onLongPress(app) },
                            Modifier.weight(1f)
                        )
                    } else Spacer(Modifier.weight(1f).height(52.dp))
                }
            }
        }
    }
}
