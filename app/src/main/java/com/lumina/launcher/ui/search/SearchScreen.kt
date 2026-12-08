package com.lumina.launcher.ui.search

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumina.launcher.data.AppRepository
import com.lumina.launcher.data.ContactResult
import com.lumina.launcher.data.FileResult
import com.lumina.launcher.data.MessageThreadResult
import com.lumina.launcher.data.Settings
import com.lumina.launcher.model.AppInfo
import com.lumina.launcher.ui.home.AndroidIcon
import com.lumina.launcher.ui.home.LauncherViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

object T9 {
    private val map = mapOf(
        '2' to "abc", '3' to "def", '4' to "ghi", '5' to "jkl",
        '6' to "mno", '7' to "pqrs", '8' to "tuv", '9' to "wxyz"
    )

    fun matches(text: String, digits: String): Boolean {
        if (digits.isEmpty()) return true
        val words = text.lowercase().split(Regex("[^a-z0-9]+")).filter { it.isNotBlank() }
        return words.any { word ->
            val encoded = word.map { ch -> map.entries.firstOrNull { ch.toString() in it.value }?.key ?: ch }.joinToString("")
            encoded.startsWith(digits) || encoded.contains(digits)
        }
    }

    val isDigits: (String) -> Boolean = { it.isNotBlank() && it.all { c -> c.isDigit() || c == '+' || c == ' ' || c == '-' } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    vm: LauncherViewModel,
    onClose: () -> Unit,
    onOpenAi: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { AppRepository(context) }
    val settings = remember { Settings(context) }
    val apps by vm.visibleApps.collectAsState()
    val contactsEnabled by vm.settings.searchContacts.collectAsState(false)
    val messagesEnabled by vm.settings.searchMessages.collectAsState(false)
    val filesEnabled by vm.settings.searchFiles.collectAsState(false)
    val appsEnabled by vm.settings.searchApps.collectAsState(true)
    val webEnabled by vm.settings.searchWeb.collectAsState(true)
    val t9 by vm.t9Dialing.collectAsState(true)
    val autoOpen by vm.t9AutoOpen.collectAsState(true)
    val recents by vm.settings.recentsEnabled.collectAsState(true)
    val suggestions by vm.settings.suggestionsEnabled.collectAsState(true)

    var query by remember { mutableStateOf("") }
    var contacts by remember { mutableStateOf<List<ContactResult>>(emptyList()) }
    var messages by remember { mutableStateOf<List<MessageThreadResult>>(emptyList()) }
    var files by remember { mutableStateOf<List<FileResult>>(emptyList()) }
    var dialed by remember { mutableStateOf(false) }

    val digitsOnly = t9 && T9.isDigits(query) && query.filter { it.isDigit() }.length >= 3

    LaunchedEffect(query, contactsEnabled, messagesEnabled, filesEnabled) {
        if (query.isBlank()) {
            contacts = emptyList(); messages = emptyList(); files = emptyList(); return@LaunchedEffect
        }
        contacts = if (contactsEnabled && !digitsOnly) repo.searchContacts(query) else emptyList()
        messages = if (messagesEnabled && !digitsOnly) repo.searchMessages(query) else emptyList()
        files = if (filesEnabled && !digitsOnly) repo.searchFiles(query) else emptyList()
    }

    LaunchedEffect(digitsOnly, autoOpen) {
        if (digitsOnly && autoOpen && !dialed) {
            dialed = true
            repo.dial(query)
        }
        if (!digitsOnly) dialed = false
    }

    val matchedApps = remember(apps, query) {
        if (query.isBlank()) emptyList()
        else if (digitsOnly) apps.filter { T9.matches(it.displayLabel, query.filter { it.isDigit() }) }
        else apps.filter { it.displayLabel.contains(query, true) }
    }

    val recentApps = remember(apps) { apps.sortedByDescending { it.lastUsed }.take(6) }
    val suggested = remember(apps) { apps.sortedByDescending { it.usageCount }.take(6) }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Spacer(Modifier.height(28.dp))
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(if (t9) "Search apps, people, files — or dial a number…" else "Search…") },
            leadingIcon = { Icon(Icons.Default.Search, null) },
            trailingIcon = {
                Row {
                    if (query.isNotBlank()) IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, null) }
                    IconButton(onClick = onClose) { Icon(Icons.Default.ExpandMore, null) }
                }
            },
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Text),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors()
        )

        if (query.isBlank()) {
            LazyColumn(Modifier.fillMaxSize().padding(top = 12.dp)) {
                if (suggestions && suggested.isNotEmpty()) {
                    item { SectionLabel("Suggestions") }
                    items(suggested) { AppRow(it, vm) }
                }
                if (recents && recentApps.isNotEmpty()) {
                    item { SectionLabel("Recent") }
                    items(recentApps) { AppRow(it, vm) }
                }
                item {
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { onOpenAi("") }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.AutoAwesome, null); Spacer(Modifier.width(8.dp)); Text("Ask AI anything")
                    }
                }
            }
            return@Column
        }

        LazyColumn(Modifier.fillMaxSize().padding(top = 8.dp)) {
            if (digitsOnly) {
                item {
                    Card(modifier = Modifier.fillMaxWidth().clickable { repo.dial(query) }, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Call, null, tint = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(12.dp))
                            Text("Call $query", color = MaterialTheme.colorScheme.onPrimary, fontSize = 18.sp)
                        }
                    }
                }
            }
            if (appsEnabled && matchedApps.isNotEmpty()) {
                item { SectionLabel("Apps") }
                items(matchedApps.take(12)) { AppRow(it, vm) }
            }
            if (contacts.isNotEmpty()) {
                item { SectionLabel("Contacts") }
                items(contacts) { c ->
                    ListItem(headlineContent = { Text(c.name) }, supportingContent = { Text(c.number) },
                        leadingContent = { Icon(Icons.Default.Person, null) },
                        modifier = Modifier.clickable { repo.dial(c.number) })
                }
            }
            if (messages.isNotEmpty()) {
                item { SectionLabel("Messages") }
                items(messages) { m ->
                    ListItem(headlineContent = { Text(m.address) }, supportingContent = { Text(m.body, maxLines = 1) },
                        leadingContent = { Icon(Icons.Default.Message, null) })
                }
            }
            if (files.isNotEmpty()) {
                item { SectionLabel("Files") }
                items(files) { f ->
                    ListItem(headlineContent = { Text(f.name) }, supportingContent = { Text("${f.size / 1024} KB") },
                        leadingContent = { Icon(Icons.Default.InsertDriveFile, null) })
                }
            }
            if (webEnabled) {
                item {
                    OutlinedButton(onClick = {
                        val i = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                            data = android.net.Uri.parse("https://www.google.com/search?q=${java.net.URLEncoder.encode(query, "UTF-8")}")
                            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(i)
                    }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Public, null); Spacer(Modifier.width(8.dp)); Text("Search web for “$query”")
                    }
                }
            }
            item {
                Button(onClick = { onOpenAi(query) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.AutoAwesome, null); Spacer(Modifier.width(8.dp)); Text("Ask AI about “$query”")
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(vertical = 10.dp))
}

@Composable
private fun AppRow(app: AppInfo, vm: LauncherViewModel) {
    ListItem(
        headlineContent = { Text(app.displayLabel) },
        supportingContent = { Text(app.category) },
        leadingContent = { AndroidIcon(app.icon, Modifier.size(36.dp)) },
        modifier = Modifier.clickable { vm.launch(app) }
    )
}
