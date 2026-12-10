package com.lumina.launcher.ui.settings

import android.app.role.RoleManager
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.lumina.launcher.model.DrawerLayout
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumina.launcher.ui.home.LauncherViewModel
import kotlinx.coroutines.launch

data class TourPage(
    val icon: ImageVector,
    val title: String,
    val body: String,
    val accent: Color
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WelcomeTour(vm: LauncherViewModel, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    val pages = listOf(
        TourPage(Icons.Default.AutoAwesome, "Welcome to Lumina",
            "The launcher built to do everything. Beautiful by default, powerful when you want it — and designed to feel great on any screen size.",
            Color(0xFF6C5CE7)),
        TourPage(Icons.Default.Home, "Make it yours",
            "Swipe up for search with recents, suggestions, contacts, messages and files. Long-press any app to rename it, restyle its icon, pick a category, open it in split screen, or add it to the home area and dock.",
            Color(0xFF00B8A9)),
        TourPage(Icons.Default.Lock, "Locked apps & Safe Mode",
            "Long-press an app and choose Hide to keep it out of the drawer, search, suggestions, shortcuts and widget pickers, protected by a password you set (or skip). Safe Mode is a separate locked-down area with only the apps you choose.",
            Color(0xFFFFB300)),
        TourPage(Icons.Default.Tune, "Lumina Settings",
            "Your phone's Settings app will not hide apps. Hide that app and use Lumina Settings instead: every phone setting plus wallpapers, themes, icon shapes, widgets, gestures, AI, usage stats and updates.",
            Color(0xFFE17055)),
        TourPage(Icons.Default.Widgets, "Widgets & AI",
            "Add weather, analog and digital clocks, Jewish zmanim, notifications, status bar, battery, notes, to-do and many more. Add an AI key from Gemini, ChatGPT, NVIDIA, Claude and others to ask AI or control your phone by voice or text.",
            Color(0xFF0984E3))
    )

    val totalPages = pages.size + 1 // last page is the Get Started setup page
    val pager = rememberPagerState(pageCount = { totalPages })
    val isLast = pager.currentPage == totalPages - 1

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Spacer(Modifier.height(48.dp))
        HorizontalPager(state = pager) { index ->
            if (index < pages.size) {
                val page = pages[index]
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(Modifier.size(120.dp).clip(CircleShape).background(page.accent.copy(0.15f)),
                        contentAlignment = Alignment.Center) {
                        Icon(page.icon, null, Modifier.size(64.dp), tint = page.accent)
                    }
                    Spacer(Modifier.height(28.dp))
                    Text(page.title, style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(16.dp))
                    Text(page.body, fontSize = 15.sp, lineHeight = 24.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(0.75f), textAlign = TextAlign.Center)
                }
            } else {
                SetupPage(vm, onDone)
            }
        }
        Spacer(Modifier.weight(1f))
        Row(Modifier.align(Alignment.CenterHorizontally).padding(bottom = 24.dp)) {
            repeat(totalPages) { i ->
                Box(
                    Modifier.clip(CircleShape)
                        .size(if (pager.currentPage == i) 10.dp else 6.dp)
                        .background(if (pager.currentPage == i) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface.copy(0.3f))
                )
                Spacer(Modifier.width(6.dp))
            }
        }
        if (!isLast) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 24.dp)) {
                TextButton(onClick = {
                    scope.launch { vm.settings.setWelcomeDone(true) }; onDone()
                }) { Text("Skip") }
                Spacer(Modifier.weight(1f))
                Button(onClick = {
                    scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                }) { Text("Next") }
            }
        } else {
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SetupPage(vm: LauncherViewModel, onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val habits by vm.habitLearning.collectAsState()
    val smartDock by vm.smartDockEnabled.collectAsState()

    val roleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { }
    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    fun makeDefaultLauncher() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = context.getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME)) {
                if (!rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                    roleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_HOME))
                }
                return
            }
        }
        context.startActivity(Intent(android.provider.Settings.ACTION_HOME_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(Modifier.size(96.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(0.15f)),
            contentAlignment = Alignment.Center) {
            Icon(Icons.Default.RocketLaunch, null, Modifier.size(52.dp), tint = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(20.dp))
        Text("Get started", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text("Finish setting Lumina up now — you can change all of this later in Lumina Settings.",
            fontSize = 13.sp, textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onBackground.copy(0.7f))
        Spacer(Modifier.height(24.dp))

        Button(onClick = { makeDefaultLauncher() }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Home, null); Spacer(Modifier.width(8.dp))
            Text("Make Lumina my default home app")
        }
        Spacer(Modifier.height(12.dp))

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Learn my habits", fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                        Text("Lumina learns which apps you open at different times of day. On by default, fully on-device.",
                            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.65f))
                    }
                    Switch(habits, { scope.launch { vm.settings.setHabitLearning(it) } })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Smart dock", fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                        Text("The first dock page always shows the apps you use most right now.",
                            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.65f))
                    }
                    Switch(smartDock, { scope.launch { vm.settings.setSmartDock(it) } })
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        val drawerChoice by vm.drawerLayout.collectAsState()
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("App drawer style", fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                Text("How swipe-up should look. Change anytime in Settings → App drawer.",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.65f))
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        DrawerLayout.CATEGORIES to "🗂️ Categories",
                        DrawerLayout.ALL_APPS to "▦ All apps",
                        DrawerLayout.LIST to "☰ List"
                    ).forEach { (value, label) ->
                        FilterChip(
                            selected = drawerChoice == value,
                            onClick = { scope.launch { vm.settings.setDrawerLayout(value) } },
                            label = { Text(label, fontSize = 12.sp) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Swipe up opens: ${if (vm.swipeUpAction.value == "SEARCH") "Search" else "App drawer"} — change in Settings → Search.",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.6f))
            }
        }
        Spacer(Modifier.height(12.dp))

        Row(Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = {
                context.startActivity(Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            }, Modifier.weight(1f)) { Text("Notifications", fontSize = 12.sp) }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = {
                context.startActivity(Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            }, Modifier.weight(1f)) { Text("Usage stats", fontSize = 12.sp) }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(onClick = {
            locationLauncher.launch(android.Manifest.permission.ACCESS_COARSE_LOCATION)
        }, modifier = Modifier.fillMaxWidth()) {
            Text("📍 Use my location (zmanim & weather)")
        }
        Spacer(Modifier.height(24.dp))

        Button(onClick = {
            scope.launch { vm.settings.setWelcomeDone(true) }
            onDone()
        }, modifier = Modifier.fillMaxWidth().height(54.dp)) {
            Text("Start using Lumina", fontSize = 16.sp)
        }
        TextButton(onClick = {
            scope.launch { vm.settings.setWelcomeDone(true) }
            onDone()
        }) { Text("Skip setup") }
    }
}
