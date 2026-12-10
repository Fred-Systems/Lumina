package com.lumina.launcher.model

import android.graphics.drawable.Drawable

/** A launchable application as seen by the launcher. */
data class AppInfo(
    val packageName: String,
    val activityName: String,
    val label: String,
    val icon: Drawable?,
    val isSystem: Boolean = false,
    val isLumina: Boolean = false,
    val category: String = "Other",
    val customLabel: String? = null,
    val customIconUri: String? = null,
    val iconShape: IconShape = IconShape.ROUNDED_SQUARE,
    val usageCount: Int = 0,
    val lastUsed: Long = 0L,
    val isHidden: Boolean = false
) {
    val displayLabel: String get() = customLabel ?: label
}

enum class IconShape(val label: String) {
    CIRCLE("Circle"), ROUNDED_SQUARE("Rounded square"), SQUARE("Square"),
    SQUIRCLE("Squircle"), TEARDROP("Teardrop"), HEXAGON("Hexagon"),
    DIAMOND("Diamond"), STAR("Star"), TRIANGLE("Triangle"),
    PILL("Pill"), CLOUD("Cloud"), THREE_D("3D"), GLASS("Glass"),
    OUTLINE("Outline"), GRADIENT("Gradient"), NEON("Neon")
}

enum class DrawerLayout(val label: String) {
    ALL_APPS("All apps"), CATEGORIES("Categories"), GRID_PACK("Custom grid"),
    FAVORITES("Favorites only"), LIST("List")
}

enum class SortMode(val label: String) {
    ALPHABETICAL("Alphabetical"), MOST_USED("Most used (auto)"),
    RECENTLY_USED("Recently used"), NEWEST_INSTALLED("Newest installed"),
    CUSTOM("Custom order"), CATEGORY("By category")
}

enum class ThemeMode(val label: String) {
    SYSTEM("Follow system"), LIGHT("Light"), DARK("Dark"),
    MIDNIGHT("Midnight"), AMOLED("True black / AMOLED"), SUNRISE("Sunrise"),
    FOREST("Forest"), OCEAN("Ocean"), LAVENDER("Lavender"),
    MONOCHROME("Monochrome"), AUTO_TIME("Auto by time of day"),
    AUTO_WEATHER("Auto by weather")
}

enum class WidgetType(val label: String) {
    ANALOG_CLOCK("Analog clock"), DIGITAL_CLOCK("Digital clock"),
    WEATHER("Weather"), ZMANIM("Jewish zmanim"), NOTIFICATIONS("Notifications"),
    STATUS_BAR("Status bar"), BATTERY("Battery"), CALENDAR("Calendar"),
    AGENDA("Agenda"), NOTES("Quick notes"), TODO("To-do list"),
    MUSIC("Now playing"), STEPS("Step counter"), AI_ASSISTANT("AI assistant"),
    SEARCH("Search bar"), SHORTCUTS("Shortcuts"), PHOTO("Photo frame"),
    COUNTDOWN("Countdown"), QUOTE("Daily quote"), NETWORK("Network speed"),
    CPU("CPU / RAM monitor"), PRAYER("Prayer times"), WORLD_CLOCK("World clock")
}

data class WidgetInstance(
    val id: Int,
    val type: WidgetType,
    val widthCells: Int = 2,
    val heightCells: Int = 2,
    val config: Map<String, String> = emptyMap()
)

enum class WallpaperTarget(val label: String) {
    HOME("Home screen"), DRAWER("App drawer"), LOCK("Lock screen"), ALL("All")
}

enum class WallpaperMode(val label: String) {
    STATIC("Static"), DAILY("Changes every day"),
    WEATHER("Matches the weather"), SLIDESHOW("Slideshow"),
    TIME_OF_DAY("Changes by time of day")
}

data class AiProvider(
    val id: String,
    val displayName: String,
    val baseUrl: String,
    val defaultModel: String,
    val keyPrefix: String = "",
    val requiresKey: Boolean = true
)

val AI_PRESETS = listOf(
    AiProvider("pollinations", "Pollinations AI (free, no key)", "https://gen.pollinations.ai/v1", "openai", "", false),
    AiProvider("kilo", "Kilo AI Gateway", "https://api.kilo.ai/api/gateway", "anthropic/claude-sonnet-4", ""),
    AiProvider("ovh", "OVHcloud AI Endpoints", "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1", "Meta-Llama-3_3-70B-Instruct", ""),
    AiProvider("gemini", "Google Gemini", "https://generativelanguage.googleapis.com/v1beta/openai", "gemini-2.5-flash", "AIza"),
    AiProvider("openai", "ChatGPT (OpenAI)", "https://api.openai.com/v1", "gpt-4o-mini", "sk-"),
    AiProvider("nvidia", "NVIDIA NIM", "https://integrate.api.nvidia.com/v1", "meta/llama-3.3-70b-instruct", "nvapi-"),
    AiProvider("claude", "Anthropic Claude", "https://api.anthropic.com/v1", "claude-sonnet-4-5", "sk-ant-"),
    AiProvider("openrouter", "OpenRouter (any model)", "https://openrouter.ai/api/v1", "openai/gpt-4o-mini", "sk-or-"),
    AiProvider("deepseek", "DeepSeek", "https://api.deepseek.com/v1", "deepseek-chat", "sk-"),
    AiProvider("mistral", "Mistral AI", "https://api.mistral.ai/v1", "mistral-small-latest", ""),
    AiProvider("groq", "Groq", "https://api.groq.com/openai/v1", "llama-3.3-70b-versatile", "gsk_"),
    AiProvider("ollama", "Ollama (local, no key)", "http://127.0.0.1:11434/v1", "llama3.2", "", false),
    AiProvider("custom", "Custom / OpenAI-compatible", "", "", "", true)
)

data class ChatMessage(
    val id: Long = 0,
    val threadId: Long = 0,
    val role: String,
    val content: String,
    val timestamp: Long = System.currentTimeMillis(),
    val attachmentUri: String? = null
)

data class ChatThread(
    val id: Long = 0,
    val title: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val saved: Boolean = false,
    val systemPrompt: String = ""
)

enum class GestureType(val label: String) {
    SINGLE_CLICK("Single click"), DOUBLE_CLICK("Double click"),
    LONG_PRESS("Long press"), TRIPLE_CLICK("Triple click"),
    SWIPE_UP("Swipe up"), SWIPE_DOWN("Swipe down"),
    SWIPE_LEFT("Swipe left"), SWIPE_RIGHT("Swipe right"),
    TWO_FINGER("Two-finger tap"), SHAKE("Shake"),
    KEY_COMBINATION("Key combination")
}

data class ShortcutAction(
    val packageName: String,
    val gesture: GestureType,
    val keys: String = "",
    val enabled: Boolean = true,
    val allowLockedApps: Boolean = false
)
