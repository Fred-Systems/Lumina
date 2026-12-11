package com.lumina.launcher

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import com.lumina.launcher.ai.AIChatScreen
import com.lumina.launcher.ui.home.AppDrawer
import com.lumina.launcher.ui.home.HomeScreen
import com.lumina.launcher.ui.home.LauncherViewModel
import com.lumina.launcher.ui.search.SearchScreen
import com.lumina.launcher.ui.settings.HiddenAppsScreen
import com.lumina.launcher.ui.settings.SafeHomeScreen
import com.lumina.launcher.ui.settings.SettingsScreen
import com.lumina.launcher.ui.settings.WelcomeTour
import com.lumina.launcher.ui.theme.LuminaTheme
import com.lumina.launcher.updates.UpdateChecker
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {

    private val vm: LauncherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val theme by vm.themeMode.collectAsState()
            val safeActive by vm.safeModeActive.collectAsState()
            val safePwSet by vm.safePasswordSet.collectAsState()
            LuminaTheme(mode = theme) {
                if (safeActive && safePwSet) SafeHomeScreen(vm) else LauncherRoot(vm)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.refreshOnResume()
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun LauncherRoot(vm: LauncherViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val welcome by vm.welcomeDone.collectAsState()
    val pager = rememberPagerState(pageCount = { 2 })
    var showSearch by remember { mutableStateOf(false) }
    var showAi by remember { mutableStateOf(false) }
    var aiPrompt by remember { mutableStateOf("") }
    var showHidden by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showTour by remember { mutableStateOf(false) }
    var showNotifications by remember { mutableStateOf(false) }

    val swipeAction by vm.swipeUpAction.collectAsState()
    val lockedAccess by vm.lockedAccess.collectAsState()
    val permAsked by vm.permissionsAsked.collectAsState()

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }
    LaunchedEffect(permAsked) {
        if (!permAsked) {
            val perms = mutableListOf<String>()
            if (android.os.Build.VERSION.SDK_INT >= 33) perms += android.Manifest.permission.POST_NOTIFICATIONS
            perms += android.Manifest.permission.READ_CONTACTS
            perms += android.Manifest.permission.READ_SMS
            perms += android.Manifest.permission.ACCESS_COARSE_LOCATION
            if (android.os.Build.VERSION.SDK_INT >= 33) perms += android.Manifest.permission.READ_MEDIA_IMAGES
            else perms += android.Manifest.permission.READ_EXTERNAL_STORAGE
            permissionLauncher.launch(perms.toTypedArray())
            scope.launch { vm.settings.setPermissionsAsked(true) }
        }
    }

    BackHandler(enabled = true) {
        when {
            showAi -> showAi = false
            showSearch -> showSearch = false
            showHidden -> showHidden = false
            showSettings -> showSettings = false
            showTour -> {
                scope.launch { vm.settings.setWelcomeDone(true) }
                showTour = false
            }
            pager.currentPage == 1 -> scope.launch { pager.animateScrollToPage(0) }
            else -> Unit // on the home screen: stay (never exit the launcher with Back)
        }
    }

    LaunchedEffect(welcome) { if (!welcome) showTour = true }
    LaunchedEffect(showSearch) { if (showSearch) pager.animateScrollToPage(0) }

    Box(Modifier.fillMaxSize().background(Color.Transparent)) {
        HorizontalPager(state = pager, userScrollEnabled = true) { page ->
            if (page == 0) {
                HomeScreen(
                    vm = vm,
                    onOpenSearch = { showSearch = true },
                    onOpenAi = { aiPrompt = ""; showAi = true },
                    onOpenHidden = { showHidden = true },
                    onOpenDrawer = { scope.launch { pager.animateScrollToPage(1) } }
                )
            } else {
                AppDrawer(vm = vm, onOpenSearch = { showSearch = true })
            }
        }

        TopBar(
            page = pager.currentPage,
            showLock = lockedAccess == "TOP_BAR",
            lockAccess = lockedAccess,
            onPage = { scope.launch { pager.animateScrollToPage(it) } },
            onSearch = { showSearch = true },
            onAi = { aiPrompt = ""; showAi = true },
            onHidden = { showHidden = true },
            onSettings = { showSettings = true }
        )

        AnimatedVisibility(showSearch, enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                SearchScreen(
                    vm = vm,
                    onClose = { showSearch = false },
                    onOpenAi = { prompt -> aiPrompt = prompt; showAi = true }
                )
            }
        }

        if (showHidden) HiddenAppsScreen(vm, onClose = { showHidden = false })
        if (showSettings) SettingsScreen(vm, onClose = { showSettings = false })
        if (showAi) AIChatScreen(initialPrompt = aiPrompt, onClose = { showAi = false })
        if (showTour) WelcomeTour(vm, onDone = { showTour = false })
    }
}

@Composable
private fun TopBar(
    page: Int,
    showLock: Boolean = true,
    lockAccess: String = "TOP_BAR",
    onPage: (Int) -> Unit,
    onSearch: () -> Unit,
    onAi: () -> Unit,
    onHidden: () -> Unit,
    onSettings: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("LUMINA", fontWeight = FontWeight.Light, fontSize = 11.sp, letterSpacing = 4.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
            modifier = Modifier.pointerInput(lockAccess) {
                detectTapGestures(onLongPress = { if (lockAccess == "LONG_PRESS_TITLE") onHidden() })
            })
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onAi, Modifier.size(34.dp)) {
            Icon(Icons.Default.AutoAwesome, "AI", tint = MaterialTheme.colorScheme.primary)
        }
        IconButton(onClick = onSearch, Modifier.size(34.dp)) { Icon(Icons.Default.Search, "Search") }
        if (showLock) IconButton(onClick = onHidden, Modifier.size(34.dp)) { Icon(Icons.Default.Lock, "Locked apps") }
        IconButton(onClick = onSettings, Modifier.size(34.dp)) { Icon(Icons.Default.Settings, "Settings") }
        IconButton(onClick = { onPage(if (page == 0) 1 else 0) }, Modifier.size(34.dp)) {
            Icon(if (page == 0) Icons.Default.Apps else Icons.Default.Home, "Switch page")
        }
    }
}
