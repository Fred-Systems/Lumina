package com.lumina.launcher.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumina.launcher.hidden.SafeModeManager
import com.lumina.launcher.model.AppInfo
import com.lumina.launcher.ui.home.AndroidIcon
import com.lumina.launcher.ui.home.AppIcon
import com.lumina.launcher.ui.home.LauncherViewModel
import kotlinx.coroutines.launch

/**
 * Safe Mode home: only the apps the owner allowed are visible.
 * Adding/removing apps and exiting require the Safe Mode password.
 * Locked (hidden) apps stay hidden here too.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SafeHomeScreen(vm: LauncherViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val manager = remember { SafeModeManager(context) }
    val apps by vm.visibleApps.collectAsState()
    val shape by vm.homeShape.collectAsState()
    val labels by vm.showLabels.collectAsState()
    var safePkgs by remember { mutableStateOf(manager.safeApps()) }
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var showPassword by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }
    var selectedForRemoval by remember { mutableStateOf<AppInfo?>(null) }

    fun requirePassword(action: () -> Unit) {
        pendingAction = action
        showPassword = true
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Safe Mode", style = MaterialTheme.typography.titleMedium)
                        Text("Only these apps are available", fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(0.6f))
                    }
                },
                actions = {
                    IconButton(onClick = { requirePassword { showPicker = true } }) {
                        Icon(Icons.Default.Add, "Add apps")
                    }
                    IconButton(onClick = {
                        requirePassword {
                            scope.launch { manager.unlock() }
                        }
                    }) { Icon(Icons.Default.LockOpen, "Exit Safe Mode") }
                }
            )
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            val safeApps = apps.filter { it.packageName in safePkgs && !it.isHidden }
            if (safeApps.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Lock, null, Modifier.size(56.dp),
                            tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(12.dp))
                        Text("No apps yet", style = MaterialTheme.typography.titleMedium)
                        Text("Tap + to add apps. You'll need the Safe Mode password, " +
                                "and locked apps stay hidden even here.",
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.7f))
                    }
                }
            } else {
                LazyVerticalGrid(GridCells.Fixed(4), Modifier.fillMaxSize().padding(8.dp)) {
                    items(safeApps) { app ->
                        AppIcon(
                            app = app, shape = shape, size = 100, showLabel = labels, labelSize = 11,
                            onClick = { vm.launch(app) },
                            onLongClick = { selectedForRemoval = app },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }

    if (showPassword) {
        var pw by remember { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showPassword = false; pendingAction = null },
            title = { Text("Enter Safe Mode password") },
            text = {
                Column {
                    OutlinedTextField(pw, { pw = it }, label = { Text("Password") },
                        visualTransformation = PasswordVisualTransformation(), singleLine = true)
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        if (manager.checkPassword(pw)) {
                            showPassword = false
                            pendingAction?.invoke()
                            pendingAction = null
                        } else error = "Incorrect password"
                    }
                }) { Text("Unlock") }
            },
            dismissButton = { TextButton(onClick = { showPassword = false; pendingAction = null }) { Text("Cancel") } }
        )
    }

    selectedForRemoval?.let { app ->
        AlertDialog(
            onDismissRequest = { selectedForRemoval = null },
            title = { Text(app.displayLabel) },
            text = { Text("Remove this app from Safe Mode?") },
            confirmButton = {
                TextButton(onClick = {
                    selectedForRemoval = null
                    requirePassword {
                        manager.removeSafeApp(app.packageName)
                        safePkgs = manager.safeApps()
                    }
                }) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { selectedForRemoval = null }) { Text("Cancel") } }
        )
    }

    if (showPicker) {
        val candidates = apps.filter { !it.isHidden }
        var picked by remember { mutableStateOf(safePkgs.toSet()) }
        AlertDialog(
            onDismissRequest = { showPicker = false },
            title = { Text("Apps available in Safe Mode") },
            text = {
                androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max = 400.dp)) {
                    items(candidates) { app ->
                        val checked = app.packageName in picked
                        ListItem(
                            headlineContent = { Text(app.displayLabel) },
                            leadingContent = { AndroidIcon(app.icon, Modifier.size(36.dp)) },
                            trailingContent = {
                                Checkbox(checked, { picked = if (checked) picked - app.packageName else picked + app.packageName })
                            },
                            modifier = Modifier.clickable {
                                picked = if (checked) picked - app.packageName else picked + app.packageName
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    manager.setSafeApps(picked.toList())
                    safePkgs = manager.safeApps()
                    showPicker = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showPicker = false }) { Text("Cancel") } }
        )
    }
}
