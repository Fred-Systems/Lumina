package com.lumina.launcher.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumina.launcher.data.LuminaDatabase
import com.lumina.launcher.data.Settings
import com.lumina.launcher.model.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AIChatScreen(
    initialPrompt: String = "",
    onClose: () -> Unit,
    onOpenApp: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { AIRepository(context) }
    val settings = remember { Settings(context) }
    val dao = remember { LuminaDatabase.get(context).chats() }
    val threads by dao.threads().collectAsState(emptyList())
    var currentThread by remember { mutableStateOf<Long?>(null) }
    var messages by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var input by remember { mutableStateOf(initialPrompt) }
    var busy by remember { mutableStateOf(false) }
    var showProviders by remember { mutableStateOf(false) }
    var pickerProvider by remember { mutableStateOf<AiProvider?>(null) }
    var pickerModels by remember { mutableStateOf<List<String>>(emptyList()) }
    var pickerError by remember { mutableStateOf<String?>(null) }
    var pickerLoading by remember { mutableStateOf(false) }
    var drawerOpen by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    val providerId by settings.aiProvider.collectAsState("pollinations")
    val aiName by settings.aiName.collectAsState("")
    var showNameDialog by remember { mutableStateOf(false) }
    LaunchedEffect(aiName) { if (aiName.isBlank()) showNameDialog = true }
    val model by settings.aiModel.collectAsState("")
    val key by settings.aiKey.collectAsState("")
    val memory by settings.aiMemoryEnabled.collectAsState(true)
    val preset = AI_PRESETS.firstOrNull { it.id == providerId } ?: AI_PRESETS[0]

    LaunchedEffect(currentThread) {
        val id = currentThread
        messages = if (id == null) emptyList()
        else dao.messages(id).first().map { it.toModel() }
    }

    fun newChat(temporary: Boolean = true) {
        scope.launch {
            val id = if (temporary) {
                currentThread = null; messages = emptyList(); 0L
            } else repo.createThread("New chat")
            if (!temporary) currentThread = id
            drawerOpen = false
        }
    }

    fun send() {
        val text = input.trim()
        if (text.isBlank() || busy) return
        input = ""
        busy = true
        val userMsg = ChatMessage(role = "user", content = text, threadId = currentThread ?: 0)
        messages = messages + userMsg
        scope.launch {
            var threadId = currentThread
            if (threadId == null) {
                threadId = repo.createThread(text.take(32))
                currentThread = threadId
            }
            repo.appendMessage(userMsg.copy(threadId = threadId))
            val result = repo.send(text, messages.dropLast(1))
            val replyText = when (result) {
                is AiResult.Text -> result.value
                is AiResult.Command -> repo.executeCommand(result)
                is AiResult.Error -> "Error: ${result.message}"
            }
            val assistant = ChatMessage(role = "assistant", content = replyText, threadId = threadId)
            messages = messages + assistant
            repo.appendMessage(assistant)
            busy = false
        }
    }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    LaunchedEffect(drawerOpen) { if (drawerOpen) drawerState.open() else drawerState.close() }

    ModalNavigationDrawer(
        drawerContent = {
            ModalDrawerSheet {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Conversations", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { drawerOpen = false }) { Icon(Icons.Default.Close, null) }
                }
                ListItem(headlineContent = { Text("+ Temporary chat") },
                    leadingContent = { Icon(Icons.Default.AutoAwesome, null) },
                    modifier = Modifier.clickable { newChat(true) })
                threads.forEach { t ->
                    ListItem(
                        headlineContent = { Text(t.title) },
                        supportingContent = { Text(if (t.saved) "Saved" else "Recent") },
                        leadingContent = { Icon(if (t.saved) Icons.Default.Bookmark else Icons.Default.ChatBubble, null) },
                        trailingContent = {
                            Row {
                                IconButton(onClick = { scope.launch { repo.setSaved(t.id, !t.saved) } }) {
                                    Icon(if (t.saved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder, null)
                                }
                                IconButton(onClick = {
                                    scope.launch {
                                        repo.deleteThread(t.id)
                                        if (currentThread == t.id) { currentThread = null; messages = emptyList() }
                                    }
                                }) { Icon(Icons.Default.Delete, "Delete chat", tint = MaterialTheme.colorScheme.error) }
                            }
                        },
                        modifier = Modifier.clickable {
                            currentThread = t.id; drawerOpen = false
                        }
                    )
                }
            }
        },
        drawerState = drawerState
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("Lumina AI", style = MaterialTheme.typography.titleMedium)
                            Text("${preset.displayName} · ${model.ifBlank { preset.defaultModel }}", fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(0.6f))
                        }
                    },
                    navigationIcon = { IconButton(onClick = { drawerOpen = true }) { Icon(Icons.Default.Menu, null) } },
                    actions = {
                        IconButton(onClick = { newChat(true) }) { Icon(Icons.Default.Add, "New temporary chat") }
                        IconButton(onClick = { scope.launch { settings.setAiMemory(!memory) } }) {
                            Icon(Icons.Default.Psychology, "Memory")
                        }
                        IconButton(onClick = { showProviders = true }) { Icon(Icons.Default.Tune, null) }
                        IconButton(onClick = onClose) { Icon(Icons.Default.Close, null) }
                    }
                )
            }
        ) { padding ->
            Column(Modifier.padding(padding).fillMaxSize()) {
                LazyColumn(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    if (messages.isEmpty()) {
                        item {
                            Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.AutoAwesome, null, Modifier.size(44.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.height(10.dp))
                                Text("Hi, I'm ${aiName.ifBlank { "Lumina" }} ✨", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(6.dp))
                                Text("I live inside Lumina Launcher. Ask me anything, or tell me to open an app, call someone, or search the web — I'll do it.",
                                    fontSize = 12.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onSurface.copy(0.7f),
                                    modifier = Modifier.padding(horizontal = 16.dp))
                            }
                        }
                    }
                    items(messages) { msg ->
                        val mine = msg.role == "user"
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start
                        ) {
                            if (!mine) {
                                Box(Modifier.size(30.dp).clip(androidx.compose.foundation.shape.CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.AutoAwesome, null, Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.primary)
                                }
                                Spacer(Modifier.width(8.dp))
                            }
                            Box(
                                Modifier
                                    .widthIn(max = 270.dp)
                                    .clip(RoundedCornerShape(
                                        topStart = 22.dp, topEnd = 22.dp,
                                        bottomStart = if (mine) 22.dp else 6.dp,
                                        bottomEnd = if (mine) 6.dp else 22.dp))
                                    .background(if (mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(msg.content, color = if (mine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    fontSize = 14.sp)
                            }
                        }
                    }
                    if (busy) item {
                        Row(Modifier.padding(12.dp)) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp)); Text("Thinking…", fontSize = 12.sp)
                        }
                    }
                }
                if (messages.isEmpty()) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Open WhatsApp", "What's the weather today?", "Call Mom", "Hide the Settings app").forEach { s ->
                            AssistChip(onClick = { input = s; send() }, label = { Text(s, fontSize = 11.sp) },
                                shape = RoundedCornerShape(18.dp))
                        }
                    }
                }
                if (notice != null) {
                    Text(notice!!, color = MaterialTheme.colorScheme.error, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 12.dp))
                }
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f).clip(RoundedCornerShape(28.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f))) {
                        OutlinedTextField(
                            value = input, onValueChange = { input = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("Ask anything, or say “open WhatsApp”…", fontSize = 13.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(28.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                                unfocusedBorderColor = androidx.compose.ui.graphics.Color.Transparent),
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSend = { send() })
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    FloatingActionButton(onClick = { send() }, modifier = Modifier.size(52.dp),
                        shape = androidx.compose.foundation.shape.CircleShape) {
                        Icon(Icons.Default.Send, "Send")
                    }
                }
            }
        }
    }

    if (showNameDialog) {
        var picked by remember { mutableStateOf("Lumina") }
        var custom by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNameDialog = false },
            title = { Text("What should you call me?") },
            text = {
                Column {
                    Text("I'm the Lumina AI assistant. Pick a name — or type your own. You can change it anytime in Settings → AI.", fontSize = 12.sp)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Lumina", "Nova", "Sage", "Orbit").forEach { name ->
                            FilterChip(selected = picked == name && custom.isBlank(),
                                onClick = { picked = name; custom = "" }, label = { Text(name) })
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(custom, { custom = it }, label = { Text("Custom name") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { settings.setAiName(custom.ifBlank { picked }) }
                    showNameDialog = false
                }) { Text("That's me") }
            },
            dismissButton = { TextButton(onClick = { showNameDialog = false }) { Text("Later") } }
        )
    }

    if (showProviders) {
        AlertDialog(
            onDismissRequest = { showProviders = false; pickerProvider = null },
            title = { Text(pickerProvider?.displayName ?: "AI provider") },
            text = {
                if (pickerProvider == null) {
                    LazyColumn {
                        items(AI_PRESETS) { p ->
                            ListItem(
                                headlineContent = { Text(p.displayName) },
                                supportingContent = { Text(if (providerId == p.id) "Selected · ${model.ifBlank { p.defaultModel }}" else p.defaultModel) },
                                trailingContent = { if (providerId == p.id) Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary) },
                                modifier = Modifier.clickable {
                                    scope.launch { settings.setAiProvider(p.id) }
                                    pickerProvider = p
                                    pickerLoading = true
                                    pickerError = null
                                    scope.launch {
                                        repo.fetchModels(p, key)
                                            .onSuccess { pickerModels = it }
                                            .onFailure { pickerError = it.message }
                                        pickerLoading = false
                                    }
                                }
                            )
                        }
                        item {
                            OutlinedTextField(key, { scope.launch { settings.setAiKey(it) } },
                                label = { Text("API key (optional for Ollama/Pollinations)") }, singleLine = true)
                            OutlinedTextField(model, { scope.launch { settings.setAiModel(it) } },
                                label = { Text("Model override") }, singleLine = true)
                        }
                    }
                } else {
                    Column {
                        if (pickerLoading) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Fetching live models…", fontSize = 12.sp)
                            }
                        } else if (pickerError != null) {
                            Text("Couldn't load models: $pickerError", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                        } else if (pickerModels.isEmpty()) {
                            Text("No models returned for this provider. Check the API key, or type a model name manually in Settings → AI.", fontSize = 12.sp)
                        } else {
                            LazyColumn(Modifier.heightIn(max = 400.dp)) {
                                items(pickerModels) { m ->
                                    ListItem(
                                        headlineContent = { Text(m, fontSize = 13.sp) },
                                        trailingContent = { if (model == m) Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary) },
                                        modifier = Modifier.clickable {
                                            scope.launch { settings.setAiModel(m) }
                                            showProviders = false
                                            pickerProvider = null
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (pickerProvider != null) pickerProvider = null else showProviders = false
                }) { Text(if (pickerProvider != null) "Back" else "Done") }
            }
        )
    }

}
