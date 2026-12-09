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
            onPage = { scope.launch { pager.animateScrollToPage(it) } },
            onSearch = { showSearch = true },
            onAi = { aiPrompt = ""; showAi = true },
            onHidden = { showHidden = true },
            onSettings = { showSettings = true }
        )

        if (pager.currentPage == 0) {
            Text(
                "Swipe up for ${if (swipeAction == "SEARCH") "search" else "app drawer"}  ·  Swipe left for apps",
                fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.45f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 4.dp)
                    .pointerInput(Unit) {
                        detectVerticalDragGestures { _, dragAmount ->
                            if (dragAmount < -8) {
                                if (swipeAction == "SEARCH") showSearch = true
                                else scope.launch { pager.animateScrollToPage(1) }
                            }
                        }
                    }
            )
        }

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
        Text("Lumina", fontWeight = FontWeight.Bold, fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onAi, Modifier.size(34.dp)) {
            Icon(Icons.Default.AutoAwesome, "AI", tint = MaterialTheme.colorScheme.primary)
        }
        IconButton(onClick = onSearch, Modifier.size(34.dp)) { Icon(Icons.Default.Search, "Search") }
        IconButton(onClick = onHidden, Modifier.size(34.dp)) { Icon(Icons.Default.Lock, "Locked apps") }
        IconButton(onClick = onSettings, Modifier.size(34.dp)) { Icon(Icons.Default.Settings, "Settings") }
        IconButton(onClick = { onPage(if (page == 0) 1 else 0) }, Modifier.size(34.dp)) {
            Icon(if (page == 0) Icons.Default.Apps else Icons.Default.Home, "Switch page")
        }
    }
}
