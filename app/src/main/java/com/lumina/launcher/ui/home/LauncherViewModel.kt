package com.lumina.launcher.ui.home

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lumina.launcher.SettingsActivity
import com.lumina.launcher.data.*
import com.lumina.launcher.hidden.HiddenAppsManager
import com.lumina.launcher.model.*
import com.lumina.launcher.util.LayoutStore
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class LauncherViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = AppRepository(app)
    private val db = LuminaDatabase.get(app)
    private val metaDao = db.appMeta()
    private val hidden = HiddenAppsManager(app)
    val settings = Settings(app)
    val layout = LayoutStore(app)

    private val _apps = MutableStateFlow<List<AppInfo>>(emptyList())
    val apps: StateFlow<List<AppInfo>> = _apps.asStateFlow()

    private val _visibleApps = MutableStateFlow<List<AppInfo>>(emptyList())
    val visibleApps: StateFlow<List<AppInfo>> = _visibleApps.asStateFlow()

    val hiddenEntities = hidden.hiddenApps
    val passwordConfigured = hidden.passwordConfigured

    private val _unlockedAt = MutableStateFlow(0L)
    val unlockedAt: StateFlow<Long> = _unlockedAt.asStateFlow()

    private val _lockRequested = MutableStateFlow(false)
    val lockRequested: StateFlow<Boolean> = _lockRequested.asStateFlow()

    private val _layoutVersion = MutableStateFlow(0)
    val layoutVersion: StateFlow<Int> = _layoutVersion.asStateFlow()
    private fun bumpLayout() { _layoutVersion.value++ }

    val homeColumns = settings.homeColumns.stateIn(viewModelScope, SharingStarted.Eagerly, 4)
    val homeRows = settings.homeRows.stateIn(viewModelScope, SharingStarted.Eagerly, 3)
    val drawerColumns = settings.drawerColumns.stateIn(viewModelScope, SharingStarted.Eagerly, 4)
    val dockColumns = settings.dockColumns.stateIn(viewModelScope, SharingStarted.Eagerly, 4)
    val drawerLayout = settings.drawerLayout.stateIn(viewModelScope, SharingStarted.Eagerly, DrawerLayout.CATEGORIES)
    val sortMode = settings.sortMode.stateIn(viewModelScope, SharingStarted.Eagerly, SortMode.ALPHABETICAL)
    val themeMode = settings.themeMode.stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.DARK)
    val homeShape = settings.homeIconShape.stateIn(viewModelScope, SharingStarted.Eagerly, IconShape.ROUNDED_SQUARE)
    val drawerShape = settings.drawerIconShape.stateIn(viewModelScope, SharingStarted.Eagerly, IconShape.CIRCLE)
    val dockShape = settings.dockIconShape.stateIn(viewModelScope, SharingStarted.Eagerly, IconShape.ROUNDED_SQUARE)
    val showLabels = settings.showLabels.stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val swipeUpSearch = settings.swipeUpSearch.stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val t9Dialing = settings.t9Dialing.stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val t9AutoOpen = settings.t9AutoOpen.stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val welcomeDone = settings.welcomeDone.stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val hiddenHintShown = settings.hiddenHintShown.stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val animations = settings.animations.stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val categoryIcons = settings.categoryIcons.stateIn(viewModelScope, SharingStarted.Eagerly, "{}")
    val updateEnabled = settings.updateCheckEnabled.stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val weatherCity = settings.weatherCity.stateIn(viewModelScope, SharingStarted.Eagerly, "")
    val zmanimLocation = settings.zmanimLocation.stateIn(viewModelScope, SharingStarted.Eagerly, "Jerusalem")
    val clock24h = settings.clock24h.stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val showSeconds = settings.showSeconds.stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val habitLearning = settings.habitLearning.stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val smartDockEnabled = settings.smartDock.stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val swipeUpAction = settings.swipeUpAction.stateIn(viewModelScope, SharingStarted.Eagerly, "DRAWER")
    val lockedAccess = settings.lockedAccess.stateIn(viewModelScope, SharingStarted.Eagerly, "TOP_BAR")
    val permissionsAsked = settings.permissionsAsked.stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val safeModeActive = settings.safeModeActive.stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val safePasswordSet = settings.safePwHash.stateIn(viewModelScope, SharingStarted.Eagerly, "").map { it.isNotBlank() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _smartDockApps = MutableStateFlow<List<String>>(emptyList())
    val smartDockApps: StateFlow<List<String>> = _smartDockApps.asStateFlow()

    val metaFlow: StateFlow<List<AppMetaEntity>> = metaDao.flow().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        viewModelScope.launch { refresh() }
        combine(_apps, hiddenEntities) { all, hiddenList ->
            val hiddenPkgs = hiddenList.map { it.packageName }.toSet()
            all.map { it.copy(isHidden = it.packageName in hiddenPkgs) }
        }.onEach { _visibleApps.value = it }.launchIn(viewModelScope)
    }

    suspend fun refresh() {
        val loaded = repo.loadApps()
        _apps.value = loaded
        layout.ensureDefaults(loaded.map { it.packageName })
        runCatching {
            val existing = db.widgets().flow().first()
            val clocks = existing.filter { it.type == "DIGITAL_CLOCK" }
            if (clocks.size > 1) clocks.drop(1).forEach { db.widgets().remove(it.id) }
            if (existing.isEmpty()) {
                db.widgets().add(WidgetEntity(type = "DIGITAL_CLOCK", page = 0, widthCells = 4, heightCells = 1))
            }
        }
        recomputeSmartDock()
    }

    /**
     * Predicts which apps the user opens at this time of day (last 14 days),
     * weighted by launches in the current +/-1 hour window plus overall frequency.
     * Hidden apps are never suggested.
     */
    suspend fun recomputeSmartDock() {
        runCatching {
            if (!settings.habitLearning.first() || !settings.smartDock.first()) {
                _smartDockApps.value = emptyList(); return
            }
            val now = System.currentTimeMillis()
            val events = db.usage().eventsSince(now - 14L * 86_400_000L)
            if (events.isEmpty()) { _smartDockApps.value = emptyList(); return }
            val cal = java.util.Calendar.getInstance()
            val hour = cal.get(java.util.Calendar.HOUR_OF_DAY)
            val hiddenPkgs = db.hiddenApps().all().map { it.packageName }.toSet()
            fun hourOf(ts: Long): Int {
                val c = java.util.Calendar.getInstance(); c.timeInMillis = ts
                return c.get(java.util.Calendar.HOUR_OF_DAY)
            }
            val scores = mutableMapOf<String, Double>()
            events.forEach { e ->
                if (e.packageName in hiddenPkgs) return@forEach
                val h = hourOf(e.start)
                val windowDist = minOf(kotlin.math.abs(h - hour), 24 - kotlin.math.abs(h - hour))
                val windowWeight = if (windowDist <= 1) 3.0 else if (windowDist == 2) 1.5 else 0.4
                val ageDays = (now - e.start).toDouble() / 86_400_000.0
                val recency = 1.0 / (1.0 + ageDays)
                scores[e.packageName] = (scores[e.packageName] ?: 0.0) + windowWeight * (0.5 + recency)
            }
            _smartDockApps.value = scores.entries
                .sortedByDescending { it.value }
                .map { it.key }
                .filter { pkg -> _apps.value.any { it.packageName == pkg && !it.isHidden } }
                .take(5)
        }
    }

    fun launchSplit(primary: AppInfo, secondary: AppInfo) = viewModelScope.launch {
        repo.launchSplit(primary.packageName, secondary.packageName)
    }

    fun refreshOnResume() = viewModelScope.launch { refresh() }

    fun launch(app: AppInfo) = viewModelScope.launch {
        repo.launch(app)
        checkLockTimeout()
    }

    fun launchPackage(pkg: String) = viewModelScope.launch {
        _apps.value.firstOrNull { it.packageName == pkg }?.let { repo.launch(it) }
            ?: runCatching {
                getApplication<Application>().packageManager.getLaunchIntentForPackage(pkg)?.let {
                    it.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    getApplication<Application>().startActivity(it)
                }
            }
    }

    fun hide(app: AppInfo) = viewModelScope.launch {
        hidden.hide(app.packageName, app.displayLabel)
        settings.setHiddenHintShown(true)
        refresh()
    }

    fun unhide(pkg: String) = viewModelScope.launch {
        hidden.unhide(pkg); refresh()
    }

    fun setPassword(pass: String, confirm: String) = viewModelScope.launch {
        hidden.setPassword(pass, confirm)
    }

    fun removePassword() = viewModelScope.launch { hidden.removePassword() }

    fun verifyPassword(pass: String, onResult: (Boolean) -> Unit) = viewModelScope.launch {
        onResult(hidden.checkPassword(pass))
    }

    fun unlock() { _unlockedAt.value = System.currentTimeMillis(); _lockRequested.value = false }

    fun requestLock() { _lockRequested.value = true; _unlockedAt.value = 0L }

    fun isUnlocked(lockTimeout: Long): Boolean =
        System.currentTimeMillis() - _unlockedAt.value < lockTimeout

    private fun checkLockTimeout() = viewModelScope.launch {
        val timeout = settings.lockTimeout.first()
        if (_unlockedAt.value != 0L && System.currentTimeMillis() - _unlockedAt.value > timeout) {
            _unlockedAt.value = 0L
        }
    }

    fun rename(app: AppInfo, name: String) = viewModelScope.launch {
        metaDao.upsert(AppMetaEntity(
            packageName = app.packageName, customLabel = name.ifBlank { null },
            category = app.category, shape = app.iconShape.name,
            favorite = metaDao.get(app.packageName)?.favorite ?: false,
            usageCount = app.usageCount, lastUsed = app.lastUsed,
            sortOrder = metaDao.get(app.packageName)?.sortOrder ?: 0,
            lockedShortcutAllowed = metaDao.get(app.packageName)?.lockedShortcutAllowed ?: false
        ))
        refresh()
    }

    fun setIcon(app: AppInfo, uri: String) = viewModelScope.launch {
        val m = metaDao.get(app.packageName)
        metaDao.upsert(AppMetaEntity(
            packageName = app.packageName, customLabel = m?.customLabel, customIconUri = uri,
            category = app.category, shape = app.iconShape.name,
            favorite = m?.favorite ?: false, usageCount = app.usageCount,
            lastUsed = app.lastUsed, sortOrder = m?.sortOrder ?: 0,
            lockedShortcutAllowed = m?.lockedShortcutAllowed ?: false
        ))
        refresh()
    }

    fun setCategory(app: AppInfo, category: String) = viewModelScope.launch {
        metaDao.setCategory(app.packageName, category); refresh()
    }

    fun setShape(app: AppInfo, shape: IconShape) = viewModelScope.launch {
        val m = metaDao.get(app.packageName)
        metaDao.upsert(AppMetaEntity(
            packageName = app.packageName, customLabel = m?.customLabel, customIconUri = m?.customIconUri,
            category = app.category, shape = shape.name, favorite = m?.favorite ?: false,
            usageCount = app.usageCount, lastUsed = app.lastUsed, sortOrder = m?.sortOrder ?: 0,
            lockedShortcutAllowed = m?.lockedShortcutAllowed ?: false
        ))
        refresh()
    }

    fun toggleFavorite(app: AppInfo) = viewModelScope.launch {
        metaDao.setFavorite(app.packageName, !(metaDao.get(app.packageName)?.favorite ?: false)); refresh()
    }

    fun allowLockedShortcut(app: AppInfo, allow: Boolean) = viewModelScope.launch {
        val m = metaDao.get(app.packageName)
        metaDao.upsert(AppMetaEntity(
            packageName = app.packageName, customLabel = m?.customLabel, customIconUri = m?.customIconUri,
            category = app.category, shape = app.iconShape.name, favorite = m?.favorite ?: false,
            usageCount = app.usageCount, lastUsed = app.lastUsed, sortOrder = m?.sortOrder ?: 0,
            lockedShortcutAllowed = allow
        ))
    }

    fun addToHome(app: AppInfo, page: Int) = viewModelScope.launch {
        val pages = layout.homePages.toMutableList()
        while (pages.size <= page) pages.add(emptyList())
        pages[page] = (pages[page] + app.packageName).distinct()
        layout.homePages = pages; bumpLayout()
    }

    fun removeFromHome(app: AppInfo, page: Int) = viewModelScope.launch {
        val pages = layout.homePages.toMutableList()
        if (page in pages.indices) pages[page] = pages[page] - app.packageName
        layout.homePages = pages; bumpLayout()
    }

    fun addToDock(app: AppInfo, page: Int) = viewModelScope.launch {
        val pages = layout.dockPages.toMutableList()
        while (pages.size <= page) pages.add(emptyList())
        pages[page] = (pages[page] + app.packageName).distinct()
        layout.dockPages = pages; bumpLayout()
    }

    fun removeFromDock(app: AppInfo, page: Int) = viewModelScope.launch {
        val pages = layout.dockPages.toMutableList()
        if (page in pages.indices) pages[page] = pages[page] - app.packageName
        layout.dockPages = pages; bumpLayout()
    }

    fun setHomePage(page: Int) { layout.homePage = page }
    fun setDockPage(page: Int) { layout.dockPage = page }

    fun sortedApps(list: List<AppInfo>, mode: SortMode): List<AppInfo> = when (mode) {
        SortMode.ALPHABETICAL -> list.sortedBy { it.displayLabel.lowercase() }
        SortMode.MOST_USED -> list.sortedByDescending { it.usageCount }
        SortMode.RECENTLY_USED -> list.sortedByDescending { it.lastUsed }
        SortMode.NEWEST_INSTALLED -> list.sortedByDescending { it.lastUsed }
        SortMode.CUSTOM -> list.sortedBy { metaFlow.value.firstOrNull { m -> m.packageName == it.packageName }?.sortOrder ?: 0 }
        SortMode.CATEGORY -> list.sortedWith(compareBy<AppInfo> { it.category }.thenBy { it.displayLabel.lowercase() })
    }

    fun categories(list: List<AppInfo>): Map<String, List<AppInfo>> =
        list.groupBy { it.category }.toSortedMap()

    fun openSettings() = viewModelScope.launch {
        val i = android.content.Intent(getApplication(), SettingsActivity::class.java)
        i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        getApplication<Application>().startActivity(i)
    }
}
