package com.lumina.launcher.ui.settings

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import androidx.fragment.app.FragmentActivity
import com.lumina.launcher.data.HiddenAppEntity
import com.lumina.launcher.hidden.HiddenAppsManager
import com.lumina.launcher.ui.home.AndroidIcon
import com.lumina.launcher.ui.home.LauncherViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HiddenAppsScreen(vm: LauncherViewModel, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val manager = remember { HiddenAppsManager(context) }
    val hidden by vm.hiddenEntities.collectAsState(emptyList())
    val hasPassword by vm.passwordConfigured.collectAsState(false)
    val unlocked by vm.unlockedAt.collectAsState()
    val timeout by vm.settings.lockTimeout.collectAsState(60_000)
    val biometric by vm.settings.biometricEnabled.collectAsState(false)
    var unlockedLocal by remember { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var showNoPasswordConfirm by remember { mutableStateOf(false) }
    val isUnlocked = unlockedLocal || (unlocked > 0 && System.currentTimeMillis() - unlocked < timeout)

    LaunchedEffect(Unit) { if (manager.canUseBiometric()) { /* offered below when a password exists */ } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Locked apps") },
                navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.Default.ArrowBack, null) } },
                actions = {
                    if (isUnlocked && hasPassword) {
                        TextButton(onClick = { vm.requestLock(); unlockedLocal = false }) { Text("Lock") }
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth().padding(16.dp)
            ) {
                Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState())) {
                    Text("Important", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Your phone's built-in Settings app will NOT hide apps from Lumina. " +
                                "Hide the phone's Settings app here, then use Lumina Settings (this launcher's settings app) " +
                                "for all phone settings — it hides locked apps everywhere in Lumina, and its shortcuts and " +
                                "widget menus will never show them.",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            if (!hasPassword) {
                Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState())) {
                    Text("Set a password for locked apps", style = MaterialTheme.typography.titleMedium)
                    Text("You may also continue with no password.", fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(0.65f))
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(password, { password = it }, label = { Text("Password") },
                        visualTransformation = PasswordVisualTransformation(), singleLine = true,
                        modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(confirm, { confirm = it }, label = { Text("Confirm password") },
                        visualTransformation = PasswordVisualTransformation(), singleLine = true,
                        modifier = Modifier.fillMaxWidth())
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                    Spacer(Modifier.height(12.dp))
                    Row {
                        Button(onClick = {
                            scope.launch {
                                val result = manager.setPassword(password, confirm)
                                if (result.isSuccess) { unlockedLocal = true; error = null }
                                else error = result.exceptionOrNull()?.message
                            }
                        }) { Text("Set password") }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(onClick = { showNoPasswordConfirm = true }) { Text("No password") }
                    }
                }
            } else if (!isUnlocked) {
                Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState())) {
                    Text("Enter password to unlock", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(password, { password = it }, label = { Text("Password") },
                        visualTransformation = PasswordVisualTransformation(), singleLine = true,
                        modifier = Modifier.fillMaxWidth())
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                    Spacer(Modifier.height(12.dp))
                    Row {
                        Button(onClick = {
                            scope.launch {
                                if (manager.checkPassword(password)) { unlockedLocal = true; vm.unlock(); error = null }
                                else error = "Incorrect password"
                            }
                        }) { Text("Unlock") }
                        if (biometric && context is FragmentActivity) {
                            Spacer(Modifier.width(8.dp))
                            OutlinedButton(onClick = {
                                manager.showBiometricPrompt(context as FragmentActivity,
                                    onSuccess = { unlockedLocal = true; vm.unlock() },
                                    onError = { error = it })
                            }) { Text("Use biometrics") }
                        }
                    }
                    TextButton(onClick = { scope.launch { manager.removePassword(); password = "" } }) {
                        Text("Remove password")
                    }
                }
            } else {
                LazyColumn(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                    item { Text("${hidden.size} hidden app(s)", style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(12.dp)) }
                    items(hidden) { app ->
                        HiddenRow(app, vm)
                    }
                    item {
                        Card(Modifier.fillMaxWidth().padding(12.dp)) {
                            Column(Modifier.padding(12.dp)) {
                                Text("To hide more apps", style = MaterialTheme.typography.titleSmall)
                                Text("Long-press any app → Hide app. Hidden apps never appear in the drawer, home, search, " +
                                        "suggestions, shortcuts, or widget pickers.", fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(0.7f))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNoPasswordConfirm) {
        AlertDialog(
            onDismissRequest = { showNoPasswordConfirm = false },
            title = { Text("Continue without a password?") },
            text = { Text("Anyone with access to your phone will be able to open the locked area. You can set a password later in Lumina Settings → Privacy.") },
            confirmButton = { TextButton(onClick = { scope.launch { manager.removePassword(); unlockedLocal = true; showNoPasswordConfirm = false } }) { Text("Continue") } },
            dismissButton = { TextButton(onClick = { showNoPasswordConfirm = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun HiddenRow(app: HiddenAppEntity, vm: LauncherViewModel) {
    val context = LocalContext.current
    val icon = remember(app.packageName) {
        runCatching {
            context.packageManager.getApplicationIcon(app.packageName)
        }.getOrNull()
    }
    ListItem(
        headlineContent = { Text(app.label) },
        supportingContent = { Text(app.packageName, fontSize = 10.sp) },
        leadingContent = { AndroidIcon(icon, Modifier.size(40.dp)) },
        trailingContent = {
            IconButton(onClick = { vm.unhide(app.packageName) }) { Icon(Icons.Default.Visibility, "Unhide") }
        },
        modifier = Modifier.clickable { vm.launchPackage(app.packageName) }
    )
}
