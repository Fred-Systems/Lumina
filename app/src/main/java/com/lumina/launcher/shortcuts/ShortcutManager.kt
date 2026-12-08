package com.lumina.launcher.shortcuts

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import com.lumina.launcher.data.LuminaDatabase
import com.lumina.launcher.data.ShortcutEntity
import com.lumina.launcher.model.GestureType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ShortcutManager(private val context: Context) {
    private val dao = LuminaDatabase.get(context).shortcuts()
    val shortcuts: Flow<List<ShortcutEntity>> = dao.flow()

    suspend fun add(packageName: String, gesture: GestureType, keys: String = "", allowLocked: Boolean = false) {
        dao.add(ShortcutEntity(packageName = packageName, gesture = gesture.name, keys = keys, allowLockedApps = allowLocked))
    }

    suspend fun remove(id: Long) = dao.remove(id)
    suspend fun setEnabled(id: Long, enabled: Boolean) = dao.setEnabled(id, enabled)

    suspend fun find(gesture: GestureType): List<ShortcutEntity> =
        dao.flow().first().filter { it.gesture == gesture.name && it.enabled }

    suspend fun findByKeys(keys: String): ShortcutEntity? =
        dao.flow().first().firstOrNull {
            it.enabled && it.gesture == GestureType.KEY_COMBINATION.name &&
                it.keys.equals(keys, true)
        }

    suspend fun handle(gesture: GestureType, fallbackPackage: String? = null, allowLocked: Boolean = false): Boolean {
        val matches = find(gesture)
        val target = matches.firstOrNull { it.allowLockedApps || !allowLocked } ?: matches.firstOrNull()
        val pkg = target?.packageName ?: fallbackPackage ?: return false
        val intent = context.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return true
    }

    companion object {
        fun keyComboLabel(event: KeyEvent): String {
            val parts = mutableListOf<String>()
            if (event.isCtrlPressed) parts.add("Ctrl")
            if (event.isAltPressed) parts.add("Alt")
            if (event.isShiftPressed) parts.add("Shift")
            if (event.isMetaPressed) parts.add("Meta")
            parts.add(KeyEvent.keyCodeToString(event.keyCode).removePrefix("KEYCODE_"))
            return parts.joinToString("+")
        }
    }
}

class LuminaAccessibilityService : AccessibilityService() {
    private lateinit var manager: ShortcutManager

    override fun onCreate() {
        super.onCreate()
        manager = ShortcutManager(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN) return super.onKeyEvent(event)
        val combo = ShortcutManager.keyComboLabel(event)
        CoroutineScope(Dispatchers.IO).launch {
            manager.findByKeys(combo)?.let { shortcut ->
                val intent = packageManager.getLaunchIntentForPackage(shortcut.packageName)
                if (intent != null) {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    withContext(Dispatchers.Main) { startActivity(intent) }
                }
            }
        }
        return super.onKeyEvent(event)
    }
}
