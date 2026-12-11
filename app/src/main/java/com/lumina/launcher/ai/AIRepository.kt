package com.lumina.launcher.ai

import android.content.Context
import com.lumina.launcher.data.AppRepository
import com.lumina.launcher.data.ChatThreadEntity
import com.lumina.launcher.data.LuminaDatabase
import com.lumina.launcher.data.toEntity
import com.lumina.launcher.data.Settings
import com.lumina.launcher.model.*
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

sealed class AiResult {
    data class Text(val value: String) : AiResult()
    data class Command(val action: String, val app: String) : AiResult()
    data class Error(val message: String) : AiResult()
}

class AIRepository(private val context: Context) {
    private val settings = Settings(context)
    private val client = OkHttpClient.Builder().connectTimeout(60, TimeUnit.SECONDS).readTimeout(90, TimeUnit.SECONDS).writeTimeout(60, TimeUnit.SECONDS).callTimeout(120, TimeUnit.SECONDS).build()
    private val chatDao = LuminaDatabase.get(context).chats()

    suspend fun send(
        userText: String,
        history: List<ChatMessage>,
        thread: ChatThread? = null
    ): AiResult = withContext(Dispatchers.IO) {
        try {
            val providerId = settings.aiProvider.first()
            val provider = AI_PRESETS.firstOrNull { it.id == providerId } ?: AI_PRESETS[0]
            val key = settings.aiKey.first()
            val model = settings.aiModel.first().ifBlank { provider.defaultModel }
            val system = settings.aiSystemPrompt.first()
            val aiName = settings.aiName.first()
            val systemPrompt = if (aiName.isNotBlank())
                system + "\nYour name (chosen by the user) is: " + aiName + ". Introduce yourself by that name when asked."
            else system
            val memoryBlock = memoryContext()
            val url = buildUrl(provider, model, key)

            val messages = JSONArray()
            messages.put(JSONObject().put("role", "system").put("content", systemPrompt + memoryBlock))
            history.takeLast(20).forEach { msg ->
                messages.put(JSONObject().put("role", msg.role).put("content", msg.content))
            }
            messages.put(JSONObject().put("role", "user").put("content", userText))

            val bodyJson = if (provider.id == "claude") {
                val filtered = JSONArray()
                for (i in 0 until messages.length()) {
                    val m = messages.getJSONObject(i)
                    if (m.getString("role") != "system")
                        filtered.put(JSONObject().put("role", m.getString("role")).put("content", m.getString("content")))
                }
                JSONObject()
                    .put("model", model).put("max_tokens", 1024)
                    .put("system", systemPrompt + memoryBlock).put("messages", filtered)
            } else {
                JSONObject().put("model", model).put("messages", messages)
                    .put("temperature", settings.aiTemperature.first())
            }

            val reqBuilder = Request.Builder().url(url)
                .header("Content-Type", "application/json")
            if (provider.id == "claude") {
                reqBuilder.header("x-api-key", key).header("anthropic-version", "2023-06-01")
            } else if (key.isNotBlank()) {
                reqBuilder.header("Authorization", "Bearer $key")
            }
            if (provider.id == "openrouter") {
                reqBuilder.header("HTTP-Referer", "https://lumina.launcher").header("X-Title", "Lumina Launcher")
            }
            val request = reqBuilder.post(bodyJson.toString().toRequestBody(contentType = "application/json".toMediaType())).build()

            var httpError: AiResult.Error? = null
            val text = client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    httpError = AiResult.Error("${response.code}: ${raw.take(300)}")
                    ""
                } else parseResponse(raw, provider.id)
            }
            if (httpError != null) return@withContext httpError!!

            val cmd = parseCommand(text)
            if (cmd != null) return@withContext cmd

            if (settings.aiMemoryEnabled.first() && thread != null) {
                remember("User asked: ${userText.take(120)}. Assistant replied: ${text.take(120)}")
            }
            AiResult.Text(text)
        } catch (e: Exception) {
            AiResult.Error(e.message ?: "Unknown error")
        }
    }

    /** Fetches the live model list for a provider (OpenAI-compatible GET /models), newest/preferred first. */
    suspend fun fetchModels(provider: AiProvider, key: String): Result<List<String>> = withContext(Dispatchers.IO) {
        val base = provider.baseUrl.trimEnd('/')
        if (base.isBlank()) return@withContext Result.failure(IllegalArgumentException("No endpoint for this provider"))
        try {
            val url = if (provider.id == "gemini") "$base/models?key=$key" else "$base/models"
            val builder = Request.Builder().url(url).header("Accept", "application/json")
            if (provider.id == "claude") {
                builder.header("x-api-key", key).header("anthropic-version", "2023-06-01")
            } else if (key.isNotBlank()) {
                builder.header("Authorization", "Bearer $key")
            }
            var models: List<String> = emptyList()
            client.newCall(builder.build()).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException("HTTP ${response.code}: ${raw.take(220)}")
                }
                val root = JSONObject(raw)
                val arr = when {
                    root.has("data") -> root.getJSONArray("data")
                    root.has("models") -> root.getJSONArray("models")
                    else -> JSONArray()
                }
                models = (0 until arr.length()).mapNotNull { i ->
                    val obj = arr.optJSONObject(i)
                    (obj?.optString("id")?.ifBlank { null }
                        ?: obj?.optString("name")?.removePrefix("models/")?.ifBlank { null })
                }
            }
            Result.success(sortModels(models))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun sortModels(models: List<String>): List<String> {
        val preferred = listOf(
            "gemini-3", "gemini-2.5", "gpt-5", "gpt-4.1", "gpt-4o", "o4-mini", "o3",
            "claude-sonnet-4", "claude-opus-4", "llama-3.3", "llama-4", "deepseek-v3", "deepseek-chat",
            "qwen3", "mistral-large", "grok-4", "command-a"
        )
        fun score(m: String): Int {
            val lower = m.lowercase()
            var best = 0
            preferred.forEachIndexed { idx, pat ->
                if (lower.contains(pat)) best = maxOf(best, preferred.size - idx)
            }
            return best
        }
        return models.sortedWith(compareByDescending<String> { score(it) }.thenByDescending { it })
    }

    private fun buildUrl(provider: AiProvider, model: String, key: String): String = when {
        provider.id == "claude" -> "${provider.baseUrl.trimEnd('/')}/messages"
        provider.id == "gemini" -> "${provider.baseUrl.trimEnd('/')}/chat/completions?key=$key"
        provider.baseUrl.isBlank() -> "https://api.openai.com/v1/chat/completions"
        else -> "${provider.baseUrl.trimEnd('/')}/chat/completions"
    }

    private fun parseResponse(raw: String, providerId: String): String {
        val root = JSONObject(raw)
        return when {
            root.has("choices") -> root.getJSONArray("choices").getJSONObject(0)
                .getJSONObject("message").optString("content", "")
            root.has("content") -> {
                val arr = root.getJSONArray("content")
                if (arr.length() > 0) (arr[0] as? JSONObject)?.optString("text", "") ?: "" else ""
            }
            else -> root.optString("output", raw.take(500))
        }
    }

    fun parseCommand(text: String): AiResult.Command? {
        val regex = Regex("""\{[^{}]*\}""")
        val candidate = regex.findAll(text).map { it.value }.firstOrNull { it.contains("action") } ?: return null
        return runCatching {
            val json = JSONObject(candidate)
            AiResult.Command(json.optString("action"), json.optString("app"))
        }.getOrNull()
    }

    suspend fun executeCommand(command: AiResult.Command): String = withContext(Dispatchers.IO) {
        when (command.action.lowercase()) {
            "open", "launch" -> {
                val apps = AppRepository(context).loadApps()
                val match = apps.firstOrNull { it.displayLabel.equals(command.app, true) }
                    ?: apps.firstOrNull { it.displayLabel.contains(command.app, true) }
                if (match != null) {
                    withContext(Dispatchers.Main) { AppRepository(context).launch(match) }
                    "Opened ${match.displayLabel}"
                } else "I couldn't find an app called ${command.app}."
            }
            "call", "dial" -> {
                val number = command.app.filter { it.isDigit() || it == '+' }
                withContext(Dispatchers.Main) { AppRepository(context).dial(number) }
                "Dialing $number"
            }
            "message", "text" -> {
                val intent = android.content.Intent(android.content.Intent.ACTION_SENDTO).apply {
                    data = android.net.Uri.parse("smsto:${command.app}")
                    addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                "Opening messages"
            }
            "search" -> {
                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                    data = android.net.Uri.parse("https://www.google.com/search?q=${java.net.URLEncoder.encode(command.app, "UTF-8")}")
                    addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                "Searching for ${command.app}"
            }
            else -> "Unknown command: ${command.action}"
        }
    }

    private val memoryDao = LuminaDatabase.get(context).chats()

    private suspend fun memoryContext(): String {
        if (!settings.aiMemoryEnabled.first()) return ""
        return try {
            val prefs = settings.flow.first()
            prefs[stringPreferencesKey("ai_memory")]?.let { "\n\nRemember about the user:\n$it" } ?: ""
        } catch (_: Exception) { "" }
    }

    private suspend fun remember(fact: String) {
        val current = settings.flow.first()[stringPreferencesKey("ai_memory")] ?: ""
        val updated = (current + "\n- " + fact).takeLast(4000)
        settings.setMemoryText(updated)
    }

    suspend fun createThread(title: String = "New chat"): Long = chatDao.saveThread(
        ChatThreadEntity(title = title)
    )

    suspend fun saveThread(thread: ChatThread) = chatDao.saveThread(thread.toEntity())
    suspend fun setSaved(id: Long, saved: Boolean) = chatDao.setSaved(id, saved)
    suspend fun deleteThread(id: Long) = chatDao.deleteThread(id)
    suspend fun appendMessage(msg: ChatMessage) = chatDao.addMessage(msg.toEntity())
}
