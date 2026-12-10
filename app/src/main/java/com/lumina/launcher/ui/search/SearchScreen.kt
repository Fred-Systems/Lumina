package com.lumina.launcher.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumina.launcher.data.AppRepository
import com.lumina.launcher.data.ContactResult
import com.lumina.launcher.data.FileResult
import com.lumina.launcher.data.MessageThreadResult
import coil.compose.AsyncImage
import com.lumina.launcher.ai.AIRepository
import com.lumina.launcher.ai.AiResult
import com.lumina.launcher.data.Settings
import kotlinx.coroutines.launch
import com.lumina.launcher.model.AppInfo
import com.lumina.launcher.ui.home.AndroidIcon
import com.lumina.launcher.ui.home.LauncherViewModel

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

    val aiRepo = remember { AIRepository(context) }
    val scope = rememberCoroutineScope()
    var aiBusy by remember { mutableStateOf(false) }
    var aiAnswer by remember { mutableStateOf<String?>(null) }
    var aiImageUrl by remember { mutableStateOf<String?>(null) }
    fun askAiInline(q: String) {
        if (q.isBlank()) { onOpenAi(q); return }
        if (aiBusy) return
        aiBusy = true; aiAnswer = null; aiImageUrl = null
        scope.launch {
            val wantsImage = listOf("draw", "image", "picture", "wallpaper", "photo of", "paint").any { q.contains(it, true) }
            if (wantsImage) {
                val encoded = java.net.URLEncoder.encode(q, "UTF-8")
                aiImageUrl = "https://image.pollinations.ai/prompt/$encoded?width=768&height=768&seed=${(Math.random() * 100000).toInt()}&nologo=true&enhance=true"
            } else {
                aiAnswer = when (val r = aiRepo.send(q, emptyList())) {
                    is AiResult.Text -> r.value
                    is AiResult.Command -> aiRepo.executeCommand(r)
                    is AiResult.Error -> "Error: ${r.message}"
                }
            }
            aiBusy = false
        }
    }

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
        if (digitsOnly && autoOpen && !dialed) { dialed = true; repo.dial(query) }
        if (!digitsOnly) dialed = false
    }

    val matchedApps = remember(apps, query) {
        if (query.isBlank()) emptyList()
        else if (digitsOnly) apps.filter { T9.matches(it.displayLabel, query.filter { it.isDigit() }) }
        else apps.filter { it.displayLabel.contains(query, true) }
    }
    val recentApps = remember(apps) { apps.sortedByDescending { it.lastUsed }.take(8) }
    val suggested = remember(apps) { apps.sortedByDescending { it.usageCount }.take(8) }
    val gradient = Brush.horizontalGradient(
        listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary))

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(52.dp))

        // Big modern pill search bar
        Box(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(32.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f))
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text(if (t9) "Search everything, or dial…" else "Search everything…", fontSize = 15.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, null, tint = MaterialTheme.colorScheme.primary) },
                    trailingIcon = {
                        Row {
                            if (query.isNotBlank())
                                IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, null) }
                            IconButton(onClick = onClose) { Icon(Icons.Default.ExpandMore, "Close search") }
                        }
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent
                    )
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val chips = listOf(
                "✨ Ask AI" to { askAiInline(query) },
                "📱 Apps" to {},
                "👤 People" to {},
                "💬 Messages" to {},
                "📁 Files" to {},
                "🌐 Web" to {}
            )
            chips.forEach { (label, action) ->
                AssistChip(
                    onClick = action,
                    label = { Text(label, fontSize = 12.sp) },
                    shape = RoundedCornerShape(20.dp)
                )
            }
        }

        if (query.isBlank()) {
            LazyColumn(Modifier.fillMaxSize().padding(top = 14.dp)) {
                if (suggestions && suggested.isNotEmpty()) {
                    item { SectionLabel("✨ Suggested for you") }
                    item {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            suggested.forEach { app -> SuggestionCard(app, vm) }
                        }
                    }
                }
                if (recents && recentApps.isNotEmpty()) {
                    item { SectionLabel("🕒 Recent") }
                    items(recentApps) { AppRow(it, vm) }
                }
                item {
                    Spacer(Modifier.height(14.dp))
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                            .background(gradient).clickable { onOpenAi("") }.padding(18.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AutoAwesome, null, tint = Color.White)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("Ask AI anything", color = Color.White, fontWeight = FontWeight.Bold)
                                Text("Chat, remember, and control your phone", color = Color.White.copy(0.85f), fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
            return@Column
        }

        LazyColumn(Modifier.fillMaxSize().padding(top = 10.dp)) {
            if (digitsOnly) {
                item {
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                            .background(gradient).clickable { repo.dial(query) }.padding(18.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Call, null, tint = Color.White)
                            Spacer(Modifier.width(12.dp))
                            Text("Call $query", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }
            if (appsEnabled && matchedApps.isNotEmpty()) {
                item { SectionLabel("Apps") }
                items(matchedApps.take(12)) { AppRow(it, vm) }
            }
            if (contacts.isNotEmpty()) {
                item { SectionLabel("Contacts") }
                items(contacts) { c ->
                    Box(
                        Modifier.fillMaxWidth().padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                    ) {
                        Row(Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(42.dp).clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Person, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f).clickable { repo.dial(c.number) }) {
                                Text(c.name, fontWeight = FontWeight.Medium, maxLines = 1)
                                Text(c.number, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.6f))
                            }
                            IconButton(onClick = { repo.dial(c.number) }) {
                                Icon(Icons.Default.Call, "Call", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = {
                                val intent = android.content.Intent(android.content.Intent.ACTION_SENDTO).apply {
                                    data = android.net.Uri.parse("smsto:${c.number}")
                                    addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                runCatching { context.startActivity(intent) }
                            }) { Icon(Icons.Default.Message, "Message", tint = MaterialTheme.colorScheme.primary) }
                        }
                    }
                }
            }
            if (messages.isNotEmpty()) {
                item { SectionLabel("Messages") }
                items(messages) { m ->
                    ResultCard(Icons.Default.Message, m.contactName ?: m.address, m.body) {
                        val threadUri = android.net.Uri.parse("content://mms-sms/conversation/${m.threadId}")
                        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                            setDataAndType(threadUri, "vnd.android.cursor.dir/mms-sms")
                            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        val opened = runCatching { context.startActivity(intent); true }.getOrDefault(false)
                        if (!opened) {
                            val fallback = android.content.Intent(android.content.Intent.ACTION_SENDTO).apply {
                                data = android.net.Uri.parse("smsto:${m.address}")
                                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            runCatching { context.startActivity(fallback) }
                        }
                    }
                }
            }
            if (files.isNotEmpty()) {
                item { SectionLabel("Files") }
                items(files) { f ->
                    ResultCard(Icons.Default.InsertDriveFile, f.name, "${f.size / 1024} KB") {}
                }
            }
            if (matchedApps.isEmpty() && contacts.isEmpty() && messages.isEmpty() && files.isEmpty() && !digitsOnly) {
                item {
                    Column(Modifier.fillMaxWidth().padding(vertical = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.SearchOff, null, Modifier.size(44.dp),
                            tint = MaterialTheme.colorScheme.onSurface.copy(0.4f))
                        Spacer(Modifier.height(8.dp))
                        Text("Nothing found for “$query”", color = MaterialTheme.colorScheme.onSurface.copy(0.6f))
                    }
                }
            }
            if (aiBusy) {
                item {
                    Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Asking AI about “$query”…", fontSize = 13.sp)
                    }
                }
            }
            aiImageUrl?.let { url ->
                item {
                    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                        .padding(12.dp)) {
                        AsyncImage(model = url, contentDescription = "AI generated image",
                            modifier = Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(16.dp)),
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = { onOpenAi(query) }) { Text("Open full AI area →") }
                    }
                }
            }
            aiAnswer?.let { ans ->
                item {
                    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                        .padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("AI answer", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(ans, fontSize = 13.sp, lineHeight = 19.sp)
                        TextButton(onClick = { onOpenAi(query) }) { Text("Open full AI chat →") }
                    }
                }
            }
            if (webEnabled) {
                item {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = {
                        val i = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                            data = android.net.Uri.parse("https://www.google.com/search?q=${java.net.URLEncoder.encode(query, "UTF-8")}")
                            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(i)
                    }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                        Icon(Icons.Default.Public, null); Spacer(Modifier.width(8.dp)); Text("Search web for “$query”")
                    }
                }
            }
            item {
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                        .background(gradient).clickable { askAiInline(query) }.padding(18.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AutoAwesome, null, tint = Color.White)
                        Spacer(Modifier.width(10.dp))
                        Text("Ask AI about “$query”", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(vertical = 12.dp))
}

@Composable
private fun SuggestionCard(app: AppInfo, vm: LauncherViewModel) {
    Column(
        Modifier.width(76.dp).clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
            .clickable { vm.launch(app) }.padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AndroidIcon(app.icon, Modifier.size(52.dp).clip(CircleShape))
    }
}

@Composable
private fun AppRow(app: AppInfo, vm: LauncherViewModel) {
    Box(
        Modifier.fillMaxWidth().padding(vertical = 3.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .clickable { vm.launch(app) }
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            AndroidIcon(app.icon, Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(app.displayLabel, fontWeight = FontWeight.Medium, maxLines = 1)
                Text(app.category, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.6f))
            }
            Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurface.copy(0.35f))
        }
    }
}

@Composable
private fun ResultCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().padding(vertical = 3.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .clickable { onClick() }
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Medium, maxLines = 1)
                Text(subtitle, fontSize = 11.sp, maxLines = 1,
                    color = MaterialTheme.colorScheme.onSurface.copy(0.6f))
            }
        }
    }
}
