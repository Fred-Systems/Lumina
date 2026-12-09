package com.lumina.launcher.ui.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
            "The launcher built to do everything. Beautiful by default, powerful when you want it — and it fits even a 2.8-inch phone like the Duoqin F21 Pro.",
            Color(0xFF6C5CE7)),
        TourPage(Icons.Default.Home, "Make it yours",
            "Swipe up for search with recents, suggestions, contacts, messages and files. Long-press any app to rename it, restyle its icon, pick a category, or add it to the home area and dock.",
            Color(0xFF00B8A9)),
        TourPage(Icons.Default.Lock, "Locked apps",
            "Long-press an app and choose Hide. It vanishes from the drawer, search, suggestions, shortcuts and widget pickers. Set a password (or skip it) and unlock it all from the locked area.",
            Color(0xFFFFB300)),
        TourPage(Icons.Default.Tune, "Lumina Settings",
            "Your phone's Settings app will not hide apps. Hide that app and use Lumina Settings instead: every phone setting plus wallpapers, themes, icon shapes, widgets, gestures, AI, usage stats and updates.",
            Color(0xFFE17055)),
        TourPage(Icons.Default.Widgets, "Widgets & AI",
            "Add weather, analog and digital clocks, Jewish zmanim, notifications, status bar, battery, notes, to-do and many more. Add an AI key from Gemini, ChatGPT, NVIDIA, Claude and others to ask AI or control your phone by voice or text.",
            Color(0xFF0984E3)),
        TourPage(Icons.Default.CheckCircle, "You're ready",
            "Lumina starts as your home screen. Open Lumina Settings any time from the app drawer or by long-pressing an app. Check for updates there to install new releases straight to your device.",
            Color(0xFF00B894))
    )

    val pager = rememberPagerState(pageCount = { pages.size })
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Spacer(Modifier.height(48.dp))
        HorizontalPager(state = pager) { index ->
            val page = pages[index]
            Column(
                Modifier.fillMaxSize().padding(32.dp),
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
        }
        Spacer(Modifier.weight(1f))
        Row(Modifier.align(Alignment.CenterHorizontally).padding(bottom = 24.dp)) {
            repeat(pages.size) { i ->
                Box(
                    Modifier.clip(CircleShape)
                        .size(if (pager.currentPage == i) 10.dp else 6.dp)
                        .background(if (pager.currentPage == i) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface.copy(0.3f))
                )
                Spacer(Modifier.width(6.dp))
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 24.dp)) {
            TextButton(onClick = {
                scope.launch { vm.settings.setWelcomeDone(true) }; onDone()
            }) { Text("Skip") }
            Spacer(Modifier.weight(1f))
            Button(onClick = {
                if (pager.currentPage < pages.size - 1) scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                else { scope.launch { vm.settings.setWelcomeDone(true) }; onDone() }
            }) {
                Text(if (pager.currentPage == pages.size - 1) "Start using Lumina" else "Next")
            }
        }
    }
}
