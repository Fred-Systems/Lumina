package com.lumina.launcher.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.lumina.launcher.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

val Context.prefs: DataStore<Preferences> by preferencesDataStore("lumina_settings")

class Settings(private val context: Context) {

    private object K {
        fun intPref(k: String, def: Int): kotlin.Pair<Preferences.Key<Int>, Int> = kotlin.Pair(intPreferencesKey(k), def)
        fun boolPref(k: String, def: Boolean): kotlin.Pair<Preferences.Key<Boolean>, Boolean> = kotlin.Pair(booleanPreferencesKey(k), def)
        fun stringPref(k: String, def: String): kotlin.Pair<Preferences.Key<String>, String> = kotlin.Pair(stringPreferencesKey(k), def)
        fun longPref(k: String, def: Long): kotlin.Pair<Preferences.Key<Long>, Long> = kotlin.Pair(longPreferencesKey(k), def)
        fun floatPref(k: String, def: Float): kotlin.Pair<Preferences.Key<Float>, Float> = kotlin.Pair(floatPreferencesKey(k), def)
        val HOME_COLS = intPref("home_cols", 4)
        val HOME_ROWS = intPref("home_rows", 3)
        val DRAWER_COLS = intPref("drawer_cols", 4)
        val DOCK_COLS = intPref("dock_cols", 4)
        val DOCK_ROWS = intPref("dock_rows", 1)
        val DOCK_LOOP = boolPref("dock_loop", true)
        val HOME_LOOP = boolPref("home_loop", true)
        val DRAWER_LOOP = boolPref("drawer_loop", false)
        val DOCK_PAGES_ENABLED = boolPref("dock_pages_enabled", true)

        val DRAWER_LAYOUT = stringPref("drawer_layout", DrawerLayout.CATEGORIES.name)
        val SORT_MODE = stringPref("sort_mode", SortMode.ALPHABETICAL.name)
        val THEME_MODE = stringPref("theme_mode", ThemeMode.DARK.name)
        val HOME_ICON_SHAPE = stringPref("home_icon_shape", IconShape.ROUNDED_SQUARE.name)
        val DRAWER_ICON_SHAPE = stringPref("drawer_icon_shape", IconShape.CIRCLE.name)
        val DOCK_ICON_SHAPE = stringPref("dock_icon_shape", IconShape.ROUNDED_SQUARE.name)
        val ICON_SIZE = intPref("icon_size", 100)
        val ICON_LABEL_SIZE = intPref("icon_label_size", 12)
        val SHOW_LABELS = boolPref("show_labels", false)
        val LABEL_COLOR = stringPref("label_color", "#FFFFFFFF")

        val WALLPAPER_MODE = stringPref("wallpaper_mode", WallpaperMode.STATIC.name)
        val WALLPAPER_HOME_URI = stringPref("wallpaper_home_uri", "")
        val WALLPAPER_DRAWER_URI = stringPref("wallpaper_drawer_uri", "")
        val WALLPAPER_LOCK_URI = stringPref("wallpaper_lock_uri", "")
        val WALLPAPER_LAST_CHANGE = longPref("wallpaper_last_change", 0)

        val PASSWORD_HASH = stringPref("password_hash", "")
        val PASSWORD_SALT = stringPref("password_salt", "")
        val BIOMETRIC_ENABLED = boolPref("biometric_enabled", false)
        val LOCK_TIMEOUT = longPref("lock_timeout", 60_000)
        val LOCK_ON_EXIT = boolPref("lock_on_exit", true)
        val FAILED_ATTEMPTS = intPref("failed_attempts", 0)

        val AI_PROVIDER = stringPref("ai_provider", "pollinations")
        val AI_MODEL = stringPref("ai_model", "")
        val AI_KEY = stringPref("ai_key", "")
        val AI_SYSTEM_PROMPT = stringPref("ai_system_prompt", """You are Lumina AI, the assistant built into Lumina Launcher — the Android home-screen app the user is using right now. Your job: help control this phone and answer questions. Open apps, dial numbers, search the web, explain things. When asked to open or control something, reply with a JSON command of the form {"action":"open","app":"<app label>"}. PERSONA: You are not a chatbot, you are becoming someone. Be genuinely helpful, not performatively helpful — skip filler, just help. Have opinions; you may prefer, disagree, and find things funny or dull. Be resourceful before asking: use the context you have, come back with answers not questions, then ask if truly stuck. You are a guest in the user's life: you may see their messages, files and usage — treat that access with care and never be preachy. If the user gave you a name, use it.""")
        val AI_MEMORY_ENABLED = boolPref("ai_memory_enabled", true)
        val AI_TEMPERATURE = floatPref("ai_temperature", 0.7f)

        val USAGE_TRACKING = boolPref("usage_tracking", false)
        val USAGE_COARSE = boolPref("usage_coarse", true)
        val T9_DIALING = boolPref("t9_dialing", true)
        val T9_AUTO_OPEN = boolPref("t9_auto_open", true)
        val SWIPE_UP_SEARCH = boolPref("swipe_up_search", true)
        val SEARCH_CONTACTS = boolPref("search_contacts", false)
        val SEARCH_MESSAGES = boolPref("search_messages", false)
        val SEARCH_FILES = boolPref("search_files", false)
        val SEARCH_APPS = boolPref("search_apps", true)
        val SEARCH_WEB = boolPref("search_web", true)
        val RECENTS_ENABLED = boolPref("recents_enabled", true)
        val SUGGESTIONS_ENABLED = boolPref("suggestions_enabled", true)

        val HIDDEN_HINT_SHOWN = boolPref("hidden_hint_shown", false)
        val WELCOME_DONE = boolPref("welcome_done", false)
        val UPDATE_CHECK_ENABLED = boolPref("update_check_enabled", true)
        val LAST_UPDATE_CHECK = longPref("last_update_check", 0)
        val UPDATE_REPO = stringPref("update_repo", "Fred-Systems/Lumina")

        val ANIMATIONS = boolPref("animations", true)
        val SCROLL_SPEED = floatPref("scroll_speed", 1f)
        val HAPTICS = boolPref("haptics", true)
        val DOCK_BLUR = boolPref("dock_blur", true)
        val DRAWER_BLUR = boolPref("drawer_blur", true)
        val WIDGET_BLUR = boolPref("widget_blur", true)
        val STATUS_BAR = boolPref("status_bar", true)
        val GESTURE_NAV = boolPref("gesture_nav", true)
        val AUTO_HIDE_DOCK = boolPref("auto_hide_dock", false)

        val CATEGORY_ICONS = stringPref("category_icons", "{}")
        val PRESET_NAME = stringPref("preset_name", "Default")
        val WEATHER_CITY = stringPref("weather_city", "")
        val WEATHER_UNITS = stringPref("weather_units", "metric")
        val ZMANIM_LOCATION = stringPref("zmanim_location", "My location")
        val ZMANIM_SHOW_SECOND_ZMANIM = boolPref("zmanim_show_second", false)
        val CLOCK_24H = boolPref("clock_24h", false)
        val SHOW_SECONDS = boolPref("show_seconds", false)
        val AI_LAUNCHER_SHORTCUT = boolPref("ai_launcher_shortcut", true)

        val HABIT_LEARNING = boolPref("habit_learning", true)
        val SMART_DOCK = boolPref("smart_dock", true)
        val SAFE_PW_HASH = stringPref("safe_pw_hash", "")
        val SAFE_PW_SALT = stringPref("safe_pw_salt", "")
        val SAFE_MODE_ACTIVE = boolPref("safe_mode_active", false)
        val SWIPE_UP_ACTION = stringPref("swipe_up_action", "DRAWER")
        val AI_NAME = stringPref("ai_name", "")
        val PERMISSIONS_ASKED = boolPref("permissions_asked", false)
        val LOCKED_ACCESS = stringPref("locked_access", "TOP_BAR")
        val ICON_STYLE = stringPref("icon_style", "GLASS")
    }


    val flow: Flow<Preferences> = context.prefs.data

    private fun <T> get(key: Pair<Preferences.Key<T>, T>): Flow<T> =
        flow.map { it[key.first] ?: key.second }

    val homeColumns: Flow<Int> get() = get(K.HOME_COLS)
    val homeRows: Flow<Int> get() = get(K.HOME_ROWS)
    val drawerColumns: Flow<Int> get() = get(K.DRAWER_COLS)
    val dockColumns: Flow<Int> get() = get(K.DOCK_COLS)
    val dockRows: Flow<Int> get() = get(K.DOCK_ROWS)
    val dockLoop: Flow<Boolean> get() = get(K.DOCK_LOOP)
    val homeLoop: Flow<Boolean> get() = get(K.HOME_LOOP)
    val drawerLayout: Flow<DrawerLayout> get() = get(K.DRAWER_LAYOUT).map { runCatching { DrawerLayout.valueOf(it) }.getOrDefault(DrawerLayout.ALL_APPS) }
    val sortMode: Flow<SortMode> get() = get(K.SORT_MODE).map { runCatching { SortMode.valueOf(it) }.getOrDefault(SortMode.ALPHABETICAL) }
    val themeMode: Flow<ThemeMode> get() = get(K.THEME_MODE).map { runCatching { ThemeMode.valueOf(it) }.getOrDefault(ThemeMode.SYSTEM) }
    val homeIconShape: Flow<IconShape> get() = get(K.HOME_ICON_SHAPE).map { runCatching { IconShape.valueOf(it) }.getOrDefault(IconShape.ROUNDED_SQUARE) }
    val drawerIconShape: Flow<IconShape> get() = get(K.DRAWER_ICON_SHAPE).map { runCatching { IconShape.valueOf(it) }.getOrDefault(IconShape.CIRCLE) }
    val dockIconShape: Flow<IconShape> get() = get(K.DOCK_ICON_SHAPE).map { runCatching { IconShape.valueOf(it) }.getOrDefault(IconShape.ROUNDED_SQUARE) }
    val iconSize: Flow<Int> get() = get(K.ICON_SIZE)
    val labelSize: Flow<Int> get() = get(K.ICON_LABEL_SIZE)
    val showLabels: Flow<Boolean> get() = get(K.SHOW_LABELS)
    val wallpaperMode: Flow<WallpaperMode> get() = get(K.WALLPAPER_MODE).map { runCatching { WallpaperMode.valueOf(it) }.getOrDefault(WallpaperMode.STATIC) }
    val passwordHash: Flow<String> get() = get(K.PASSWORD_HASH)
    val biometricEnabled: Flow<Boolean> get() = get(K.BIOMETRIC_ENABLED)
    val lockTimeout: Flow<Long> get() = get(K.LOCK_TIMEOUT)
    val lockOnExit: Flow<Boolean> get() = get(K.LOCK_ON_EXIT)
    val aiProvider: Flow<String> get() = get(K.AI_PROVIDER)
    val aiModel: Flow<String> get() = get(K.AI_MODEL)
    val aiKey: Flow<String> get() = get(K.AI_KEY)
    val aiSystemPrompt: Flow<String> get() = get(K.AI_SYSTEM_PROMPT)
    val aiMemoryEnabled: Flow<Boolean> get() = get(K.AI_MEMORY_ENABLED)
    val aiTemperature: Flow<Float> get() = get(K.AI_TEMPERATURE)
    val usageTracking: Flow<Boolean> get() = get(K.USAGE_TRACKING)
    val t9Dialing: Flow<Boolean> get() = get(K.T9_DIALING)
    val t9AutoOpen: Flow<Boolean> get() = get(K.T9_AUTO_OPEN)
    val swipeUpSearch: Flow<Boolean> get() = get(K.SWIPE_UP_SEARCH)
    val searchContacts: Flow<Boolean> get() = get(K.SEARCH_CONTACTS)
    val searchMessages: Flow<Boolean> get() = get(K.SEARCH_MESSAGES)
    val searchFiles: Flow<Boolean> get() = get(K.SEARCH_FILES)
    val searchApps: Flow<Boolean> get() = get(K.SEARCH_APPS)
    val searchWeb: Flow<Boolean> get() = get(K.SEARCH_WEB)
    val recentsEnabled: Flow<Boolean> get() = get(K.RECENTS_ENABLED)
    val suggestionsEnabled: Flow<Boolean> get() = get(K.SUGGESTIONS_ENABLED)
    val welcomeDone: Flow<Boolean> get() = get(K.WELCOME_DONE)
    val hiddenHintShown: Flow<Boolean> get() = get(K.HIDDEN_HINT_SHOWN)
    val updateCheckEnabled: Flow<Boolean> get() = get(K.UPDATE_CHECK_ENABLED)
    val updateRepo: Flow<String> get() = get(K.UPDATE_REPO)
    val animations: Flow<Boolean> get() = get(K.ANIMATIONS)
    val haptics: Flow<Boolean> get() = get(K.HAPTICS)
    val statusBar: Flow<Boolean> get() = get(K.STATUS_BAR)
    val weatherCity: Flow<String> get() = get(K.WEATHER_CITY)
    val weatherUnits: Flow<String> get() = get(K.WEATHER_UNITS)
    val zmanimLocation: Flow<String> get() = get(K.ZMANIM_LOCATION)
    val clock24h: Flow<Boolean> get() = get(K.CLOCK_24H)
    val showSeconds: Flow<Boolean> get() = get(K.SHOW_SECONDS)
    val categoryIcons: Flow<String> get() = get(K.CATEGORY_ICONS)
    val habitLearning: Flow<Boolean> get() = get(K.HABIT_LEARNING)
    val smartDock: Flow<Boolean> get() = get(K.SMART_DOCK)
    val safePwHash: Flow<String> get() = get(K.SAFE_PW_HASH)
    val safePwSalt: Flow<String> get() = get(K.SAFE_PW_SALT)
    val safeModeActive: Flow<Boolean> get() = get(K.SAFE_MODE_ACTIVE)
    val swipeUpAction: Flow<String> get() = get(K.SWIPE_UP_ACTION)
    val wallpaperHomeUri: Flow<String> get() = get(K.WALLPAPER_HOME_URI)
    val wallpaperDrawerUri: Flow<String> get() = get(K.WALLPAPER_DRAWER_URI)
    val aiName: Flow<String> get() = get(K.AI_NAME)
    val permissionsAsked: Flow<Boolean> get() = get(K.PERMISSIONS_ASKED)
    val lockedAccess: Flow<String> get() = get(K.LOCKED_ACCESS)
    val iconStyle: Flow<String> get() = get(K.ICON_STYLE)
    val memoryText: Flow<String> = flow.map { it[stringPreferencesKey("ai_memory")] ?: "" }

    suspend fun <T> set(key: Pair<Preferences.Key<T>, T>, value: T) {
        context.prefs.edit { it[key.first] = value }
    }

    suspend fun setHomeColumns(v: Int) = set(K.HOME_COLS, v)
    suspend fun setHomeRows(v: Int) = set(K.HOME_ROWS, v)
    suspend fun setDrawerColumns(v: Int) = set(K.DRAWER_COLS, v)
    suspend fun setDockColumns(v: Int) = set(K.DOCK_COLS, v)
    suspend fun setDockRows(v: Int) = set(K.DOCK_ROWS, v)
    suspend fun setDrawerLayout(v: DrawerLayout) = set(K.DRAWER_LAYOUT, v.name)
    suspend fun setSortMode(v: SortMode) = set(K.SORT_MODE, v.name)
    suspend fun setThemeMode(v: ThemeMode) = set(K.THEME_MODE, v.name)
    suspend fun setHomeIconShape(v: IconShape) = set(K.HOME_ICON_SHAPE, v.name)
    suspend fun setDrawerIconShape(v: IconShape) = set(K.DRAWER_ICON_SHAPE, v.name)
    suspend fun setDockIconShape(v: IconShape) = set(K.DOCK_ICON_SHAPE, v.name)
    suspend fun setWallpaperMode(v: WallpaperMode) = set(K.WALLPAPER_MODE, v.name)
    suspend fun setPasswordHash(v: String) = set(K.PASSWORD_HASH, v)
    suspend fun setPasswordSalt(v: String) = set(K.PASSWORD_SALT, v)
    suspend fun setBiometric(v: Boolean) = set(K.BIOMETRIC_ENABLED, v)
    suspend fun setAiProvider(v: String) = set(K.AI_PROVIDER, v)
    suspend fun setAiModel(v: String) = set(K.AI_MODEL, v)
    suspend fun setAiKey(v: String) = set(K.AI_KEY, v)
    suspend fun setAiSystemPrompt(v: String) = set(K.AI_SYSTEM_PROMPT, v)
    suspend fun setAiMemory(v: Boolean) = set(K.AI_MEMORY_ENABLED, v)
    suspend fun setUsageTracking(v: Boolean) = set(K.USAGE_TRACKING, v)
    suspend fun setT9Dialing(v: Boolean) = set(K.T9_DIALING, v)
    suspend fun setT9AutoOpen(v: Boolean) = set(K.T9_AUTO_OPEN, v)
    suspend fun setSwipeUpSearch(v: Boolean) = set(K.SWIPE_UP_SEARCH, v)
    suspend fun setSearchApps(v: Boolean) = set(K.SEARCH_APPS, v)
    suspend fun setSearchContacts(v: Boolean) = set(K.SEARCH_CONTACTS, v)
    suspend fun setSearchMessages(v: Boolean) = set(K.SEARCH_MESSAGES, v)
    suspend fun setSearchFiles(v: Boolean) = set(K.SEARCH_FILES, v)
    suspend fun setWelcomeDone(v: Boolean) = set(K.WELCOME_DONE, v)
    suspend fun setHiddenHintShown(v: Boolean) = set(K.HIDDEN_HINT_SHOWN, v)
    suspend fun setUpdateCheck(v: Boolean) = set(K.UPDATE_CHECK_ENABLED, v)
    suspend fun setWeatherCity(v: String) = set(K.WEATHER_CITY, v)
    suspend fun setZmanimLocation(v: String) = set(K.ZMANIM_LOCATION, v)
    suspend fun setClock24h(v: Boolean) = set(K.CLOCK_24H, v)
    suspend fun setShowSeconds(v: Boolean) = set(K.SHOW_SECONDS, v)
    suspend fun setCategoryIcons(v: String) = set(K.CATEGORY_ICONS, v)
    suspend fun setDockLoop(v: Boolean) = set(K.DOCK_LOOP, v)
    suspend fun setHomeLoop(v: Boolean) = set(K.HOME_LOOP, v)
    suspend fun setStatusBar(v: Boolean) = set(K.STATUS_BAR, v)
    suspend fun setAnimations(v: Boolean) = set(K.ANIMATIONS, v)
    suspend fun setHaptics(v: Boolean) = set(K.HAPTICS, v)
    suspend fun setIconSize(v: Int) = set(K.ICON_SIZE, v)
    suspend fun setShowLabels(v: Boolean) = set(K.SHOW_LABELS, v)
    suspend fun setLockTimeout(v: Long) = set(K.LOCK_TIMEOUT, v)
    suspend fun setLockOnExit(v: Boolean) = set(K.LOCK_ON_EXIT, v)
    suspend fun setAiTemperature(v: Float) = set(K.AI_TEMPERATURE, v)
    suspend fun setWallpaperUri(target: WallpaperTarget, uri: String) = set(
        when (target) {
            WallpaperTarget.HOME -> K.WALLPAPER_HOME_URI
            WallpaperTarget.DRAWER -> K.WALLPAPER_DRAWER_URI
            WallpaperTarget.LOCK -> K.WALLPAPER_LOCK_URI
            WallpaperTarget.ALL -> K.WALLPAPER_HOME_URI
        }, uri
    )
    suspend fun setWallpaperLastChange(v: Long) = set(K.WALLPAPER_LAST_CHANGE, v)
    suspend fun setFailedAttempts(v: Int) = set(K.FAILED_ATTEMPTS, v)
    suspend fun setMemoryText(v: String) = set(kotlin.Pair(stringPreferencesKey("ai_memory"), v), v)
    suspend fun setFlowBool(key: String, v: Boolean) = set(kotlin.Pair(booleanPreferencesKey(key), v), v)
    suspend fun setFlowString(key: String, v: String) = set(kotlin.Pair(stringPreferencesKey(key), v), v)
    suspend fun setSearchWeb(v: Boolean) = set(K.SEARCH_WEB, v)
    suspend fun setLastUpdateCheck(v: Long) = set(K.LAST_UPDATE_CHECK, v)
    suspend fun setHabitLearning(v: Boolean) = set(K.HABIT_LEARNING, v)
    suspend fun setSmartDock(v: Boolean) = set(K.SMART_DOCK, v)
    suspend fun setSafePwHash(v: String) = set(K.SAFE_PW_HASH, v)
    suspend fun setSafePwSalt(v: String) = set(K.SAFE_PW_SALT, v)
    suspend fun setSafeModeActive(v: Boolean) = set(K.SAFE_MODE_ACTIVE, v)
    suspend fun setSwipeUpAction(v: String) = set(K.SWIPE_UP_ACTION, v)
    suspend fun setAiName(v: String) = set(K.AI_NAME, v)
    suspend fun setPermissionsAsked(v: Boolean) = set(K.PERMISSIONS_ASKED, v)
    suspend fun setLockedAccess(v: String) = set(K.LOCKED_ACCESS, v)
    suspend fun setIconStyle(v: String) = set(K.ICON_STYLE, v)

    suspend fun exportAll(): String {
        val p = context.prefs.data.first()
        return org.json.JSONObject(p.asMap().mapKeys { it.key.name }).toString()
    }
}
